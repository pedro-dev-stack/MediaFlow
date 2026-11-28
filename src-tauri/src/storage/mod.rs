use sqlx::SqlitePool;
use crate::types::{AppSettings, MediaInfo};
use crate::services::download_manager::DownloadJob;

pub struct StorageService {
    pool: SqlitePool,
}

impl StorageService {
    pub async fn new(db: SqlitePool) -> Self {
        Self { pool: db }
    }

    pub async fn init(&self) -> anyhow::Result<()> {
        sqlx::query(
            r#"
            CREATE TABLE IF NOT EXISTS media_items (
                id TEXT PRIMARY KEY,
                source_url TEXT NOT NULL,
                title TEXT NOT NULL,
                thumbnail TEXT,
                duration INTEGER,
                source_name TEXT NOT NULL,
                extract_date TEXT NOT NULL
            );
            "#,
        )
        .execute(&self.pool)
        .await?;

        sqlx::query(
            r#"
            CREATE TABLE IF NOT EXISTS download_jobs (
                id TEXT PRIMARY KEY,
                media_id TEXT NOT NULL,
                format TEXT NOT NULL,
                quality TEXT NOT NULL,
                status TEXT NOT NULL,
                progress REAL DEFAULT 0,
                speed TEXT,
                output_path TEXT,
                error_message TEXT,
                created_at TEXT NOT NULL,
                completed_at TEXT
            );
            "#,
        )
        .execute(&self.pool)
        .await?;

        sqlx::query(
            r#"
            CREATE TABLE IF NOT EXISTS app_settings (
                id INTEGER PRIMARY KEY CHECK (id = 1),
                download_directory TEXT NOT NULL DEFAULT '',
                max_concurrent_downloads INTEGER NOT NULL DEFAULT 2,
                default_format TEXT NOT NULL DEFAULT 'bestaudio',
                theme TEXT NOT NULL DEFAULT 'dark',
                language TEXT NOT NULL DEFAULT 'en'
            );
            "#,
        )
        .execute(&self.pool)
        .await?;

        sqlx::query("INSERT OR IGNORE INTO app_settings (id) VALUES (1)")
            .execute(&self.pool)
            .await?;

        Ok(())
    }
}
