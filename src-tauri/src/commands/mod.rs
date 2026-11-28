use std::{
    collections::HashMap,
    sync::{Arc, Mutex},
};
use tauri::{AppHandle, Emitter, Manager};
use tokio::{io::{AsyncBufReadExt, BufReader}, process::Command};

use crate::{
    events::{DownloadDoneEvent, DownloadErrorEvent, DownloadProgressEvent},
    extractor::{extract_media_info, yt_dlp_path},
    types::{AppSettings, HistoryEntry, MediaInfo},
};

// ── Cancel registry ──────────────────────────────────────────────────────────

type CancelMap = Arc<Mutex<HashMap<String, tokio::sync::oneshot::Sender<()>>>>;

pub struct CancelRegistry(pub CancelMap);

// ── Settings path ─────────────────────────────────────────────────────────────

fn settings_path(app: &AppHandle) -> std::path::PathBuf {
    app.path().app_data_dir()
        .unwrap_or_else(|_| std::path::PathBuf::from("."))
        .join("settings.json")
}

fn history_path(app: &AppHandle) -> std::path::PathBuf {
    app.path().app_data_dir()
        .unwrap_or_else(|_| std::path::PathBuf::from("."))
        .join("history.json")
}

// ── Commands ──────────────────────────────────────────────────────────────────

#[tauri::command]
pub async fn extract_media_info_handler(url: String) -> Result<MediaInfo, String> {
    extract_media_info(&url).await.map_err(|e| e.to_string())
}

#[tauri::command]
pub async fn load_settings_handler(app: AppHandle) -> Result<AppSettings, String> {
    let path = settings_path(&app);
    if path.exists() {
        let raw = tokio::fs::read_to_string(&path).await.map_err(|e| e.to_string())?;
        serde_json::from_str(&raw).map_err(|e| e.to_string())
    } else {
        Ok(AppSettings::default())
    }
}

#[tauri::command]
pub async fn save_settings_handler(app: AppHandle, settings: AppSettings) -> Result<AppSettings, String> {
    let path = settings_path(&app);
    if let Some(parent) = path.parent() {
        tokio::fs::create_dir_all(parent).await.map_err(|e| e.to_string())?;
    }
    let raw = serde_json::to_string_pretty(&settings).map_err(|e| e.to_string())?;
    tokio::fs::write(&path, raw).await.map_err(|e| e.to_string())?;
    Ok(settings)
}

#[tauri::command]
pub async fn load_history_handler(app: AppHandle) -> Result<Vec<HistoryEntry>, String> {
    let path = history_path(&app);
    if path.exists() {
        let raw = tokio::fs::read_to_string(&path).await.map_err(|e| e.to_string())?;
        serde_json::from_str(&raw).map_err(|e| e.to_string())
    } else {
        Ok(vec![])
    }
}

#[tauri::command]
pub async fn clear_history_handler(app: AppHandle) -> Result<(), String> {
    let path = history_path(&app);
    if path.exists() {
        tokio::fs::remove_file(&path).await.map_err(|e| e.to_string())?;
    }
    Ok(())
}

