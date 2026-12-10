const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const os = require("node:os");
const path = require("node:path");

const { createDatabase } = require("../src/db");
const { createQueueService } = require("../src/queue");

test("queue operations and positions", () => {
  const tempDir = fs.mkdtempSync(path.join(os.tmpdir(), "smart-queue-"));
  const db = createDatabase(path.join(tempDir, "test.db"));
  const queue = createQueueService(db);

  const first = queue.add("Ali");
  const second = queue.add("Leyla");

  assert.equal(queue.list().length, 2);
  assert.equal(queue.get(first.id).position, 1);
  assert.equal(queue.get(second.id).position, 2);

  assert.equal(queue.next().id, first.id);
  assert.equal(queue.get(first.id).status, "Serving");
  assert.equal(queue.next().id, second.id);
  assert.equal(queue.get(first.id).status, "Completed");

  assert.equal(queue.remove(second.id), true);
  assert.equal(queue.get(second.id), null);
  db.close();
});
