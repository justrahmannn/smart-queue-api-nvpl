const { DatabaseSync } = require("node:sqlite");
const path = require("node:path");

function createDatabase(databasePath) {
  const resolvedPath = databasePath || path.join(__dirname, "..", "queue.db");
  const db = new DatabaseSync(resolvedPath);

  db.exec(`
    PRAGMA journal_mode = WAL;
    PRAGMA busy_timeout = 5000;

    CREATE TABLE IF NOT EXISTS customers (
      id INTEGER PRIMARY KEY AUTOINCREMENT,
      name TEXT NOT NULL,
      createdAt TEXT NOT NULL,
      status TEXT NOT NULL CHECK(status IN ('Waiting', 'Serving', 'Completed'))
    );

    CREATE INDEX IF NOT EXISTS idx_customers_status_created
    ON customers(status, createdAt, id);
  `);

  return db;
}

module.exports = { createDatabase };
