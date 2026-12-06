use std::{
    collections::HashMap,
    sync::{Arc, Mutex},
    time::Duration,
};
use tauri::{AppHandle, Emitter, Manager};
use tokio::{
    io::{AsyncBufReadExt, BufReader},
    sync::Semaphore,
};
#[cfg(windows)]
#[allow(unused_imports)]
use std::os::windows::process::CommandExt;

use crate::{
    events::{DownloadDoneEvent, DownloadErrorEvent, DownloadProgressEvent},
    extractor::{
        auth_profiles, base_command, extract_media_info, friendly_error, is_auth_error,
        managed_bin_dir,
    },
    types::{AppSettings, HistoryEntry, MediaInfo, UpdateInfo},
};

// ── Registries ───────────────────────────────────────────────────────────────

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Signal {
    Cancel,
    Pause,
}

type SignalMap = Arc<Mutex<HashMap<String, tokio::sync::oneshot::Sender<Signal>>>>;

pub struct DownloadControl(pub SignalMap);

/// Limita quantos yt-dlp rodam ao mesmo tempo (Settings → Downloads).
pub struct DownloadLimiter(pub tokio::sync::Mutex<Arc<Semaphore>>);

impl DownloadLimiter {
    pub fn new(max: usize) -> Self {
        Self(tokio::sync::Mutex::new(Arc::new(Semaphore::new(max.max(1)))))
    }
}

// ── Paths ────────────────────────────────────────────────────────────────────

fn settings_path(app: &AppHandle) -> std::path::PathBuf {
    app.path()
        .app_data_dir()
        .unwrap_or_else(|_| std::path::PathBuf::from("."))
        .join("settings.json")
}

fn history_path(app: &AppHandle) -> std::path::PathBuf {
    app.path()
        .app_data_dir()
        .unwrap_or_else(|_| std::path::PathBuf::from("."))
        .join("history.json")
}

async fn read_settings(app: &AppHandle) -> AppSettings {
    let path = settings_path(app);
    match tokio::fs::read_to_string(&path).await {
        Ok(raw) => serde_json::from_str(&raw).unwrap_or_default(),
        Err(_) => AppSettings::default(),
    }
}

// ── Commands ─────────────────────────────────────────────────────────────────

