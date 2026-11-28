use crate::types::{AppSettings, MediaInfo};
use crate::extractor::{extract_media_info, yt_dlp_path};
use tokio::process::Command;

#[tauri::command]
pub async fn extract_media_info_handler(url: String) -> Result<MediaInfo, String> {
    extract_media_info(&url).await.map_err(|e| e.to_string())
}

#[tauri::command]
pub async fn load_settings_handler() -> Result<AppSettings, String> {
    Ok(AppSettings::default())
}

#[tauri::command]
pub async fn save_settings_handler(settings: AppSettings) -> Result<AppSettings, String> {
    Ok(settings)
}

#[tauri::command]
pub async fn start_download_handler(
    url: String,
    format_id: String,
    output_path: String,
) -> Result<String, String> {
    let p = std::path::PathBuf::from(&output_path);
    let output = if p.components().count() <= 1 {
        dirs::download_dir()
            .unwrap_or_else(|| std::path::PathBuf::from("."))
            .join(&output_path)
    } else {
        p
    };

    if let Some(parent) = output.parent() {
        tokio::fs::create_dir_all(parent)
            .await
            .map_err(|e| format!("Failed to create output directory: {}", e))?;
    }

    let output_str = output.to_string_lossy().to_string();

    let result = Command::new(yt_dlp_path())
        .args(["-f", &format_id, "-o", &output_str, "--merge-output-format", "mp4", &url])
        .output()
        .await
        .map_err(|e| format!("Failed to execute yt-dlp: {}", e))?;

    if !result.status.success() {
        return Err(format!("Download failed: {}", String::from_utf8_lossy(&result.stderr)));
    }

    Ok(output_str)
}

#[tauri::command]
pub async fn pick_download_folder(app: tauri::AppHandle) -> Result<Option<String>, String> {
    use tauri_plugin_dialog::DialogExt;
    let folder = app.dialog().file().blocking_pick_folder();
    Ok(folder.map(|p| p.to_string()))
}

#[tauri::command]
pub async fn fetch_image(url: String) -> Result<String, String> {
    use base64::Engine;
    let bytes = reqwest::get(&url)
        .await
        .map_err(|e| e.to_string())?
        .bytes()
        .await
        .map_err(|e| e.to_string())?;
    let b64 = base64::engine::general_purpose::STANDARD.encode(&bytes);
    Ok(format!("data:image/jpeg;base64,{}", b64))
}
