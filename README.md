# Smart Queue API

A simple queue management REST API built with Node.js and SQLite.

## Technologies

- Node.js 22+ (HTTP server)
- Built-in `node:sqlite` database module
- SQLite database
- Node.js built-in test runner

No third-party runtime dependencies are required.

## Features

- Add a customer to the queue
- List waiting customers
- Return a customer's queue position
- Call the next customer
- Remove a customer
- Customer statuses: `Waiting`, `Serving`, `Completed`

## API Endpoints

| Method | Endpoint | Description |
| --- | --- | --- |
| `POST` | `/api/queue` | Add customer; body: `{"name":"Ali"}` |
| `GET` | `/api/queue` | List waiting customers |
| `GET` | `/api/queue/{id}` | Get customer and queue position |
| `POST` | `/api/queue/next` | Call the next waiting customer |
| `DELETE` | `/api/queue/{id}` | Remove a customer |

Example:

```bash
curl -X POST http://localhost:3000/api/queue \
  -H "Content-Type: application/json" \
  -d '{"name":"Ali"}'
```

## Database

SQLite is used by default and stored at `queue.db` in the project root. The table is created automatically at startup.

The following schema is used:

```sql
CREATE TABLE customers (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  name TEXT NOT NULL,
  createdAt TEXT NOT NULL,
  status TEXT NOT NULL
);
```

Set `DB_PATH` to use another database file:

```bash
DB_PATH=./data/queue.db npm start
```

## Running Locally

Requirements: Node.js 22 or newer.

```bash
npm start
```

The API starts at `http://localhost:3000`. Use `PORT` to change the port:

```bash
PORT=8080 npm start
```

Run tests:

```bash
npm test
```

## Concurrency for `/api/queue/next`

Calling `/next` uses a SQLite transaction with `BEGIN IMMEDIATE`. This serializes callers and gives each request exclusive write access until the next waiting customer is selected and marked `Serving`. As a result, two simultaneous calls can never return the same customer. If no waiting customer exists, the API returns `404`.