#[tauri::command]
pub async fn extract_media_info_handler(app: AppHandle, url: String) -> Result<MediaInfo, String> {
    let settings = read_settings(&app).await;
    extract_media_info(&app, &settings, &url)
        .await
        .map_err(|e| e.to_string())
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

    // Aplica o novo limite de downloads simultâneos
    {
        let state = app.state::<DownloadLimiter>();
        let mut limiter = state.0.lock().await;
        *limiter = Arc::new(Semaphore::new(
            settings.max_concurrent_downloads.max(1) as usize,
        ));
    }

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
#[allow(clippy::too_many_arguments)]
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
    kind: String,
    #[allow(non_snake_case)] videoOnly: Option<bool>,
    #[allow(non_snake_case)] trimStart: Option<String>,
    #[allow(non_snake_case)] trimEnd: Option<String>,
) -> Result<String, String> {
    let job_id = jobId;
    let format_id = formatId;
    let source_name = sourceName;
    let settings = read_settings(&app).await;
    let output = resolve_output_path(&outputPath);

    if let Some(parent) = output.parent() {
        tokio::fs::create_dir_all(parent).await.map_err(|e| e.to_string())?;
    }

    let output_str = output.to_string_lossy().to_string();
    let work_dir = output
        .parent()
        .map(|p| p.to_path_buf())
        .unwrap_or_else(|| dirs::download_dir().unwrap_or_else(|| std::path::PathBuf::from(".")));

    let video_only = videoOnly.unwrap_or(false);
    let trim = normalize_trim(trimStart.as_deref(), trimEnd.as_deref());

    // Registra controle (cancelar/pausar) antes de entrar na fila
    let (control_tx, mut control_rx) = tokio::sync::oneshot::channel::<Signal>();
    {
        app.state::<DownloadControl>()
            .0
            .lock()
            .unwrap()
            .insert(job_id.clone(), control_tx);
    }

    // Fila: espera uma vaga respeitando max_concurrent_downloads
    let limiter = app.state::<DownloadLimiter>().0.lock().await.clone();
    let permit = tokio::select! {
        permit = limiter.acquire_owned() => permit.map_err(|e| e.to_string())?,
        signal = &mut control_rx => {
            release_control(&app, &job_id);
            return Err(match signal {
                Ok(Signal::Pause) => "Paused".to_string(),
                _ => "Cancelled".to_string(),
            });
        }
    };
    let _permit = permit;

    let _ = app.emit(
        "download-progress",
        DownloadProgressEvent {
            job_id: job_id.clone(),
            progress: 0.0,
            speed: None,
            eta: None,
        },
    );

    // Fallback de autenticação: tenta o perfil mais completo e degrada até sem cookies
    let mut last_raw = String::new();
    let mut saved_path: Option<String> = None;

    for auth in auth_profiles(&settings) {
        let args = download_args(
            &app,
            &settings,
            &kind,
            video_only,
            &format_id,
            &output_str,
            &auth,
            trim.as_ref()
                .map(|(start, end)| (start.as_str(), end.as_str())),
        );

        match run_download_attempt(&app, &args, &work_dir, &job_id, &mut control_rx).await {
            Ok(Attempt::Success(printed)) => {
                saved_path = Some(if printed.is_empty() {
                    output_str.clone()
                } else {
                    printed
                });
                break;
            }
            Ok(Attempt::Failure(raw)) => {
                let retry = !auth.is_empty() && is_auth_error(&raw);
                last_raw = raw;
                if !retry {
                    break;
                }
            }
            Ok(Attempt::Aborted(reason)) => {
                release_control(&app, &job_id);
                if reason == "Cancelled" {
                    let _ = app.emit(
                        "download-error",
                        DownloadErrorEvent {
                            job_id: job_id.clone(),
                            error: "Cancelled".to_string(),
                        },
                    );
                }
                return Err(reason);
            }
            Err(error) => {
                release_control(&app, &job_id);
                return Err(error);
            }
        }
    }

    release_control(&app, &job_id);

    let final_path = match saved_path {
        Some(path) => path,
        None => {
            let message = friendly_error(&last_raw);
            let _ = app.emit(
                "download-error",
                DownloadErrorEvent {
                    job_id,
                    error: message.clone(),
                },
            );
            return Err(message);
        }
    };

    let entry = HistoryEntry {
        id: job_id.clone(),
        title: title.clone(),
        source_name,
        url,
        format_id,
        ext,
        quality,
        output_path: final_path.clone(),
        completed_at: chrono::Utc::now().to_rfc3339(),
    };
    let _ = append_history(&app, entry).await;

    use tauri_plugin_notification::NotificationExt;
    let _ = app
        .notification()
        .builder()
        .title("Download completed")
        .body(&title)
        .show();

    let _ = app.emit(
        "download-done",
        DownloadDoneEvent {
            job_id,
            output_path: final_path.clone(),
        },
    );

    Ok(final_path)
}

#[tauri::command]
pub async fn cancel_download_handler(app: AppHandle, #[allow(non_snake_case)] jobId: String) -> Result<(), String> {
    signal_download(&app, &jobId, Signal::Cancel)
}

#[tauri::command]
pub async fn pause_download_handler(app: AppHandle, #[allow(non_snake_case)] jobId: String) -> Result<(), String> {
    signal_download(&app, &jobId, Signal::Pause)
}

#[tauri::command]
pub async fn pick_download_folder(app: AppHandle) -> Result<Option<String>, String> {
    use tauri_plugin_dialog::DialogExt;
    let folder = app.dialog().file().blocking_pick_folder();
    Ok(folder.map(|p| p.to_string()))
}

#[tauri::command]
pub async fn pick_file(app: AppHandle) -> Result<Option<String>, String> {
    use tauri_plugin_dialog::DialogExt;
    let file = app
        .dialog()
        .file()
        .add_filter("Cookies (Netscape)", &["txt"])
        .blocking_pick_file();
    Ok(file.map(|p| p.to_string()))
}

