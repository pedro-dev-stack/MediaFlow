pub mod commands;
pub mod events;
pub mod extractor;
pub mod types;

use commands::{DownloadControl, DownloadLimiter};
use std::{
    collections::HashMap,
    sync::{Arc, Mutex},
};

pub fn run() {
    tauri::Builder::default()
        .manage(DownloadControl(Arc::new(Mutex::new(HashMap::new()))))
        .manage(DownloadLimiter::new(2))
        .plugin(tauri_plugin_dialog::init())
        .plugin(tauri_plugin_notification::init())
        .invoke_handler(tauri::generate_handler![
            commands::extract_media_info_handler,
            commands::load_settings_handler,
            commands::save_settings_handler,
            commands::load_history_handler,
            commands::clear_history_handler,
            commands::start_download_handler,
            commands::cancel_download_handler,
            commands::pause_download_handler,
            commands::pick_download_folder,
            commands::pick_file,
            commands::fetch_image,
            commands::app_version,
            commands::check_for_updates,
            commands::yt_dlp_version,
            commands::update_yt_dlp,
            commands::open_external,
            commands::open_folder,
            commands::open_path,
        ])
        .run(tauri::generate_context!())
        .expect("error while running tauri application");
}
