use crate::types::{MediaFormat, MediaInfo};
use anyhow::{anyhow, Result};
use serde_json::Value;
use tokio::process::Command;
#[cfg(windows)]
#[allow(unused_imports)]
use std::os::windows::process::CommandExt;

pub fn yt_dlp_path() -> std::path::PathBuf {
    let exe = std::env::current_exe().unwrap_or_default();
    let exe_dir = exe.parent().unwrap_or(std::path::Path::new("."));

    // Em dev/release o Tauri copia o sidecar para o mesmo dir do executável
    let name = format!("yt-dlp{}", std::env::consts::EXE_SUFFIX);
    let sidecar = exe_dir.join(&name);
    if sidecar.exists() {
        return sidecar;
    }

    // Tauri renomeia sidecars com o target triple (ex: yt-dlp-x86_64-pc-windows-gnu.exe)
    let triple = std::env::consts::ARCH;
    let os = std::env::consts::OS;
    let vendor_os = match os {
        "windows" => format!("{}-pc-windows-gnu", triple),
        "macos"   => format!("{}-apple-darwin", triple),
        _         => format!("{}-unknown-linux-gnu", triple),
    };
    let sidecar_triple = exe_dir.join(format!("yt-dlp-{}{}", vendor_os, std::env::consts::EXE_SUFFIX));
    if sidecar_triple.exists() {
        return sidecar_triple;
    }

    // Fallback dev: bin/ relativo à raiz do projeto (tenta nome simples e com triple)
    let manifest_bin = std::path::Path::new(env!("CARGO_MANIFEST_DIR")).join("bin");
    let dev_simple = manifest_bin.join(&name);
    if cfg!(debug_assertions) && dev_simple.is_file() {
        return dev_simple;
    }
    let dev_triple = manifest_bin.join(format!("yt-dlp-{}{}", vendor_os, std::env::consts::EXE_SUFFIX));
    if cfg!(debug_assertions) && dev_triple.is_file() {
        return dev_triple;
    }

    sidecar
}

pub fn validate_url(url: &str) -> Result<()> {
    let parsed = tauri::Url::parse(url)?;
    anyhow::ensure!(matches!(parsed.scheme(), "http" | "https") && parsed.host().is_some(), "Expected an HTTP(S) media URL");
    Ok(())
}

pub async fn extract_media_info(url: &str) -> Result<MediaInfo> {
    validate_url(url)?;
    let mut cmd = Command::new(yt_dlp_path());
    cmd.args(["--ignore-config", "--no-playlist", "--playlist-items", "1", "-J", "--", url])
        .env("TEMP", std::env::temp_dir())
        .env("TMP", std::env::temp_dir())
        .env("USERPROFILE", dirs::home_dir().unwrap_or_default())
        .env("APPDATA", dirs::data_dir().unwrap_or_default());
    #[cfg(windows)]
    cmd.creation_flags(0x08000000); // CREATE_NO_WINDOW
    let output = cmd
        .output()
        .await
        .map_err(|e| anyhow!("Failed to execute yt-dlp: {}", e))?;

    if !output.status.success() {
        let stderr = String::from_utf8_lossy(&output.stderr);
        return Err(anyhow!("yt-dlp extraction failed: {}", stderr));
    }

    let json_str = String::from_utf8_lossy(&output.stdout);
    let info: Value = serde_json::from_str(&json_str)?;

    // Para playlists, pegar o primeiro item
    let entries = info.get("entries");
    
    let info_obj = if let Some(entries) = entries {
        entries.as_array()
            .and_then(|arr| arr.first())
            .unwrap_or(&info)
    } else {
        &info
    };

    let id = info_obj.get("id")
        .and_then(|v| v.as_str())
        .unwrap_or("")
        .to_string();

    let title = info_obj.get("title")
        .and_then(|v| v.as_str())
        .unwrap_or("Unknown Title")
        .to_string();

    let thumbnail = info_obj.get("thumbnail")
        .and_then(|v| v.as_str())
        .map(|s| s.to_string());

    let duration = info_obj.get("duration")
        .and_then(|v| v.as_u64());

    let uploader = info_obj.get("uploader")
        .or_else(|| info_obj.get("channel"))
        .or_else(|| info_obj.get("author"))
        .and_then(|v| v.as_str())
        .unwrap_or("Unknown");

    if id.is_empty() {
        return Err(anyhow!("Could not extract media ID"));
    }

    let formats = info_obj.get("formats")
        .and_then(|v| v.as_array())
        .map(|formats| extract_formats(formats))
        .unwrap_or_default();

    let extract_date = chrono::Utc::now().to_rfc3339();

    Ok(MediaInfo {
        id,
        webpage_url: info_obj["webpage_url"].as_str().unwrap_or(url).to_owned(),
        title,
        thumbnail,
        duration,
        source_name: uploader.to_string(),
        formats,
        extract_date,
    })
}

fn extract_formats(formats: &[Value]) -> Vec<MediaFormat> {
    formats.iter()
        .filter_map(|format| {
            let format_id = format.get("format_id")?.as_str()?.to_string();
            let ext = format.get("ext")?.as_str()?.to_string();

            if format["vcodec"] == "none" && format["acodec"] == "none" { return None; }
            if format["has_drm"] == true { return None; }
            let quality = format.get("height")
                .and_then(|v| v.as_u64())
                .map(|q| format!("{}p", q))
                .or_else(|| format["format_note"].as_str().map(str::to_owned))
                .unwrap_or_else(|| "unknown".to_string());

            let filesize = format.get("filesize")
                .or_else(|| format.get("filesize_bytes"))
                .and_then(|v| v.as_u64());

            Some(MediaFormat {
                format_id,
                quality,
                ext,
                filesize,
                format_note: format["format_note"].as_str().map(str::to_owned),
                vcodec: format["vcodec"].as_str().map(str::to_owned),
                acodec: format["acodec"].as_str().map(str::to_owned),
            })
        })
        .collect()
}
