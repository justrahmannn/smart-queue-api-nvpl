const http = require("node:http");
const { createDatabase } = require("./db");

const db = createDatabase(process.env.DB_PATH);

const parseJsonBody = (req) =>
  new Promise((resolve, reject) => {
    let body = "";
    req.setEncoding("utf8");
    req.on("data", (chunk) => {
      body += chunk;
      if (body.length > 1_000_000) {
        reject(new Error("Request body too large"));
      }
    });
    req.on("end", () => {
      if (!body) {
        resolve({});
        return;
      }
      try {
        resolve(JSON.parse(body));
      } catch {
        reject(new Error("Invalid JSON"));
      }
    });
  });

function sendJson(res, statusCode, payload) {
  const body = JSON.stringify(payload);
  res.writeHead(statusCode, {
    "Content-Type": "application/json",
    "Content-Length": Buffer.byteLength(body),
  });
  res.end(body);
}

function getQueue() {
  return db
    .prepare(`
      SELECT id, name, createdAt, status
      FROM customers
      WHERE status = 'Waiting'
      ORDER BY createdAt ASC, id ASC
    `)
    .all();
}

function getCustomer(id) {
  const customer = db
    .prepare("SELECT id, name, createdAt, status FROM customers WHERE id = ?")
    .get(id);

  if (!customer) return null;

  let position = null;
  if (customer.status === "Waiting") {
    const row = db
      .prepare(`
        SELECT COUNT(*) AS count
        FROM customers
        WHERE status = 'Waiting'
          AND (createdAt < ? OR (createdAt = ? AND id <= ?))
      `)
      .get(customer.createdAt, customer.createdAt, customer.id);
    position = row.count;
  }

  return { ...customer, position };
}

function callNext() {
  db.exec("BEGIN IMMEDIATE");
  try {
    db.prepare(`
      UPDATE customers
      SET status = 'Completed'
      WHERE status = 'Serving'
    `).run();

    const customer = db
      .prepare(`
        SELECT id, name, createdAt, status
        FROM customers
        WHERE status = 'Waiting'
        ORDER BY createdAt ASC, id ASC
        LIMIT 1
      `)
      .get();

    if (!customer) {
      db.exec("COMMIT");
      return null;
    }

    db.prepare("UPDATE customers SET status = 'Serving' WHERE id = ?").run(customer.id);
    db.exec("COMMIT");
    return { ...customer, status: "Serving" };
  } catch (error) {
    db.exec("ROLLBACK");
    throw error;
  }
}

async function handler(req, res) {
  const url = new URL(req.url, "http://localhost");
  const queueMatch = url.pathname.match(/^\/api\/queue(?:\/([^/]+))?\/?$/);

  try {
    if (!queueMatch) {
      sendJson(res, 404, { error: "Not found" });
      return;
    }

    if (req.method === "POST" && url.pathname === "/api/queue") {
      const body = await parseJsonBody(req);
      if (typeof body.name !== "string" || !body.name.trim()) {
        sendJson(res, 400, { error: "name is required" });
        return;
      }

      const name = body.name.trim();
      const createdAt = new Date().toISOString();
      const result = db
        .prepare(
          "INSERT INTO customers (name, createdAt, status) VALUES (?, ?, 'Waiting')"
        )
        .run(name, createdAt);
      sendJson(res, 201, getCustomer(Number(result.lastInsertRowid)));
      return;
    }

    if (req.method === "POST" && url.pathname === "/api/queue/next") {
      const customer = callNext();
      if (!customer) {
        sendJson(res, 404, { error: "Queue is empty" });
        return;
      }
      sendJson(res, 200, customer);
      return;
    }

    if (req.method === "GET" && url.pathname === "/api/queue") {
      sendJson(res, 200, getQueue());
      return;
    }

    const rawId = queueMatch[1];
    if (rawId && /^\d+$/.test(rawId) === false) {
      sendJson(res, 400, { error: "Invalid customer id" });
      return;
    }

    if (rawId && req.method === "GET") {
      const customer = getCustomer(Number(rawId));
      if (!customer) {
        sendJson(res, 404, { error: "Customer not found" });
        return;
      }
      sendJson(res, 200, customer);
      return;
    }

    if (rawId && req.method === "DELETE") {
      const result = db.prepare("DELETE FROM customers WHERE id = ?").run(Number(rawId));
      if (result.changes === 0) {
        sendJson(res, 404, { error: "Customer not found" });
        return;
      }
      res.writeHead(204);
      res.end();
      return;
    }

    sendJson(res, 405, { error: "Method not allowed" });
  } catch (error) {
    const statusCode =
      error.message === "Invalid JSON" || error.message === "Request body too large"
        ? 400
        : 500;
    sendJson(res, statusCode, { error: error.message });
  }
}

const server = http.createServer((req, res) => {
  handler(req, res);
});

if (require.main === module) {
  const port = Number(process.env.PORT) || 3000;
  server.listen(port, () => {
    console.log(`Smart Queue API listening on http://localhost:${port}`);
  });

  process.on("SIGINT", () => {
    server.close();
    db.close();
  });
}

module.exports = { server, db, handler };
