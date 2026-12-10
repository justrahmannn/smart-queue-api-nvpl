# Smart Queue API

A queue management REST API built with Java, Spring Boot, JDBC, and SQLite.

## Requirements

- Java 21
- Maven 3.9+

## Run

```powershell
mvn spring-boot:run
```

The API listens on `http://localhost:3000`. SQLite creates `queue.db` in the project directory on first start. To use a different file or port:

```powershell
$env:DB_PATH = "C:\data\queue.db"
$env:PORT = "8080"
mvn spring-boot:run
```

## API

| Method | Endpoint | Description |
| --- | --- | --- |
| `POST` | `/api/queue` | Add a customer (`{"name":"Ali"}`) |
| `GET` | `/api/queue` | List waiting customers |
| `GET` | `/api/queue/{id}` | Get customer and waiting position |
| `POST` | `/api/queue/next` | Call the next customer |
| `DELETE` | `/api/queue/{id}` | Remove a customer |

Customer statuses are `Waiting`, `Serving`, and `Completed`. Queue positions are returned for customers who are still waiting.

## Database

SQLite stores customer records in the `customers` table. The schema and index are created from `src/main/resources/schema.sql` when the application starts.

## Concurrent `/next` requests

`callNext` runs inside a database transaction. SQLite is configured for `IMMEDIATE` transactions with a busy timeout, so a request obtains the write lock before selecting a waiting customer. Concurrent requests are serialized: one request marks the first customer `Serving` before the next request can select its customer.

## Tests

```powershell
mvn test
```

The tests cover the API endpoints, queue positions, status transitions, validation, deletion, and simultaneous `/next` calls.
