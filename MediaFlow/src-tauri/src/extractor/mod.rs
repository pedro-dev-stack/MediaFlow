use crate::types::{AppSettings, MediaChapter, MediaFormat, MediaInfo};
use anyhow::{anyhow, Result};
use serde_json::Value;
use std::path::PathBuf;
use tauri::{AppHandle, Manager};
use tokio::process::Command;
#[cfg(windows)]
#[allow(unused_imports)]
use std::os::windows::process::CommandExt;

/// Pasta onde o app guarda um yt-dlp atualizado (Settings → Extractor).
pub fn managed_bin_dir(app: &AppHandle) -> PathBuf {
    app.path()
        .app_data_dir()
        .unwrap_or_else(|_| PathBuf::from("."))
        .join("bin")
}

fn exe_dir() -> PathBuf {
    let exe = std::env::current_exe().unwrap_or_default();
    exe.parent().unwrap_or(std::path::Path::new(".")).to_path_buf()
}

fn dev_bin_dir() -> PathBuf {
    std::path::Path::new(env!("CARGO_MANIFEST_DIR")).join("bin")
}

/// true se o binário tiver o formato PE (Windows) — protege contra download truncado.
fn looks_like_binary(path: &std::path::Path) -> bool {
    if let Ok(meta) = std::fs::metadata(path) {
        meta.len() > 1024
    } else {
        false
    }
}

pub fn yt_dlp_path(app: &AppHandle) -> PathBuf {
    let name = format!("yt-dlp{}", std::env::consts::EXE_SUFFIX);

    // 1) versão atualizada pelo próprio app
    let managed = managed_bin_dir(app).join(&name);
    if looks_like_binary(&managed) {
        return managed;
    }

    // 2) sidecar copiado ao lado do executável
    let sidecar = exe_dir().join(&name);
    if looks_like_binary(&sidecar) {
        return sidecar;
    }

    let triple = std::env::consts::ARCH;
    let vendor_os = match std::env::consts::OS {
        "windows" => format!("{}-pc-windows-gnu", triple),
        "macos" => format!("{}-apple-darwin", triple),
        _ => format!("{}-unknown-linux-gnu", triple),
    };
    let sidecar_triple = exe_dir().join(format!("yt-dlp-{}{}", vendor_os, std::env::consts::EXE_SUFFIX));
    if looks_like_binary(&sidecar_triple) {
        return sidecar_triple;
    }

    // 3) bin/ do projeto (dev)
    let dev_simple = dev_bin_dir().join(&name);
    if cfg!(debug_assertions) && dev_simple.is_file() {
        return dev_simple;
    }
    let dev_triple = dev_bin_dir().join(format!("yt-dlp-{}{}", vendor_os, std::env::consts::EXE_SUFFIX));
    if cfg!(debug_assertions) && dev_triple.is_file() {
        return dev_triple;
    }

    sidecar
}

/// Pasta que contém o ffmpeg (usada em `--ffmpeg-location`).
pub fn ffmpeg_location(app: &AppHandle) -> Option<PathBuf> {
    let candidates = [
        managed_bin_dir(app),
        dev_bin_dir(),
        exe_dir(),
        PathBuf::from(env!("CARGO_MANIFEST_DIR")).join("bin"),
    ];

    for dir in candidates {
        let ffmpeg = dir.join(format!("ffmpeg{}", std::env::consts::EXE_SUFFIX));
        if ffmpeg.is_file() {
            return Some(dir);
        }
    }
    None
}

pub fn validate_url(url: &str) -> Result<()> {
    let parsed = tauri::Url::parse(url)?;
    anyhow::ensure!(
        matches!(parsed.scheme(), "http" | "https") && parsed.host().is_some(),
        "Enter a valid link starting with http:// or https://"
    );
    Ok(())
}