#[tauri::command]
pub async fn fetch_image(url: String) -> Result<String, String> {
    use base64::Engine;

    let parsed = tauri::Url::parse(&url).map_err(|e| e.to_string())?;
    if !matches!(parsed.scheme(), "http" | "https") {
        return Err("Only http(s) images can be fetched".to_string());
    }

    let client = reqwest::Client::builder()
        .user_agent("Mozilla/5.0 (compatible; MediaFlow)")
        .timeout(Duration::from_secs(20))
        .build()
        .map_err(|e| e.to_string())?;

    let response = client
        .get(parsed.as_str())
        .send()
        .await
        .map_err(|e| e.to_string())?;

    if !response.status().is_success() {
        return Err(format!(
            "Thumbnail request failed: HTTP {}",
            response.status().as_u16()
        ));
    }

    let header_mime = response
        .headers()
        .get(reqwest::header::CONTENT_TYPE)
        .and_then(|value| value.to_str().ok())
        .map(|value| value.split(';').next().unwrap_or("").trim().to_string())
        .unwrap_or_default();

    let bytes = response.bytes().await.map_err(|e| e.to_string())?;
    if bytes.len() > 8 * 1024 * 1024 {
        return Err("Thumbnail is too large".to_string());
    }

    let mime = detect_image_mime(&bytes, &header_mime);
    let b64 = base64::engine::general_purpose::STANDARD.encode(&bytes);
    Ok(format!("data:{mime};base64,{b64}"))
}

// ── Updates (GitHub Releases) ────────────────────────────────────────────────

const GITHUB_OWNER: &str = "pedro-dev-stack";
const GITHUB_REPO: &str = "MediaFlow";

fn version_parts(value: &str) -> Vec<u64> {
    value
        .trim()
        .trim_start_matches(['v', 'V'])
        .split(|c: char| !c.is_ascii_digit())
        .filter(|part| !part.is_empty())
        .filter_map(|part| part.parse::<u64>().ok())
        .collect()
}

fn is_newer(remote: &str, local: &str) -> bool {
    let remote_parts = version_parts(remote);
    let local_parts = version_parts(local);
    for index in 0..3 {
        let remote = remote_parts.get(index).copied().unwrap_or(0);
        let local = local_parts.get(index).copied().unwrap_or(0);
        if remote != local {
            return remote > local;
        }
    }
    false
}

#[tauri::command]
pub fn app_version() -> String {
    env!("CARGO_PKG_VERSION").to_string()
}

#[tauri::command]
pub async fn check_for_updates() -> Result<UpdateInfo, String> {
    let current = app_version();
    let url = format!("https://api.github.com/repos/{GITHUB_OWNER}/{GITHUB_REPO}/releases/latest");

    let client = reqwest::Client::builder()
        .user_agent("MediaFlow-Desktop")
        .timeout(Duration::from_secs(15))
        .build()
        .map_err(|e| e.to_string())?;

    let response = client
        .get(&url)
        .header("Accept", "application/vnd.github+json")
        .send()
        .await
        .map_err(|e| format!("Could not reach GitHub: {e}"))?;

    if response.status() == reqwest::StatusCode::NOT_FOUND {
        return Err("No releases published on GitHub yet.".to_string());
    }
    if !response.status().is_success() {
        return Err(format!(
            "GitHub responded with HTTP {} — try again later.",
            response.status().as_u16()
        ));
    }

    let body: serde_json::Value = response
        .text()
        .await
        .map_err(|e| e.to_string())
        .and_then(|raw| serde_json::from_str(&raw).map_err(|e| e.to_string()))?;

    let latest = body
        .get("tag_name")
        .and_then(|v| v.as_str())
        .unwrap_or_default()
        .trim_start_matches(['v', 'V'])
        .to_string();

    if latest.is_empty() {
        return Err("The latest release has no version tag.".to_string());
    }

    Ok(UpdateInfo {
        update_available: is_newer(&latest, &current),
        current_version: current,
        latest_version: latest,
        release_name: body.get("name").and_then(|v| v.as_str()).map(str::to_owned),
        release_url: body
            .get("html_url")
            .and_then(|v| v.as_str())
            .map(str::to_owned),
        published_at: body
            .get("published_at")
            .and_then(|v| v.as_str())
            .map(str::to_owned),
    })
}

// ── yt-dlp updater ───────────────────────────────────────────────────────────

#[tauri::command]
pub async fn yt_dlp_version(app: AppHandle) -> Result<String, String> {
    let output = base_command(&app)
        .arg("--version")
        .output()
        .await
        .map_err(|e| format!("Failed to run yt-dlp: {e}"))?;

    if !output.status.success() {
        return Err(String::from_utf8_lossy(&output.stderr).trim().to_string());
    }

    Ok(String::from_utf8_lossy(&output.stdout).trim().to_string())
}

