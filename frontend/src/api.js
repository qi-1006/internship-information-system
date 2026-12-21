export const pages = import.meta.env.MODE === "pages";
export async function api(path, method = "GET", body) {
  if (pages) {
    // Match HTTP semantics: each response must be a fresh snapshot for Vue.
    const { simulate } = await import("./preview.js");
    return structuredClone(simulate(path, method, body));
  }
  const headers = {};
  const token = sessionStorage.getItem("campus");
  if (token) headers.Authorization = "Bearer " + token;
  const form = body instanceof FormData;
  if (!form) headers["Content-Type"] = "application/json";
  const res = await fetch("/api/v1" + path, {
    method,
    headers,
    body: form ? body : JSON.stringify(body),
  });
  const raw = await res.text();
  let result;
  try {
    result = raw ? JSON.parse(raw) : null;
  } catch {
    throw Error("请检查后端服务是否已启动");
  }
  if (res.status === 401) sessionStorage.removeItem("campus");
  if (!res.ok) throw Error(result?.message || "请求失败，请检查输入或重新登录");
  return result;
}