/// Perfis de autenticação, do mais completo para o mais "cru".
/// Vários sites (Instagram, Facebook, X) só respondem com sessão e/ou impersonation.
pub fn auth_profiles(settings: &AppSettings) -> Vec<Vec<String>> {
    let mut browser = Vec::new();
    if let Some(name) = settings.browser_cookies() {
        browser.push("--cookies-from-browser".to_string());
        browser.push(name.to_string());
    }

    let mut file = Vec::new();
    if let Some(path) = settings.cookies_file_path() {
        file.push("--cookies".to_string());
        file.push(path.to_string());
    }

    let impersonate = if settings.impersonate {
        vec!["--impersonate".to_string(), "chrome".to_string()]
    } else {
        Vec::new()
    };

    let mut profiles: Vec<Vec<String>> = Vec::new();
    let mut push = |args: Vec<String>| {
        if !profiles.contains(&args) {
            profiles.push(args);
        }
    };

    let mut combo = browser.clone();
    combo.extend(impersonate.clone());
    push(combo);
    push(browser.clone());

    let mut combo = file.clone();
    combo.extend(impersonate.clone());
    push(combo);
    push(file.clone());

    push(impersonate);

    // Sempre tenta sem autenticação (fallback para conteúdo público)
    push(Vec::new());

    profiles
}

pub fn base_command(app: &AppHandle) -> Command {
    let mut cmd = Command::new(yt_dlp_path(app));
    cmd.env("TEMP", std::env::temp_dir())
        .env("TMP", std::env::temp_dir())
        .env("USERPROFILE", dirs::home_dir().unwrap_or_default())
        .env("APPDATA", dirs::data_dir().unwrap_or_default());
    #[cfg(windows)]
    cmd.creation_flags(0x08000000); // CREATE_NO_WINDOW
    cmd
}

async fn run_extract(
    app: &AppHandle,
    settings: &AppSettings,
    auth: &[String],
    url: &str,
) -> Result<MediaInfo, String> {
    let mut cmd = base_command(app);
    cmd.arg("--ignore-config");

    // O proxy vale também para a extração (sites bloqueados exigem isso)
    let proxy = settings.proxy.trim();
    if !proxy.is_empty() {
        cmd.arg("--proxy").arg(proxy);
    }

    cmd.args(["--no-playlist", "--playlist-items", "1", "-J", "--"])
        .args(auth)
        .arg(url);

    let output = cmd
        .output()
        .await
        .map_err(|e| format!("Failed to execute yt-dlp: {e}"))?;

    if !output.status.success() {
        let stderr = String::from_utf8_lossy(&output.stderr).to_string();
        return Err(stderr);
    }

    let json_str = String::from_utf8_lossy(&output.stdout);
    let info: Value = serde_json::from_str(&json_str).map_err(|e| e.to_string())?;
    parse_media_info(&info, url).map_err(|e| e.to_string())
}

pub async fn extract_media_info(app: &AppHandle, settings: &AppSettings, url: &str) -> Result<MediaInfo> {
    validate_url(url)?;

    let mut last_error = String::new();

    for profile in auth_profiles(settings) {
        match run_extract(app, settings, &profile, url).await {
            Ok(info) => return Ok(info),
            Err(raw) => {
                let retry = is_auth_error(&raw) && !profile.is_empty();
                last_error = raw;
                if !retry {
                    break;
                }
            }
        }
    }

    if last_error.is_empty() {
        return Err(anyhow!("yt-dlp could not extract this link"));
    }

    Err(anyhow!("{}", friendly_error(&last_error)))
}

pub fn is_auth_error(raw: &str) -> bool {
    let lower = raw.to_lowercase();
    [
        "login required",
        "sign in",
        "cookies",
        "empty media response",
        "unable to extract data",
        "http error 403",
        "rate-limited",
        "forbidden",
        "private",
    ]
    .iter()
    .any(|needle| lower.contains(needle))
}