#[tauri::command]
pub async fn update_yt_dlp(app: AppHandle) -> Result<String, String> {
    let target_dir = managed_bin_dir(&app);
    tokio::fs::create_dir_all(&target_dir)
        .await
        .map_err(|e| e.to_string())?;

    let client = reqwest::Client::builder()
        .user_agent("MediaFlow-Desktop")
        .timeout(Duration::from_secs(180))
        .build()
        .map_err(|e| e.to_string())?;

    let release: serde_json::Value = client
        .get("https://api.github.com/repos/yt-dlp/yt-dlp/releases/latest")
        .header("Accept", "application/vnd.github+json")
        .send()
        .await
        .map_err(|e| format!("Could not reach GitHub: {e}"))?
        .text()
        .await
        .map_err(|e| e.to_string())
        .and_then(|raw| serde_json::from_str(&raw).map_err(|e| e.to_string()))?;

    let asset_name = if cfg!(windows) {
        "yt-dlp.exe"
    } else if cfg!(target_os = "macos") {
        "yt-dlp_macos"
    } else {
        "yt-dlp_linux"
    };

    let download_url = release
        .get("assets")
        .and_then(|v| v.as_array())
        .and_then(|assets| {
            assets
                .iter()
                .find(|asset| asset.get("name").and_then(|v| v.as_str()) == Some(asset_name))
                .and_then(|asset| asset.get("browser_download_url"))
                .and_then(|v| v.as_str())
        })
        .ok_or_else(|| format!("No {asset_name} asset in the latest yt-dlp release"))?
        .to_string();

    let bytes = client
        .get(&download_url)
        .send()
        .await
        .map_err(|e| e.to_string())?
        .bytes()
        .await
        .map_err(|e| e.to_string())?;

    if bytes.len() < 1024 {
        return Err("The downloaded yt-dlp file looks corrupted".to_string());
    }

    let target = target_dir.join(format!("yt-dlp{}", std::env::consts::EXE_SUFFIX));
    let temp = target.with_extension("download");
    tokio::fs::write(&temp, &bytes)
        .await
        .map_err(|e| e.to_string())?;
    tokio::fs::rename(&temp, &target)
        .await
        .map_err(|e| e.to_string())?;

    yt_dlp_version(app).await
}

// ── Shell helpers ────────────────────────────────────────────────────────────

fn open_with_os(target: &str) -> Result<(), String> {
    #[cfg(target_os = "windows")]
    let mut command = {
        let mut cmd = std::process::Command::new("cmd");
        cmd.args(["/C", "start", "", target]);
        cmd
    };

    #[cfg(target_os = "macos")]
    let mut command = {
        let mut cmd = std::process::Command::new("open");
        cmd.arg(target);
        cmd
    };

    #[cfg(all(unix, not(target_os = "macos")))]
    let mut command = {
        let mut cmd = std::process::Command::new("xdg-open");
        cmd.arg(target);
        cmd
    };

    #[cfg(windows)]
    command.creation_flags(0x08000000);

    command
        .spawn()
        .map(|_| ())
        .map_err(|e| format!("Could not open {target}: {e}"))
}

#[tauri::command]
pub fn open_external(url: String) -> Result<(), String> {
    let parsed = tauri::Url::parse(&url).map_err(|e| e.to_string())?;
    if !matches!(parsed.scheme(), "http" | "https") {
        return Err("Only http(s) links can be opened".to_string());
    }
    open_with_os(parsed.as_str())
}

#[tauri::command]
pub async fn open_folder(path: Option<String>) -> Result<(), String> {
    let target = path
        .map(|p| p.trim().to_string())
        .filter(|p| !p.is_empty())
        .map(std::path::PathBuf::from)
        .or_else(dirs::download_dir)
        .ok_or_else(|| "Could not resolve a folder to open".to_string())?;

    if !target.exists() {
        tokio::fs::create_dir_all(&target)
            .await
            .map_err(|e| e.to_string())?;
    }

    open_with_os(&target.to_string_lossy())
}

