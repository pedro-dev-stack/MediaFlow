pub enum AppEvent {
    DownloadProgress { job_id: String, progress: f32 },
    DownloadCompleted { job_id: String },
    DownloadFailed { job_id: String, error: String },
}