#[tauri::command]
pub async fn start_download_handler(
    app: AppHandle,
    #[allow(non_snake_case)] jobId: String,
    url: String,
    #[allow(non_snake_case)] formatId: String,
    #[allow(non_snake_case)] outputPath: String,
    title: String,
    #[allow(non_snake_case)] sourceName: String,
    ext: String,
    quality: String,
) -> Result<String, String> {
    let job_id = jobId;
    let format_id = formatId;
    let output_path = outputPath;
    let source_name = sourceName;
    let p = std::path::PathBuf::from(&output_path);
    let output = if p.components().count() <= 1 {
        dirs::download_dir()
            .unwrap_or_else(|| std::path::PathBuf::from("."))
            .join(&output_path)
    } else {
        p
    };

    if let Some(parent) = output.parent() {
        tokio::fs::create_dir_all(parent).await.map_err(|e| e.to_string())?;
    }

    let output_str = output.to_string_lossy().to_string();

    // Canal de cancelamento
    let (cancel_tx, mut cancel_rx) = tokio::sync::oneshot::channel::<()>();
    {
        let registry = app.state::<CancelRegistry>();
        let mut map = registry.0.lock().unwrap();
        map.insert(job_id.clone(), cancel_tx);
    }

    let mut child = Command::new(yt_dlp_path())
        .args([
            "-f", &format_id,
            "-o", &output_str,
            "--newline",
            "--progress-template", "%(progress._percent_str)s|%(progress._speed_str)s|%(progress._eta_str)s",
            "--", &url,
        ])
        .stdout(std::process::Stdio::piped())
        .stderr(std::process::Stdio::null())
        .spawn()
        .map_err(|e| format!("Failed to start yt-dlp: {e}"))?;

    let stdout = child.stdout.take().unwrap();
    let mut lines = BufReader::new(stdout).lines();
    let app_clone = app.clone();
    let job_id_clone = job_id.clone();

    // Lê progresso em task separada
    tokio::spawn(async move {
        while let Ok(Some(line)) = lines.next_line().await {
            let parts: Vec<&str> = line.trim().splitn(3, '|').collect();
            if parts.len() == 3 {
                let pct = parts[0].trim().trim_end_matches('%').parse::<f64>().unwrap_or(0.0);
                let speed = parts[1].trim().to_string();
                let eta = parts[2].trim().to_string();
                let _ = app_clone.emit("download-progress", DownloadProgressEvent {
                    job_id: job_id_clone.clone(),
                    progress: pct,
                    speed: if speed == "Unknown" { None } else { Some(speed) },
                    eta: if eta == "Unknown" { None } else { Some(eta) },
                });
            }
        }
    });

    // Aguarda processo ou cancelamento
    let status = tokio::select! {
        result = child.wait() => result.map_err(|e| e.to_string())?,
        _ = &mut cancel_rx => {
            let _ = child.kill().await;
            let _ = app.emit("download-error", DownloadErrorEvent {
                job_id: job_id.clone(),
                error: "Cancelled".to_string(),
            });
            return Err("Cancelled".to_string());
        }
    };

    // Remove do registry
    {
        let registry = app.state::<CancelRegistry>();
        registry.0.lock().unwrap().remove(&job_id);
    }

    if !status.success() {
        let err = "yt-dlp exited with error".to_string();
        let _ = app.emit("download-error", DownloadErrorEvent { job_id, error: err.clone() });
        return Err(err);
    }

    // Salva no histórico e envia notificação nativa
    let entry = HistoryEntry {
        id: job_id.clone(),
        title: title.clone(),
        source_name,
        url,
        format_id,
        ext,
        quality,
        output_path: output_str.clone(),
        completed_at: chrono::Utc::now().to_rfc3339(),
    };
    let _ = append_history(&app, entry).await;

    use tauri_plugin_notification::NotificationExt;
    let _ = app.notification()
        .builder()
        .title("Download completed")
        .body(&title)
        .show();

    let _ = app.emit("download-done", DownloadDoneEvent {
        job_id,
        output_path: output_str.clone(),
    });

    Ok(output_str)
}

#[tauri::command]
pub async fn cancel_download_handler(app: AppHandle, #[allow(non_snake_case)] jobId: String) -> Result<(), String> {
    let job_id = jobId;
    let registry = app.state::<CancelRegistry>();
    let tx = registry.0.lock().unwrap().remove(&job_id);
    if let Some(tx) = tx {
        let _ = tx.send(());
    }
    Ok(())
}

#[tauri::command]
pub async fn pick_download_folder(app: AppHandle) -> Result<Option<String>, String> {
    use tauri_plugin_dialog::DialogExt;
    let folder = app.dialog().file().blocking_pick_folder();
    Ok(folder.map(|p| p.to_string()))
}

#[tauri::command]
pub async fn fetch_image(url: String) -> Result<String, String> {
    use base64::Engine;
    let bytes = reqwest::get(&url).await.map_err(|e| e.to_string())?
        .bytes().await.map_err(|e| e.to_string())?;
    let b64 = base64::engine::general_purpose::STANDARD.encode(&bytes);
    Ok(format!("data:image/jpeg;base64,{b64}"))
}

// ── Helpers ───────────────────────────────────────────────────────────────────

async fn append_history(app: &AppHandle, entry: HistoryEntry) -> anyhow::Result<()> {
    let path = history_path(app);
    if let Some(parent) = path.parent() {
        tokio::fs::create_dir_all(parent).await?;
    }
    let mut entries: Vec<HistoryEntry> = if path.exists() {
        let raw = tokio::fs::read_to_string(&path).await?;
        serde_json::from_str(&raw).unwrap_or_default()
    } else {
        vec![]
    };
    entries.insert(0, entry);
    entries.truncate(500); // máximo 500 entradas
    tokio::fs::write(&path, serde_json::to_string_pretty(&entries)?).await?;
    Ok(())
}