#[tauri::command]
pub fn open_path(path: String) -> Result<(), String> {
    let target = std::path::PathBuf::from(&path);
    if !target.exists() {
        return Err("This file no longer exists".to_string());
    }
    open_with_os(&target.to_string_lossy())
}

// ── Helpers ───────────────────────────────────────────────────────────────────

fn release_control(app: &AppHandle, job_id: &str) {
    let _ = app
        .state::<DownloadControl>()
        .0
        .lock()
        .map(|mut map| map.remove(job_id));
}

fn signal_download(app: &AppHandle, job_id: &str, signal: Signal) -> Result<(), String> {
    let sender = app
        .state::<DownloadControl>()
        .0
        .lock()
        .map_err(|_| "Download registry is unavailable".to_string())?
        .remove(job_id);

    if let Some(sender) = sender {
        let _ = sender.send(signal);
    }
    Ok(())
}

/// Aceita "90", "1:30", "01:02:03" ou "1:02:03.500" e devolve (mm:ss|hh:mm:ss, segundos).
fn parse_time(value: &str) -> Option<(String, u64)> {
    let value = value.trim();
    if value.is_empty()
        || !value
            .chars()
            .all(|c| c.is_ascii_digit() || c == ':' || c == '.')
    {
        return None;
    }

    let (whole, millis) = match value.split_once('.') {
        Some((whole, millis)) => (whole, Some(millis)),
        None => (value, None),
    };

    let parts: Vec<&str> = whole.split(':').collect();
    if parts.len() > 3 || parts.iter().any(|part| part.is_empty()) {
        return None;
    }

    let mut total = 0u64;
    for part in &parts {
        total = total * 60 + part.parse::<u64>().ok()?;
    }

    let mut formatted = if total >= 3600 {
        format!(
            "{:02}:{:02}:{:02}",
            total / 3600,
            (total % 3600) / 60,
            total % 60
        )
    } else {
        format!("{:02}:{:02}", total / 60, total % 60)
    };

    if let Some(millis) = millis {
        if millis.is_empty() || millis.len() > 3 || !millis.chars().all(|c| c.is_ascii_digit()) {
            return None;
        }
        formatted.push('.');
        formatted.push_str(millis);
    }

    Some((formatted, total))
}

/// Só corta quando início e fim são válidos e o fim vem depois do início.
fn normalize_trim(start: Option<&str>, end: Option<&str>) -> Option<(String, String)> {
    let (start_text, start_secs) = parse_time(start?)?;
    let (end_text, end_secs) = parse_time(end?)?;
    if end_secs <= start_secs {
        return None;
    }
    Some((start_text, end_text))
}

fn parse_progress_line(line: &str) -> Option<(f64, Option<String>, Option<String>)> {
    let rest = line.strip_prefix("MEDIAFLOW_PROGRESS|")?;
    let mut parts = rest.split('|');
    let percent = parts
        .next()?
        .trim()
        .trim_end_matches('%')
        .trim()
        .parse::<f64>()
        .ok()?;

    let clean = |value: Option<&str>| {
        value
            .map(str::trim)
            .filter(|v| !v.is_empty() && *v != "NA" && *v != "N/A")
            .map(str::to_owned)
    };

    Some((percent, clean(parts.next()), clean(parts.next())))
}

