// In-memory walkthrough only. No credentials or form data leave this tab.
import sample from "../../backend/src/main/resources/demo.json";
const categories = sample.categories.map((name, i) => ({
  id: i + 1,
  name,
  status: "ENABLED",
}));
const companies = [...new Set(sample.jobs.map((j) => j.companyName))].map(
  (companyName, i) => ({ id: i + 1, companyName }),
);
let jobs = sample.jobs.map((j, i) => ({
  ...j,
  id: i + 1,
  enterpriseId: companies.find((c) => c.companyName === j.companyName).id,
  deadline: new Date(Date.now() + (20 + i) * 86400000)
    .toISOString()
    .slice(0, 10),
  status: i === 12 ? "PENDING" : "PUBLISHED",
  version: 0,
}));
let favorites = [],
  apps = [],
  user = null;
const users = ["student", "company", "admin"].map((username, i) => ({
  username,
  role: ["STUDENT", "ENTERPRISE", "ADMIN"][i],
  id: i + 1,
  realName: ["林小满", "云栈科技", "平台管理员"][i],
  status: "ENABLED",
}));
export function simulate(url, method, d) {
  const [path, qs] = url.split("?"),
    q = Object.fromEntries(new URLSearchParams(qs));
  const parts = path.split("/"),
    id = Number(parts[3]),
    action = parts[4];
  if (path === "/auth/login") {
    user = users.find((u) => u.username === d.username);
    if (!user) throw Error("请选择演示角色");
    return { user };
  }
  if (path === "/auth/logout") {
    user = null;
    return;
  }
  if (path === "/users/me" && method === "GET") return user;
  if (path === "/admin/users") return users;
  if (path === "/admin/enterprises") return companies;
  if (path === "/admin/logs") return [];
  if (path === "/admin/dashboard")
    return {
      users: companies.length + 2,
      students: 1,
      companies: companies.length,
      jobs: jobs.length,
      pending: jobs.filter((j) => j.status === "PENDING").length,
      applications: apps.length,
      counts: categories.map((c) => ({
        cid: c.id,
        total: jobs.filter((j) => j.categoryId === c.id).length,
      })),
    };
  if (path.endsWith("/categories") && method === "GET") return categories;
  if (path.startsWith("/jobs/")) return jobs.find((j) => j.id == parts[2]);
  if (path.endsWith("/jobs") && method === "GET") {
    let rows = jobs.filter(
      (j) =>
        (path != "/jobs" || j.status === "PUBLISHED") &&
        (!path.startsWith("/enterprise") || j.enterpriseId === 1) &&
        (!q.status || j.status === q.status) &&
        (!q.keyword || (j.title + j.companyName).includes(q.keyword)) &&
        (!q.city || j.city === q.city) &&
        (!q.categoryId || j.categoryId == q.categoryId),
    );
    if (path === "/admin/jobs") {
      rows.sort((a,b) => Number(b.status === "PENDING") - Number(a.status === "PENDING"));
    }
    if (q.sort === "salary") rows.sort((a, b) => b.salaryMax - a.salaryMax);
    return {
      total: rows.length,
      records: rows.slice((q.page - 1) * q.size, q.page * q.size),
    };
  }
  if (parts[2] === "jobs") {
    let j = jobs.find((j) => j.id === id);
    if (method === "DELETE") {
      jobs = jobs.filter((row) => row !== j);
      return;
    }
    if (action) {
      j.status = {
        submit: "PENDING",
        approve: "PUBLISHED",
        reject: "REJECTED",
        offline: "OFFLINE",
      }[action];
      j.auditComment = d.reason;
      return;
    }
    let c = companies.find((c) => c.id === d.enterpriseId) || companies[0];
    if (!j) {
      j = { id: Date.now() };
      jobs.unshift(j);
    }
    Object.assign(j, d, {
      status: "DRAFT",
      enterpriseId: c.id,
      companyName: c.companyName,
    });
    return j;
  }
  if (path === "/favorites")
    return jobs.filter((j) => favorites.includes(j.id));
  if (path.startsWith("/favorites/")) {
    let key = Number(parts[2]);
    favorites = favorites.filter((x) => x !== key);
    if (method === "PUT") favorites.push(key);
    return;
  }
  if (path === "/applications" && method === "POST") {
    let old = apps.find((a) => a.application.jobId === d.jobId);
    if (old && old.application.status !== "WITHDRAWN")
      throw Error("该岗位已申请");
    apps = apps.filter((a) => a !== old);
    apps.unshift({
      application: { ...d, status: "PENDING", id: Date.now() },
      studentName: "林小满",
      title: jobs.find((j) => j.id === d.jobId).title,
    });
    return;
  }
  if (method === "GET" && path.endsWith("/applications"))
    return path === "/applications"
      ? apps
      : apps.filter(
          (a) =>
            a.application.status !== "WITHDRAWN" &&
            jobs.some(
              (j) => j.id === a.application.jobId && j.enterpriseId === 1,
            ),
        );
  if (method === "PATCH" && path.includes("applications/")) {
    apps.find(
      (a) => a.application.id === Number(parts[1] === "enterprise" ? parts[3] : parts[2]),
    ).application.status = d.status || "WITHDRAWN";
    return;
  }
  throw Error("此功能需在 Spring Boot 完整版使用");
}
