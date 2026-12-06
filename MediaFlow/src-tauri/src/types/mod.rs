use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct MediaChapter {
    pub title: String,
    pub start_time: f64,
    pub end_time: Option<f64>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct MediaInfo {
    pub id: String,
    pub webpage_url: String,
    pub title: String,
    pub thumbnail: Option<String>,
    /// Miniatura de maior resolução encontrada em `thumbnails[]`.
    pub thumbnail_high: Option<String>,
    pub duration: Option<u64>,
    pub source_name: String,
    pub formats: Vec<MediaFormat>,
    pub extract_date: String,
    pub description: Option<String>,
    pub upload_date: Option<String>,
    pub view_count: Option<u64>,
    pub like_count: Option<u64>,
    #[serde(default)]
    pub tags: Vec<String>,
    #[serde(default)]
    pub chapters: Vec<MediaChapter>,
    /// Idiomas de legenda disponíveis (ex.: ["en", "pt"]).
    #[serde(default)]
    pub subtitles: Vec<String>,
    #[serde(default)]
    pub is_live: bool,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct MediaFormat {
    pub format_id: String,
    pub quality: String,
    pub ext: String,
    pub filesize: Option<u64>,
    pub format_note: Option<String>,
    pub vcodec: Option<String>,
    pub acodec: Option<String>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct AppSettings {
    pub download_directory: String,
    pub max_concurrent_downloads: u32,
    pub theme: String,
    #[serde(default = "default_true")]
    pub check_updates: bool,
    /// "none" | "chrome" | "edge" | "firefox" | "brave" | "opera" | "vivaldi"
    #[serde(default = "default_cookies_browser")]
    pub cookies_browser: String,
    /// Caminho para um cookies.txt (formato Netscape), opcional.
    #[serde(default)]
    pub cookies_file: String,
    /// Usa --impersonate (resolve "Instagram sent an empty media response").
    #[serde(default)]
    pub impersonate: bool,
    /// "keep" | "mp3" | "m4a"
    #[serde(default = "default_audio_format")]
    pub audio_format: String,
    #[serde(default = "default_true")]
    pub embed_metadata: bool,
    #[serde(default)]
    pub embed_thumbnail: bool,
    #[serde(default)]
    pub subtitles: bool,
    #[serde(default = "default_subtitle_langs")]
    pub subtitle_langs: String,
    #[serde(default)]
    pub split_chapters: bool,
    /// Proxy opcional para o yt-dlp (ex.: http://127.0.0.1:8080 ou socks5://...).
    #[serde(default)]
    pub proxy: String,
    /// Limite de velocidade do download (ex.: 5M). Vazio = sem limite.
    #[serde(default)]
    pub rate_limit: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct HistoryEntry {
    pub id: String,
    pub title: String,
    pub source_name: String,
    pub url: String,
    pub format_id: String,
    pub ext: String,
    pub quality: String,
    pub output_path: String,
    pub completed_at: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct UpdateInfo {
    pub current_version: String,
    pub latest_version: String,
    pub update_available: bool,
    pub release_name: Option<String>,
    pub release_url: Option<String>,
    pub published_at: Option<String>,
}

fn default_true() -> bool {
    true
}

fn default_cookies_browser() -> String {
    "none".to_string()
}

fn default_audio_format() -> String {
    "keep".to_string()
}

fn default_subtitle_langs() -> String {
    "pt,en".to_string()
}

impl Default for AppSettings {
    fn default() -> Self {
        Self {
            download_directory: Self::default_download_directory(),
            max_concurrent_downloads: 2,
            theme: "dark".to_string(),
            check_updates: true,
            cookies_browser: default_cookies_browser(),
            cookies_file: String::new(),
            impersonate: false,
            audio_format: default_audio_format(),
            embed_metadata: true,
            embed_thumbnail: false,
            subtitles: false,
            subtitle_langs: default_subtitle_langs(),
            split_chapters: false,
            proxy: String::new(),
            rate_limit: String::new(),
        }
    }
}

impl AppSettings {
    pub fn default_download_directory() -> String {
        dirs::download_dir()
            .map(|p| p.to_string_lossy().to_string())
            .unwrap_or_else(|| ".".to_string())
    }

    /// Navegador configurado para --cookies-from-browser, se houver.
    pub fn browser_cookies(&self) -> Option<&str> {
        let value = self.cookies_browser.trim();
        if value.is_empty() || value.eq_ignore_ascii_case("none") {
            None
        } else {
            Some(value)
        }
    }

    /// Caminho do cookies.txt configurado, se houver.
    pub fn cookies_file_path(&self) -> Option<&str> {
        let value = self.cookies_file.trim();
        if value.is_empty() {
            None
        } else {
            Some(value)
        }
    }
}