#[allow(clippy::too_many_arguments)]
fn download_args(
    app: &AppHandle,
    settings: &AppSettings,
    kind: &str,
    video_only: bool,
    format_id: &str,
    output_str: &str,
    auth: &[String],
    trim: Option<(&str, &str)>,
) -> Vec<String> {
    let format_expression = match kind {
        // Melhor qualidade possível: vídeo + áudio, mesclados pelo FFmpeg
        "best" => "bv*+ba/b".to_string(),
        "video" if video_only => format!("{format_id}+bestaudio/{format_id}/best"),
        "video" => format!("{format_id}/best"),
        _ => format!("{format_id}/bestaudio/best"),
    };

    let mut args: Vec<String> = vec![
        "--ignore-config".into(),
        "-f".into(),
        format_expression,
        "-o".into(),
        output_str.to_string(),
        // Retomada: mantém .part e continua de onde parou
        "-c".into(),
        "--part".into(),
        // Evita estourar o MAX_PATH (260 caracteres) do Windows
        "--trim-filenames".into(),
        "120".into(),
        "--no-playlist".into(),
        "--no-quiet".into(),
        "--no-simulate".into(),
        "--newline".into(),
        "--progress-template".into(),
        "download:MEDIAFLOW_PROGRESS|%(progress._percent_str)s|%(progress._speed_str)s|%(progress._eta_str)s"
            .into(),
        "--print".into(),
        "after_move:filepath".into(),
        "--retries".into(),
        "10".into(),
        "--fragment-retries".into(),
        "10".into(),
        "--concurrent-fragments".into(),
        "4".into(),
    ];

    if let Some(dir) = crate::extractor::ffmpeg_location(app) {
        args.push("--ffmpeg-location".into());
        args.push(dir.to_string_lossy().to_string());
    }

    if kind != "audio" {
        args.push("--merge-output-format".into());
        args.push("mp4".into());
    }

    // Corte opcional de trecho (Settings implícito no preview: "Cut a section")
    if let Some((start, end)) = trim {
        args.push("--download-sections".into());
        args.push(format!("*{start}-{end}"));
        args.push("--force-keyframes-at-cuts".into());
    }

    let proxy = settings.proxy.trim();
    if !proxy.is_empty() {
        args.push("--proxy".into());
        args.push(proxy.to_string());
    }

    let rate_limit = settings.rate_limit.trim();
    if !rate_limit.is_empty() {
        args.push("--rate-limit".into());
        args.push(rate_limit.to_string());
    }

    let audio_format = settings.audio_format.trim().to_lowercase();
    if kind == "audio" && !audio_format.is_empty() && audio_format != "keep" {
        args.push("-x".into());
        args.push("--audio-format".into());
        args.push(audio_format);
        args.push("--audio-quality".into());
        args.push("0".into());
    }

    if settings.embed_metadata {
        args.push("--embed-metadata".into());
    }
    if settings.embed_thumbnail {
        args.push("--embed-thumbnail".into());
    }
    if settings.subtitles {
        args.push("--write-subs".into());
        args.push("--sub-langs".into());
        let langs = settings.subtitle_langs.trim();
        args.push(if langs.is_empty() { "pt,en".into() } else { langs.to_string() });
        args.push("--embed-subs".into());
    }
    if settings.split_chapters {
        args.push("--split-chapters".into());
    }

    args.extend(auth.iter().cloned());

    args
}

enum Attempt {
    Success(String),
    Failure(String),
    Aborted(String),
}

/// Roda uma tentativa de download, emitindo progresso e respeitando cancelar/pausar.
async fn run_download_attempt(
    app: &AppHandle,
    args: &[String],
    work_dir: &std::path::Path,
    job_id: &str,
    control_rx: &mut tokio::sync::oneshot::Receiver<Signal>,
) -> Result<Attempt, String> {
    let mut child = base_command(app)
        .args(args)
        .current_dir(work_dir)
        .stdout(std::process::Stdio::piped())
        .stderr(std::process::Stdio::piped())
        .spawn()
        .map_err(|e| format!("Failed to start yt-dlp: {e}"))?;

    let stdout = child.stdout.take().ok_or("yt-dlp stdout unavailable")?;
    let stderr = child.stderr.take().ok_or("yt-dlp stderr unavailable")?;

    // Progresso + erros (stderr)
    let progress_handle = app.clone();
    let progress_job = job_id.to_string();
    let stderr_task = tokio::spawn(async move {
        let mut reader = BufReader::new(stderr).lines();
        let mut errors = String::new();
        while let Ok(Some(line)) = reader.next_line().await {
            if let Some((progress, speed, eta)) = parse_progress_line(&line) {
                let _ = progress_handle.emit(
                    "download-progress",
                    DownloadProgressEvent {
                        job_id: progress_job.clone(),
                        progress,
                        speed,
                        eta,
                    },
                );
            } else if line.contains("ERROR:") || line.contains("OSError") {
                errors.push_str(&line);
                errors.push('\n');
            }
        }
        errors
    });

    // Caminho final (stdout)
    let stdout_task = tokio::spawn(async move {
        let mut reader = BufReader::new(stdout).lines();
        let mut last = String::new();
        while let Ok(Some(line)) = reader.next_line().await {
            let trimmed = line.trim();
            if !trimmed.is_empty() {
                last = trimmed.to_string();
            }
        }
        last
    });

    let status = tokio::select! {
        status = child.wait() => status.map_err(|e| e.to_string())?,
        signal = control_rx => {
            let _ = child.kill().await;
            let _ = stderr_task.await;
            let _ = stdout_task.await;
            return Ok(Attempt::Aborted(match signal {
                Ok(Signal::Pause) => "Paused".to_string(),
                _ => "Cancelled".to_string(),
            }));
        }
    };

    let printed = stdout_task.await.unwrap_or_default();
    let raw = stderr_task.await.unwrap_or_default();

    if status.success() {
        Ok(Attempt::Success(printed))
    } else {
        Ok(Attempt::Failure(raw))
    }
}

