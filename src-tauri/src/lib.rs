pub mod commands;
pub mod config;
pub mod db;
pub mod error;
pub mod events;
pub mod extractor;
pub mod services;
pub mod storage;
pub mod types;

pub fn run() {
    tauri::Builder::default()
        .plugin(tauri_plugin_dialog::init())
        .invoke_handler(tauri::generate_handler![
            commands::extract_media_info_handler,
            commands::load_settings_handler,
            commands::save_settings_handler,
            commands::start_download_handler,
            commands::pick_download_folder,
            commands::fetch_image,
        ])
        .run(tauri::generate_context!())
        .expect("error while running tauri application");
}
