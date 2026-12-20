/* Thin wrapper around fetch for the NiyamAtlas API. */
(function () {
  const config = window.NIYAM_CONFIG || {};
  const base = (config.API_BASE_URL || "http://localhost:8080/api").replace(/\/+$/, "");
  const TOKEN_KEY = "niyamatlas.token";

  // Free hosting puts the server to sleep when idle. Waking it takes up to about a minute,
  // so connection failures are retried for roughly that long before giving up.
  const RETRY_DELAYS_MS = config.RETRY_DELAYS_MS || [2000, 3000, 5000, 5000, 8000, 8000, 10000, 10000];
  const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

  const Session = {
    get token() { return sessionStorage.getItem(TOKEN_KEY); },
    save(token) { sessionStorage.setItem(TOKEN_KEY, token); },
    clear() { sessionStorage.removeItem(TOKEN_KEY); },
  };

  class ApiError extends Error {
    constructor(message, status) { super(message); this.status = status; }
  }

  // Only requests that are safe to repeat are retried: reads, sign-in and registration.
  function isRetryable(method, path) {
    return method === "GET" || path === "/auth/login" || path === "/auth/register";
  }

  /** Returns the fetch Response, or null if the server could not be reached at all. */
  async function send(url, options, retry) {
    let attempt = 0;
    let announced = false;
    for (;;) {
      let response = null;
      try { response = await fetch(url, options); } catch (e) { response = null; }
      const down = response === null || response.status === 502 || response.status === 503 || response.status === 504;
      if (!down || !retry || attempt >= RETRY_DELAYS_MS.length) {
        if (announced) window.dispatchEvent(new Event("niyam:awake"));
        return response;
      }
      if (!announced) {
        announced = true;
        window.dispatchEvent(new Event("niyam:waking"));
      }
      await sleep(RETRY_DELAYS_MS[attempt++]);
    }
  }

  async function request(path, { method = "GET", body, params } = {}) {
    let url = base + path;
    if (params) {
      const query = new URLSearchParams();
      Object.entries(params).forEach(([key, value]) => {
        if (value !== "" && value !== null && value !== undefined && value !== false) query.set(key, value);
      });
      const text = query.toString();
      if (text) url += "?" + text;
    }
    const headers = {};
    if (body !== undefined) headers["Content-Type"] = "application/json";
    if (Session.token) headers["Authorization"] = "Bearer " + Session.token;

    const options = { method, headers, body: body === undefined ? undefined : JSON.stringify(body) };
    const response = await send(url, options, isRetryable(method, path));
    if (response === null) {
      throw new ApiError("Can't reach the server. Check your connection and the API address in js/config.js.", 0);
    }

    let data = null;
    if (response.status !== 204) {
      const text = await response.text();
      if (text) { try { data = JSON.parse(text); } catch (e) { data = null; } }
    }
    if (!response.ok) {
      const isLogin = path === "/auth/login";
      if (response.status === 401 && !isLogin) {
        Session.clear();
        window.dispatchEvent(new Event("niyam:signed-out"));
      }
      throw new ApiError((data && data.message) || "Request failed (" + response.status + ").", response.status);
    }
    return data;
  }

  window.Session = Session;
  window.api = {
    /** Pings the public health endpoint so a sleeping server starts waking up while the visitor types. */
    warmUp: () => { try { fetch(base + "/health").catch(() => {}); } catch (e) { /* ignore */ } },

    login: (email, password) => request("/auth/login", { method: "POST", body: { email, password } }),
    register: (payload) => request("/auth/register", { method: "POST", body: payload }),
    logout: () => request("/auth/logout", { method: "POST" }),
    me: () => request("/auth/me"),

    incidents: (params) => request("/incidents", { params }),
    incident: (id) => request("/incidents/" + id),
    queue: () => request("/incidents/queue"),
    createIncident: (payload) => request("/incidents", { method: "POST", body: payload }),
    assign: (id, agentId) => request("/incidents/" + id + "/assign", { method: "PUT", body: { agentId } }),
    setStatus: (id, status) => request("/incidents/" + id + "/status", { method: "PUT", body: { status } }),
    resolve: (id, resolutionNotes, rootCause) => request("/incidents/" + id + "/resolve", { method: "POST", body: { resolutionNotes, rootCause } }),
    comment: (id, text) => request("/incidents/" + id + "/comments", { method: "POST", body: { text } }),

    analytics: () => request("/analytics"),
    articles: (q) => request("/kb", { params: { q } }),
    createArticle: (payload) => request("/kb", { method: "POST", body: payload }),

    agents: () => request("/users/agents"),
    users: () => request("/admin/users"),
    setRole: (id, role) => request("/admin/users/" + id + "/role", { method: "PUT", body: { role } }),
  };
})();
