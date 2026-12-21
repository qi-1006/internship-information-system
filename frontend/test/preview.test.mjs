import assert from "node:assert/strict";
import test from "node:test";
import { createServer } from "vite";

test("Pages preview supports the student, employer and moderator walkthrough", async () => {
  const vite = await createServer({server: {middlewareMode: true, hmr: false}});
  try {
    const { simulate } = await vite.ssrLoadModule("/src/preview.js");
    const get = (url) => simulate(url, "GET");
    const login = (username) => simulate("/auth/login", "POST", { username });
    login("student");
    const job = get("/jobs?page=1&size=6").records[0];
    simulate("/applications", "POST", { jobId: job.id });
    login("company");
    const { application } = get("/enterprise/applications")[0];
    for (const status of ["REVIEWING", "ACCEPTED"]) {
      simulate("/enterprise/applications/" + application.id, "PATCH", { status });
    }
    login("student");
    assert.equal(get("/applications")[0].application.status, "ACCEPTED");
    login("admin");
    const pending = get("/admin/jobs?page=1&size=6").records[0];
    assert.equal(pending.status, "PENDING");
    simulate("/admin/jobs/" + pending.id + "/approve", "POST", {});
    assert.equal(get("/admin/dashboard").pending, 0);
  } finally {
    await vite.close();
  }
});
