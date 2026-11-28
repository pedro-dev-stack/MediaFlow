use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct MediaInfo {
    pub id: String,
    pub webpage_url: String,
    pub title: String,
    pub thumbnail: Option<String>,
    pub duration: Option<u64>,
    pub source_name: String,
    pub formats: Vec<MediaFormat>,
    pub extract_date: String,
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
    pub default_format: String,
    pub theme: String,
    pub language: String,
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

impl Default for AppSettings {
    fn default() -> Self {
        Self {
            download_directory: Self::default_download_directory(),
            max_concurrent_downloads: 2,
            default_format: "bestaudio".to_string(),
            theme: "dark".to_string(),
            language: "en".to_string(),
        }
    }
}

impl AppSettings {
    pub fn default_download_directory() -> String {
        dirs::download_dir()
            .map(|p| p.to_string_lossy().to_string())
            .unwrap_or_else(|| ".".to_string())
    }
}
