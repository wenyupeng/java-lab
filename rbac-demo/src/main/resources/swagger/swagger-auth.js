// The auth cookie is HttpOnly; obtain its matching token through the existing JSON endpoint.
// Keep credentials in this page's memory and never attach CSRF tokens to external servers.
async function repairSwaggerRequestInterceptor(request) {
  const url = new URL(request.url, window.location.href);
  const authPath = /\/api\/v1\/auth\/(login|refresh|logout)$/;
  if (url.origin !== window.location.origin || (request.method || "GET").toUpperCase() !== "POST" || !authPath.test(url.pathname)) {
    return request;
  }

  const csrfUrl = new URL(url.href);
  csrfUrl.pathname = url.pathname.replace(authPath, "/api/v1/auth/csrf");
  csrfUrl.search = "";
  csrfUrl.hash = "";

  const response = await fetch(csrfUrl.href, { credentials: "same-origin", cache: "no-store" });
  if (!response.ok) throw new Error("获取 CSRF 令牌失败，请检查后端服务后重试。");

  const csrf = await response.json();
  if (csrf.headerName !== "X-CSRF-TOKEN" || typeof csrf.token !== "string" || !csrf.token) {
    throw new Error("CSRF 响应无效，请检查后端配置。");
  }
  request.headers = request.headers || {};
  request.headers[csrf.headerName] = csrf.token;
  request.credentials = "same-origin";

  return request;
}
