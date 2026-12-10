CREATE TABLE IF NOT EXISTS customers (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT NOT NULL,
    created_at INTEGER NOT NULL,
    status TEXT NOT NULL CHECK (status IN ('WAITING', 'SERVING', 'COMPLETED'))
);

CREATE INDEX IF NOT EXISTS idx_customers_status_created
    ON customers(status, created_at, id);
