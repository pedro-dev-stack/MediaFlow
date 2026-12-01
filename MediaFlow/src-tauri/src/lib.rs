pub mod commands;
pub mod events;
pub mod extractor;
pub mod types;

use commands::CancelRegistry;
use std::{collections::HashMap, sync::{Arc, Mutex}};

pub fn run() {
    tauri::Builder::default()
        .manage(CancelRegistry(Arc::new(Mutex::new(HashMap::new()))))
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
            commands::pick_download_folder,
            commands::fetch_image,
            commands::diagnose_download,
        ])
        .run(tauri::generate_context!())
        .expect("error while running tauri application");
}