/// Traduz o stderr do yt-dlp em uma mensagem acionável (o texto bruto vira detalhe).
pub fn friendly_error(raw: &str) -> String {
    let lower = raw.to_lowercase();
    let error_line = raw
        .lines()
        .rev()
        .find(|line| line.contains("ERROR:"))
        .map(|line| line.trim())
        .unwrap_or("");

    let hint = if lower.contains("login required")
        || lower.contains("sign in to confirm")
        || lower.contains("please log in")
        || lower.contains("use --cookies")
        || lower.contains("rate-limited")
    {
        Some(
            "This content needs a signed-in session. Open Settings → Login and pick the browser where you are logged in, then try again.",
        )
    } else if lower.contains("instagram sent an empty media response")
        || lower.contains("unable to extract data")
    {
        Some(
            "Instagram blocked the request. Enable cookies and \"Impersonate a browser\" in Settings → Login, then try again.",
        )
    } else if lower.contains("private video") || lower.contains("this video is private") {
        Some("This media is private.")
    } else if lower.contains("video unavailable")
        || lower.contains("content isn't available")
        || lower.contains("this content isn't available")
    {
        Some("This media is unavailable, removed or region-locked.")
    } else if lower.contains("unsupported url") {
        Some("This link is not supported by the extractor.")
    } else if lower.contains("http error 403") || lower.contains("http error 429") {
        Some(
            "The site refused the request (403/429). Cookies usually fix this; if it persists, wait a few minutes.",
        )
    } else if lower.contains("requested format is not available") {
        Some("The selected format no longer exists. Extract the link again and pick another one.")
    } else if lower.contains("could not extract media id") || lower.contains("no video formats found")
    {
        Some("This link points to a profile or playlist, not a single video. Paste the video/reel URL.")
    } else if lower.contains("ffmpeg") {
        Some("FFmpeg is missing or failed. Make sure ffmpeg.exe is available next to the app.")
    } else {
        None
    };

    match hint {
        Some(hint) if !error_line.is_empty() => format!("{hint}\n\n{error_line}"),
        Some(hint) => hint.to_string(),
        None if !error_line.is_empty() => error_line.to_string(),
        None => raw.trim().chars().take(500).collect(),
    }
}

fn parse_media_info(info: &Value, url: &str) -> Result<MediaInfo> {
    // Playlist: o app baixa um arquivo por vez — avisa em vez de mostrar só o primeiro item
    if info.get("_type").and_then(Value::as_str) == Some("playlist") {
        let count = info
            .get("playlist_count")
            .and_then(Value::as_u64)
            .or_else(|| {
                info.get("entries")
                    .and_then(Value::as_array)
                    .map(|entries| entries.len() as u64)
            });
        let detail = count
            .map(|n| format!(" with {n} videos"))
            .unwrap_or_default();
        return Err(anyhow!(
            "This link is a playlist{detail}, and MediaFlow downloads one file at a time. Open the video you want and paste its own link."
        ));
    }

    let info_obj = info
        .get("entries")
        .and_then(|entries| entries.as_array())
        .and_then(|arr| arr.first())
        .unwrap_or(info);

    let id = info_obj
        .get("id")
        .and_then(|v| v.as_str())
        .unwrap_or("")
        .to_string();

    if id.is_empty() {
        return Err(anyhow!("Could not extract media ID"));
    }

    let title = info_obj
        .get("title")
        .and_then(|v| v.as_str())
        .unwrap_or("Unknown Title")
        .to_string();

    let uploader = info_obj
        .get("uploader")
        .or_else(|| info_obj.get("channel"))
        .or_else(|| info_obj.get("author"))
        .and_then(|v| v.as_str())
        .unwrap_or("Unknown")
        .to_string();

    let formats = info_obj
        .get("formats")
        .and_then(|v| v.as_array())
        .map(|formats| extract_formats(formats))
        .unwrap_or_default();

    Ok(MediaInfo {
        id,
        webpage_url: info_obj["webpage_url"].as_str().unwrap_or(url).to_owned(),
        title,
        thumbnail: opt_string(info_obj.get("thumbnail")),
        thumbnail_high: extract_high_thumbnail(info_obj),
        duration: opt_u64(info_obj.get("duration")),
        source_name: uploader,
        formats,
        extract_date: chrono::Utc::now().to_rfc3339(),
        description: opt_string(info_obj.get("description")),
        upload_date: format_upload_date(
            info_obj
                .get("upload_date")
                .or_else(|| info_obj.get("release_date")),
        ),
        view_count: opt_u64(info_obj.get("view_count")),
        like_count: opt_u64(info_obj.get("like_count")),
        tags: extract_tags(info_obj),
        chapters: extract_chapters(info_obj),
        subtitles: extract_subtitles(info_obj),
        is_live: info_obj
            .get("is_live")
            .and_then(|v| v.as_bool())
            .unwrap_or(false),
    })
}

fn opt_string(value: Option<&Value>) -> Option<String> {
    value
        .and_then(Value::as_str)
        .map(str::trim)
        .filter(|s| !s.is_empty())
        .map(str::to_owned)
}

