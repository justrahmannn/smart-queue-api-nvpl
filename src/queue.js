function createQueueService(db) {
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

  function add(name) {
    const createdAt = new Date().toISOString();
    const result = db
      .prepare("INSERT INTO customers (name, createdAt, status) VALUES (?, ?, 'Waiting')")
      .run(name, createdAt);
    return getCustomer(Number(result.lastInsertRowid));
  }

  function list() {
    return db
      .prepare(`
        SELECT id, name, createdAt, status
        FROM customers
        WHERE status = 'Waiting'
        ORDER BY createdAt ASC, id ASC
      `)
      .all();
  }

  function next() {
    db.exec("BEGIN IMMEDIATE");
    try {
      db.prepare("UPDATE customers SET status = 'Completed' WHERE status = 'Serving'").run();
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

  function remove(id) {
    return db.prepare("DELETE FROM customers WHERE id = ?").run(id).changes > 0;
  }

  return { add, list, get: getCustomer, next, remove };
}

module.exports = { createQueueService };
