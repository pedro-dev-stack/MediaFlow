use anyhow::Result;
use std::process::Command;
use std::path::PathBuf;
use uuid::Uuid;
use std::sync::Arc;
use tokio::sync::Mutex;

#[derive(Debug, Clone)]
pub struct DownloadJob {
    pub id: String,
    pub url: String,
    pub format_id: String,
    pub output_path: PathBuf,
    pub progress: f32,
    pub status: DownloadStatus,
    pub speed: Option<String>,
    pub error: Option<String>,
}

#[derive(Debug, Clone, Copy, PartialEq)]
pub enum DownloadStatus {
    Pending,
    Downloading,
    Completed,
    Failed,
    Cancelled,
}

pub struct DownloadManager {
    jobs: Arc<Mutex<Vec<DownloadJob>>>,
    max_concurrent: u32,
}

impl DownloadManager {
    pub fn new(max_concurrent: u32) -> Self {
        Self {
            jobs: Arc::new(Mutex::new(Vec::new())),
            max_concurrent,
        }
    }

    pub async fn start_download(&self, url: &str, format_id: &str, output_path: &str) -> Result<String> {
        let job_id = Uuid::new_v4().to_string();
        
        let output_path_buf = PathBuf::from(output_path);
        
        let job = DownloadJob {
            id: job_id.clone(),
            url: url.to_string(),
            format_id: format_id.to_string(),
            output_path: output_path_buf,
            progress: 0.0,
            status: DownloadStatus::Downloading,
            speed: None,
            error: None,
        };

        let mut jobs = self.jobs.lock().await;
        jobs.push(job);
        
        Ok(job_id)
    }

    pub async fn cancel_download(&self, job_id: &str) -> Result<()> {
        let mut jobs = self.jobs.lock().await;
        if let Some(job) = jobs.iter_mut().find(|j| j.id == job_id) {
            job.status = DownloadStatus::Cancelled;
        }
        Ok(())
    }

    pub async fn get_progress(&self, job_id: &str) -> Option<f32> {
        let jobs = self.jobs.lock().await;
        jobs.iter().find(|j| j.id == job_id).map(|j| j.progress)
    }

    pub fn spawn_download(_url: &str, _format_id: &str, _output_path: &PathBuf) -> Result<()> {
        // Aqui você implementaria o download real usando yt-dlp
        // Command::new("yt-dlp")
        //     .args(["-f", format_id, "-o", output_path, url])
        //     .spawn()?
        Ok(())
    }
}