/// `duration`/`filesize` chegam como float no JSON do yt-dlp.
fn opt_u64(value: Option<&Value>) -> Option<u64> {
    let value = value?;
    value
        .as_u64()
        .or_else(|| value.as_f64().filter(|f| f.is_finite() && *f >= 0.0).map(|f| f as u64))
}

fn format_upload_date(value: Option<&Value>) -> Option<String> {
    let raw = value?.as_str()?.trim();
    if raw.len() == 8 && raw.chars().all(|c| c.is_ascii_digit()) {
        return Some(format!("{}-{}-{}", &raw[0..4], &raw[4..6], &raw[6..8]));
    }
    if raw.is_empty() {
        None
    } else {
        Some(raw.to_owned())
    }
}

fn extract_high_thumbnail(info: &Value) -> Option<String> {
    let thumbnails = info.get("thumbnails").and_then(Value::as_array)?;
    thumbnails
        .iter()
        .filter_map(|thumb| {
            let url = thumb.get("url")?.as_str()?.to_string();
            let width = thumb.get("width").and_then(Value::as_u64).unwrap_or(0);
            Some((width, url))
        })
        .max_by_key(|(width, _)| *width)
        .map(|(_, url)| url)
}

fn extract_tags(info: &Value) -> Vec<String> {
    info.get("tags")
        .and_then(Value::as_array)
        .map(|tags| {
            tags.iter()
                .filter_map(Value::as_str)
                .map(str::trim)
                .filter(|tag| !tag.is_empty())
                .take(40)
                .map(str::to_owned)
                .collect()
        })
        .unwrap_or_default()
}

fn extract_chapters(info: &Value) -> Vec<MediaChapter> {
    info.get("chapters")
        .and_then(Value::as_array)
        .map(|chapters| {
            chapters
                .iter()
                .filter_map(|chapter| {
                    let start_time = chapter.get("start_time").and_then(Value::as_f64)?;
                    let title = chapter
                        .get("title")
                        .and_then(Value::as_str)
                        .map(str::trim)
                        .filter(|t| !t.is_empty())
                        .unwrap_or("Chapter")
                        .to_owned();
                    Some(MediaChapter {
                        title,
                        start_time,
                        end_time: chapter.get("end_time").and_then(Value::as_f64),
                    })
                })
                .collect()
        })
        .unwrap_or_default()
}

fn extract_subtitles(info: &Value) -> Vec<String> {
    info.get("subtitles")
        .and_then(Value::as_object)
        .map(|map| map.keys().cloned().collect())
        .unwrap_or_default()
}

fn extract_formats(formats: &[Value]) -> Vec<MediaFormat> {
    formats
        .iter()
        .filter_map(|format| {
            let format_id = format.get("format_id")?.as_str()?.to_string();
            let ext = format.get("ext")?.as_str()?.to_string();

            if format["vcodec"] == "none" && format["acodec"] == "none" {
                return None;
            }
            if format["has_drm"] == true {
                return None;
            }

            let quality = format
                .get("height")
                .and_then(|v| v.as_u64())
                .map(|q| format!("{q}p"))
                .or_else(|| format["format_note"].as_str().map(str::to_owned))
                .unwrap_or_else(|| "unknown".to_string());

            let filesize = format
                .get("filesize")
                .or_else(|| format.get("filesize_approx"))
                .and_then(|v| {
                    v.as_u64()
                        .or_else(|| v.as_f64().map(|f| f.max(0.0) as u64))
                });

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

#[cfg(test)]
mod tests {
    use super::friendly_error;

    #[test]
    fn maps_login_errors_to_actionable_advice() {
        let message = friendly_error("WARNING: something\nERROR: [Instagram] Requested content is not available, rate-limited, or login required");
        assert!(message.contains("Settings → Login"));
        assert!(message.contains("ERROR: [Instagram]"));
    }

    #[test]
    fn keeps_unknown_errors_short() {
        let message = friendly_error("ERROR: [generic] Something odd happened\n");
        assert_eq!(message, "ERROR: [generic] Something odd happened");
    }

    #[test]
    fn flags_profile_links() {
        let message = friendly_error("ERROR: Could not extract media ID");
        assert!(message.contains("profile or playlist"));
    }
}