fn detect_image_mime(bytes: &[u8], header: &str) -> String {
    if bytes.starts_with(&[0x89, b'P', b'N', b'G']) {
        return "image/png".to_string();
    }
    if bytes.starts_with(b"RIFF") && bytes.get(8..12) == Some(b"WEBP".as_slice()) {
        return "image/webp".to_string();
    }
    if bytes.starts_with(&[0xFF, 0xD8]) {
        return "image/jpeg".to_string();
    }
    if bytes.starts_with(b"GIF8") {
        return "image/gif".to_string();
    }
    if header.starts_with("image/") {
        return header.to_string();
    }
    "image/jpeg".to_string()
}

/// Resolve o caminho de saída para um PathBuf absoluto e válido no Windows.
fn resolve_output_path(output_path: &str) -> std::path::PathBuf {
    let p = std::path::PathBuf::from(output_path);

    if p.is_absolute() && p.components().count() > 1 {
        return p;
    }

    let filename = p
        .file_name()
        .map(|n| n.to_string_lossy().to_string())
        .unwrap_or_else(|| "media".to_string());

    dirs::download_dir()
        .unwrap_or_else(|| std::path::PathBuf::from("."))
        .join(filename)
}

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
    entries.truncate(500);
    tokio::fs::write(&path, serde_json::to_string_pretty(&entries)?).await?;
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::{is_newer, normalize_trim, parse_progress_line, parse_time, version_parts};

    #[test]
    fn parses_time_inputs() {
        assert_eq!(parse_time("90").unwrap(), ("01:30".to_string(), 90));
        assert_eq!(parse_time("1:30").unwrap(), ("01:30".to_string(), 90));
        assert_eq!(
            parse_time("01:02:03").unwrap(),
            ("01:02:03".to_string(), 3723)
        );
        assert_eq!(
            parse_time("1:02:03.5").unwrap(),
            ("01:02:03.5".to_string(), 3723)
        );
        assert!(parse_time("abc").is_none());
        assert!(parse_time("1::2").is_none());
    }

    #[test]
    fn only_trims_valid_ranges() {
        assert_eq!(
            normalize_trim(Some("0:10"), Some("1:00")),
            Some(("00:10".to_string(), "01:00".to_string()))
        );
        assert!(normalize_trim(Some("1:00"), Some("0:10")).is_none());
        assert!(normalize_trim(Some("0:10"), None).is_none());
        assert!(normalize_trim(Some(""), Some("1:00")).is_none());
    }

    #[test]
    fn parses_versions_with_prefix() {
        assert_eq!(version_parts("v1.2.3"), vec![1, 2, 3]);
        assert_eq!(version_parts("0.1.0-beta"), vec![0, 1, 0]);
    }

    #[test]
    fn compares_versions() {
        assert!(is_newer("0.2.0", "0.1.0"));
        assert!(!is_newer("0.1.0", "0.1.0"));
        assert!(!is_newer("0.0.9", "0.1.0"));
        assert!(is_newer("v1.0", "0.9.9"));
    }

    #[test]
    fn parses_progress_lines() {
        let parsed = parse_progress_line("MEDIAFLOW_PROGRESS| 42.5%|1.2MiB/s|00:10").unwrap();
        assert_eq!(parsed.0, 42.5);
        assert_eq!(parsed.1.as_deref(), Some("1.2MiB/s"));
        assert_eq!(parsed.2.as_deref(), Some("00:10"));

        assert!(parse_progress_line("[download] 10%").is_none());
        let empty = parse_progress_line("MEDIAFLOW_PROGRESS| 10%|NA|N/A").unwrap();
        assert!(empty.1.is_none());
        assert!(empty.2.is_none());
    }
}
