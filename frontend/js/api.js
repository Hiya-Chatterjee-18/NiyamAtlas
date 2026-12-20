/* Thin wrapper around fetch for the NiyamAtlas API. */
(function () {
  const base = ((window.NIYAM_CONFIG && window.NIYAM_CONFIG.API_BASE_URL) || "http://localhost:8080/api").replace(/\/+$/, "");
  const TOKEN_KEY = "niyamatlas.token";

  const Session = {
    get token() { return sessionStorage.getItem(TOKEN_KEY); },
    save(token) { sessionStorage.setItem(TOKEN_KEY, token); },
    clear() { sessionStorage.removeItem(TOKEN_KEY); },
  };

  class ApiError extends Error {
    constructor(message, status) { super(message); this.status = status; }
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

    let response;
    try {
      response = await fetch(url, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
    } catch (e) {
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
