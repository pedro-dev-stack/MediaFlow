use sqlx::SqlitePool;

pub struct Database {
    pool: SqlitePool,
}
