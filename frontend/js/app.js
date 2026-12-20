/* NiyamAtlas UI: plain JavaScript, no framework. */
(function () {
  "use strict";

  // ------------------------------------------------------------ helpers
  const $ = (sel, root = document) => root.querySelector(sel);
  const $$ = (sel, root = document) => Array.from(root.querySelectorAll(sel));
  const esc = (v) => String(v == null ? "" : v).replace(/[&<>"']/g, (c) =>
    ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
  const label = (s) => (!s ? "" : String(s).replace(/_/g, " ").toLowerCase().replace(/^\w/, (c) => c.toUpperCase()));
  const fmtDate = (iso) => (iso ? new Date(iso).toLocaleString(undefined, { dateStyle: "medium", timeStyle: "short" }) : "");

  const state = { user: null, view: null, page: 0, size: 10, agents: [], openIncidentId: null };
  const isStaff = () => !!state.user && (state.user.role === "AGENT" || state.user.role === "ADMIN");
  const isAdmin = () => !!state.user && state.user.role === "ADMIN";

  function toast(message, isError) {
    const el = document.createElement("div");
    el.className = "toast" + (isError ? " error" : "");
    el.textContent = message;
    $("#toasts").appendChild(el);
    setTimeout(() => el.remove(), isError ? 6000 : 3500);
  }
  function showError(el, message) { el.textContent = message; el.hidden = false; }
  function clearError(el) { el.textContent = ""; el.hidden = true; }
  async function withBusy(button, fn) {
    if (button) button.disabled = true;
    try { return await fn(); } finally { if (button) button.disabled = false; }
  }

  function duration(ms) {
    const mins = Math.max(1, Math.round(ms / 60000));
    if (mins < 60) return mins + " min";
    const hours = Math.floor(mins / 60);
    if (hours < 48) return hours + " h " + (mins % 60) + " min";
    return Math.floor(hours / 24) + " days";
  }

  /** How the incident is doing against its resolution deadline. */
  function sla(i) {
    if (i.resolvedAt) {
      const met = new Date(i.resolvedAt) <= new Date(i.resolveDeadline);
      return { text: met ? "Met" : "Missed", cls: met ? "sla-ok" : "sla-bad" };
    }
    const diff = new Date(i.resolveDeadline).getTime() - Date.now();
    if (diff < 0) return { text: "Overdue by " + duration(-diff), cls: "sla-bad" };
    return { text: duration(diff) + " left", cls: diff < 3600000 ? "sla-warn" : "sla-ok" };
  }

  const priorityTag = (p) => `<span class="tag p-${esc(p)}">${esc(label(p))}</span>`;
  const statusTag = (s) => `<span class="tag s-tag">${esc(label(s))}</span>`;

  // ------------------------------------------------------------ sign in / register
  $$("[data-auth-tab]").forEach((btn) => btn.addEventListener("click", () => {
    const tab = btn.dataset.authTab;
    $$("[data-auth-tab]").forEach((b) => {
      const on = b === btn;
      b.classList.toggle("is-active", on);
      b.setAttribute("aria-selected", on ? "true" : "false");
    });
    $("#login-form").hidden = tab !== "login";
    $("#register-form").hidden = tab !== "register";
  }));

  $("#login-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    const form = e.target;
    const err = $("#login-error");
    clearError(err);
    const data = new FormData(form);
    const email = String(data.get("email")).trim();
    const password = String(data.get("password"));
    if (!email || !password) return showError(err, "Enter your email and password.");
    await withBusy($("button[type=submit]", form), async () => {
      try {
        const res = await api.login(email, password);
        Session.save(res.token);
        form.reset();
        enter(res.user);
      } catch (ex) { showError(err, ex.message); }
    });
  });

  $("#register-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    const form = e.target;
    const err = $("#register-error");
    clearError(err);
    const data = new FormData(form);
    const payload = {
      name: String(data.get("name")).trim(),
      email: String(data.get("email")).trim(),
      department: String(data.get("department")).trim(),
      password: String(data.get("password")),
    };
    if (!payload.name) return showError(err, "Enter your name.");
    if (!/^\S+@\S+\.\S+$/.test(payload.email)) return showError(err, "Enter a valid email address.");
    if (payload.password.length < 8) return showError(err, "Use a password with at least 8 characters.");
    await withBusy($("button[type=submit]", form), async () => {
      try {
        const res = await api.register(payload);
        Session.save(res.token);
        form.reset();
        enter(res.user);
        toast("Welcome to NiyamAtlas, " + res.user.name.split(" ")[0] + ".");
      } catch (ex) { showError(err, ex.message); }
    });
  });

  function enter(user) {
    state.user = user;
    $("#auth-view").hidden = true;
    $("#app-view").hidden = false;
    $("#who-name").textContent = user.name;
    $("#who-role").textContent = label(user.role);
    $("#h-incidents").textContent = isStaff() ? "Incidents" : "My incidents";
    $$(".staff-only").forEach((el) => { el.hidden = !isStaff(); });
    buildNav();
    showView(isStaff() ? "dashboard" : "incidents");
  }

  function leave(message) {
    if (window.DemoMode && DemoMode.active) DemoMode.stop();
    $("#demo-banner").hidden = true;
    document.body.classList.remove("has-banner");
    state.user = null;
    state.agents = [];
    state.page = 0;
    state.view = null;
    $$("dialog").forEach((d) => { if (d.open) d.close(); });
    $("#filters").reset();
    $("#app-view").hidden = true;
    $("#auth-view").hidden = false;
    if (message) toast(message);
  }

  $("#logout-btn").addEventListener("click", async () => {
    try { await api.logout(); } catch (e) { /* the token is dropped locally either way */ }
    Session.clear();
    leave("You're signed out.");
  });

  window.addEventListener("niyam:signed-out", () => { if (state.user) leave("Your session ended. Sign in again."); });

  // ------------------------------------------------------------ navigation
  function buildNav() {
    const items = [];
    if (isStaff()) items.push(["dashboard", "Dashboard"]);
    items.push(["incidents", isStaff() ? "Incidents" : "My incidents"]);
    items.push(["kb", "Knowledge base"]);
    if (isAdmin()) items.push(["team", "Team"]);
    $("#nav").innerHTML = items.map(([id, text]) => `<button type="button" data-view="${id}">${esc(text)}</button>`).join("");
  }

  $("#nav").addEventListener("click", (e) => {
    const btn = e.target.closest("[data-view]");
    if (btn) showView(btn.dataset.view);
  });

  const loaders = {
    dashboard: () => loadDashboard(),
    incidents: () => loadIncidents(),
    kb: () => loadKb(),
    team: () => loadTeam(),
  };

  function showView(view) {
    state.view = view;
    $$(".view").forEach((s) => { s.hidden = s.id !== "view-" + view; });
    $$("#nav button").forEach((b) => {
      if (b.dataset.view === view) b.setAttribute("aria-current", "page"); else b.removeAttribute("aria-current");
    });
    loaders[view]();
  }

  const reloadCurrentView = () => { if (state.view && loaders[state.view]) loaders[state.view](); };

  document.addEventListener("click", (e) => {
    const close = e.target.closest("[data-close]");
    if (close) { const dlg = close.closest("dialog"); if (dlg) dlg.close(); return; }
    const open = e.target.closest("[data-open]");
    if (open) { openIncident(Number(open.dataset.open)); return; }
    const refresh = e.target.closest("[data-refresh]");
    if (refresh) reloadCurrentView();
  });

  // ------------------------------------------------------------ dashboard
  async function loadDashboard() {
    const body = $("#dashboard-body");
    body.innerHTML = '<p class="muted">Loading the latest numbers…</p>';
    try {
      const [stats, queue] = await Promise.all([api.analytics(), api.queue()]);
      body.innerHTML = renderDashboard(stats, queue);
    } catch (ex) {
      body.innerHTML = `<p class="form-error">${esc(ex.message)}</p>`;
    }
  }

  function bars(map, prefix) {
    const max = Math.max(1, ...Object.values(map));
    return Object.entries(map).map(([key, value]) =>
      `<div class="bar-row"><span>${esc(label(key))}</span>` +
      `<div class="bar"><span class="${prefix ? prefix + esc(key) : ""}" style="width:${(value / max * 100).toFixed(1)}%"></span></div>` +
      `<span class="count">${Number(value)}</span></div>`).join("");
  }

  function renderDashboard(s, queue) {
    const queueRows = queue.length ? queue.map((i) => {
      const t = sla(i);
      return `<tr><td class="num">#${i.id}</td>` +
        `<td><button type="button" class="link-btn" data-open="${i.id}">${esc(i.title)}</button></td>` +
        `<td>${priorityTag(i.priority)}</td>` +
        `<td>${i.assignee ? esc(i.assignee.name) : '<span class="muted">Unassigned</span>'}</td>` +
        `<td class="num ${t.cls}">${esc(t.text)}</td></tr>`;
    }).join("") : "";
    const queueHtml = queue.length
      ? `<div class="table-wrap"><table><thead><tr><th>ID</th><th>Incident</th><th>Priority</th><th>Assigned to</th><th>Resolve deadline</th></tr></thead><tbody>${queueRows}</tbody></table></div>`
      : '<p class="muted">Nothing is waiting. New incidents will appear here.</p>';

    const maxTrend = Math.max(1, ...s.trend.map((p) => p.count));
    const trendHtml = s.trend.map((p) =>
      `<div class="col"><b>${p.count}</b><i style="height:${(p.count / maxTrend * 100).toFixed(1)}%"></i><span>${esc(p.date.slice(5))}</span></div>`).join("");

    const workloadHtml = s.workload.length
      ? `<table><thead><tr><th>Agent</th><th>Active</th><th>Finished</th></tr></thead><tbody>${s.workload.map((w) =>
          `<tr><td>${esc(w.agent)}</td><td class="num">${w.active}</td><td class="num">${w.done}</td></tr>`).join("")}</tbody></table>`
      : '<p class="muted">No incidents have been assigned yet.</p>';

    return `
      <div class="strip">
        <div><div class="value">${Number(s.total)}</div><div class="label">Total incidents</div></div>
        <div><div class="value">${Number(s.active)}</div><div class="label">Active now</div></div>
        <div><div class="value">${Number(s.breached)}</div><div class="label">Missed their SLA</div></div>
        <div><div class="value">${Number(s.slaCompliancePercent)}%</div><div class="label">Resolved within SLA</div></div>
        <div><div class="value">${Number(s.avgResolutionHours)} h</div><div class="label">Average time to resolve</div></div>
      </div>
      <div class="dash-grid">
        <div>
          <div class="panel"><h3>Work queue</h3><p class="hint" style="margin-bottom:.6rem">The most urgent unresolved incidents, by priority and then deadline.</p>${queueHtml}</div>
          <div class="panel"><h3>Reported in the last 7 days</h3><div class="trend">${trendHtml}</div></div>
        </div>
        <div>
          <div class="panel"><h3>By priority</h3>${bars(s.byPriority, "b-")}</div>
          <div class="panel"><h3>By status</h3>${bars(s.byStatus, "")}</div>
          <div class="panel"><h3>Agent workload</h3>${workloadHtml}</div>
        </div>
      </div>`;
  }

  // ------------------------------------------------------------ incident list
  function currentFilters() {
    const d = new FormData($("#filters"));
    return {
      q: String(d.get("q") || "").trim(),
      status: String(d.get("status") || ""),
      priority: String(d.get("priority") || ""),
      mine: d.get("mine") ? "true" : "",
    };
  }

  async function loadIncidents() {
    const list = $("#incident-list");
    list.innerHTML = '<p class="muted">Loading incidents…</p>';
    try {
      const res = await api.incidents(Object.assign({}, currentFilters(), { page: state.page, size: state.size }));
      renderIncidents(res);
    } catch (ex) {
      list.innerHTML = `<p class="form-error">${esc(ex.message)}</p>`;
      $("#pager").innerHTML = "";
    }
  }

  function renderIncidents(res) {
    const list = $("#incident-list");
    const pager = $("#pager");
    if (!res.items.length) {
      const f = currentFilters();
      const filtered = f.q || f.status || f.priority || f.mine;
      list.innerHTML = `<div class="empty">${filtered
        ? "No incidents match these filters. Clear them to see everything."
        : "No incidents yet. Use “Report an incident” to log the first one."}</div>`;
      pager.innerHTML = "";
      return;
    }
    const rows = res.items.map((i) => {
      const t = sla(i);
      return `<tr>
        <td class="num">#${i.id}</td>
        <td><button type="button" class="link-btn" data-open="${i.id}">${esc(i.title)}</button>${i.duplicateOfId ? ` <span class="muted">(similar to #${i.duplicateOfId})</span>` : ""}</td>
        <td>${priorityTag(i.priority)}</td>
        <td>${statusTag(i.status)}</td>
        <td>${i.assignee ? esc(i.assignee.name) : '<span class="muted">Unassigned</span>'}</td>
        <td class="num ${t.cls}">${esc(t.text)}</td>
        <td class="num muted">${esc(fmtDate(i.createdAt))}</td></tr>`;
    }).join("");
    list.innerHTML = `<div class="table-wrap"><table><thead><tr><th>ID</th><th>Incident</th><th>Priority</th><th>Status</th><th>Assigned to</th><th>Resolve deadline</th><th>Reported</th></tr></thead><tbody>${rows}</tbody></table></div>`;
    const from = res.page * res.size + 1;
    const to = res.page * res.size + res.items.length;
    pager.innerHTML = `<span>Showing ${from} to ${to} of ${res.totalElements}</span>
      <div class="btns">
        <button type="button" class="btn btn-ghost btn-small" data-page="prev" ${res.page === 0 ? "disabled" : ""}>Previous</button>
        <button type="button" class="btn btn-ghost btn-small" data-page="next" ${res.page + 1 >= res.totalPages ? "disabled" : ""}>Next</button>
      </div>`;
  }

  $("#pager").addEventListener("click", (e) => {
    const btn = e.target.closest("[data-page]");
    if (!btn || btn.disabled) return;
    state.page += btn.dataset.page === "next" ? 1 : -1;
    loadIncidents();
  });

  let filterTimer;
  $("#filters").addEventListener("input", () => {
    clearTimeout(filterTimer);
    filterTimer = setTimeout(() => { state.page = 0; loadIncidents(); }, 300);
  });
  $("#filters").addEventListener("submit", (e) => e.preventDefault());

  // ------------------------------------------------------------ incident detail
  async function openIncident(id) {
    state.openIncidentId = id;
    const dlg = $("#incident-dialog");
    const body = $("#incident-dialog-body");
    $("#incident-dialog-title").textContent = "Incident #" + id;
    body.innerHTML = '<p class="muted">Loading…</p>';
    if (!dlg.open) dlg.showModal();
    try {
      if (isStaff() && !state.agents.length) state.agents = await api.agents();
      renderDetail(await api.incident(id));
    } catch (ex) {
      body.innerHTML = `<p class="form-error">${esc(ex.message)}</p>`;
    }
  }

  function renderDetail(d) {
    const i = d.incident;
    const t = sla(i);
    const active = i.status !== "RESOLVED" && i.status !== "CLOSED";
    const assignedToMe = !!i.assignee && i.assignee.id === state.user.id;
    const canWork = isAdmin() || (isStaff() && assignedToMe);
    $("#incident-dialog-title").textContent = "#" + i.id + "  " + i.title;

    let actions = "";
    if (isStaff() && active) {
      if (isAdmin()) {
        const options = state.agents.map((a) =>
          `<option value="${a.id}" ${i.assignee && i.assignee.id === a.id ? "selected" : ""}>${esc(a.name)} (${esc(label(a.role))})</option>`).join("");
        actions += `<form class="inline-form" data-form="assign"><label>Assign to<select name="agentId">${options}</select></label><button type="submit" class="btn btn-primary">${i.assignee ? "Reassign" : "Assign"}</button></form>`;
      } else if (!assignedToMe) {
        actions += `<p><button type="button" class="btn btn-primary" data-action="claim">Assign to me</button></p>`;
      }
    }
    if (canWork && d.allowedStatuses.length) {
      const options = d.allowedStatuses.map((s) => `<option value="${esc(s)}">${esc(label(s))}</option>`).join("");
      actions += `<form class="inline-form" data-form="status" style="margin-top:.9rem"><label>Change status to<select name="status">${options}</select></label><button type="submit" class="btn btn-ghost">Update status</button></form>`;
    }
    if (canWork && active) {
      if (i.assignee) {
        actions += `<form class="stack" data-form="resolve" style="margin-top:1.1rem">
          <label>How was it resolved?<textarea name="resolutionNotes" rows="3" maxlength="2000" required></textarea></label>
          <label>Root cause <span class="optional">(optional)</span><input type="text" name="rootCause" maxlength="1000"></label>
          <div><button type="submit" class="btn btn-primary">Mark as resolved</button></div></form>`;
      } else {
        actions += `<p class="hint" style="margin-top:.9rem">Assign this incident to someone before resolving it.</p>`;
      }
    }

    const comments = d.comments.length
      ? `<ul class="thread">${d.comments.map((c) => `<li><div class="who-line"><strong>${esc(c.author)}</strong> (${esc(label(c.authorRole))}) on ${esc(fmtDate(c.createdAt))}</div><div class="text">${esc(c.text)}</div></li>`).join("")}</ul>`
      : '<p class="muted" style="margin-bottom:.8rem">No comments yet.</p>';

    $("#incident-dialog-body").innerHTML = `
      ${i.duplicateOfId ? `<p class="notice">This looks similar to incident #${i.duplicateOfId}. <button type="button" class="link-btn" data-open="${i.duplicateOfId}">Open #${i.duplicateOfId}</button></p>` : ""}
      <dl class="detail-meta">
        <div><dt>Priority</dt><dd>${priorityTag(i.priority)}</dd></div>
        <div><dt>Status</dt><dd>${statusTag(i.status)}</dd></div>
        <div><dt>Category</dt><dd>${esc(i.category)}</dd></div>
        <div><dt>Impact and urgency</dt><dd>${esc(label(i.impact))} impact, ${esc(label(i.urgency))} urgency</dd></div>
        <div><dt>Reported by</dt><dd>${esc(i.reporter.name)}</dd></div>
        <div><dt>Assigned to</dt><dd>${i.assignee ? esc(i.assignee.name) : '<span class="muted">Unassigned</span>'}</dd></div>
        <div><dt>Reported</dt><dd>${esc(fmtDate(i.createdAt))}</dd></div>
        <div><dt>First response due</dt><dd>${esc(fmtDate(i.responseDeadline))}</dd></div>
        <div><dt>Resolve by</dt><dd>${esc(fmtDate(i.resolveDeadline))}</dd></div>
        <div><dt>SLA</dt><dd class="${t.cls}">${esc(t.text)}</dd></div>
      </dl>
      <div class="detail-desc">${esc(i.description)}</div>
      ${i.resolutionNotes ? `<div class="detail-section"><h4>Resolution</h4><p class="detail-desc">${esc(i.resolutionNotes)}</p>${i.rootCause ? `<p class="muted" style="margin-top:.4rem">Root cause: ${esc(i.rootCause)}</p>` : ""}</div>` : ""}
      ${actions ? `<div class="detail-section"><h4>Actions</h4>${actions}</div>` : ""}
      <div class="detail-section"><h4>Comments</h4>${comments}
        <form class="stack" data-form="comment"><label>Add a comment<textarea name="text" rows="3" maxlength="2000" required></textarea></label><div><button type="submit" class="btn btn-ghost">Post comment</button></div></form>
      </div>
      <div class="detail-section"><h4>History</h4><ul class="history">${d.history.map((h) =>
        `<li><time>${esc(fmtDate(h.createdAt))}</time>${esc(h.actor)}: ${esc(h.action)}</li>`).join("")}</ul></div>`;
  }

  async function refreshAfterChange(id) {
    try { renderDetail(await api.incident(id)); } catch (ex) { toast(ex.message, true); }
    reloadCurrentView();
  }

  $("#incident-dialog").addEventListener("submit", async (e) => {
    e.preventDefault();
    const form = e.target;
    const id = state.openIncidentId;
    const data = new FormData(form);
    try {
      await withBusy($("button[type=submit]", form), async () => {
        switch (form.dataset.form) {
          case "assign": await api.assign(id, Number(data.get("agentId"))); toast("Incident assigned."); break;
          case "status": await api.setStatus(id, String(data.get("status"))); toast("Status updated."); break;
          case "resolve": await api.resolve(id, String(data.get("resolutionNotes")).trim(), String(data.get("rootCause")).trim()); toast("Incident resolved."); break;
          case "comment": await api.comment(id, String(data.get("text")).trim()); toast("Comment posted."); break;
          default: break;
        }
      });
      await refreshAfterChange(id);
    } catch (ex) { toast(ex.message, true); }
  });

  $("#incident-dialog").addEventListener("click", async (e) => {
    const claim = e.target.closest("[data-action='claim']");
    if (!claim) return;
    const id = state.openIncidentId;
    try {
      await withBusy(claim, () => api.assign(id, state.user.id));
      toast("Assigned to you.");
      await refreshAfterChange(id);
    } catch (ex) { toast(ex.message, true); }
  });

  // ------------------------------------------------------------ report an incident
  $("#new-incident-btn").addEventListener("click", () => {
    $("#new-incident-form").reset();
    clearError($("#new-incident-error"));
    $("#new-incident-dialog").showModal();
  });

  $("#new-incident-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    const form = e.target;
    const err = $("#new-incident-error");
    clearError(err);
    const d = new FormData(form);
    const payload = {
      title: String(d.get("title")).trim(),
      category: String(d.get("category")),
      description: String(d.get("description")).trim(),
      impact: String(d.get("impact")),
      urgency: String(d.get("urgency")),
    };
    await withBusy($("button[type=submit]", form), async () => {
      try {
        const created = await api.createIncident(payload);
        $("#new-incident-dialog").close();
        toast(created.duplicateOfId
          ? "Reported as #" + created.id + ". It looks similar to #" + created.duplicateOfId + ", so an agent will check for a duplicate."
          : "Reported as #" + created.id + ". Priority: " + label(created.priority) + ".");
        state.page = 0;
        if (state.view === "incidents") loadIncidents(); else showView("incidents");
      } catch (ex) { showError(err, ex.message); }
    });
  });

  // ------------------------------------------------------------ knowledge base
  async function loadKb() {
    const box = $("#kb-list");
    box.innerHTML = '<p class="muted">Loading articles…</p>';
    try {
      const q = String(new FormData($("#kb-search")).get("q") || "").trim();
      const items = await api.articles(q);
      box.innerHTML = items.length
        ? items.map((a) => `<article class="kb-item"><h3>${esc(a.title)}</h3>
            <p class="meta"><span class="tag s-tag">${esc(a.category)}</span>${a.tags ? " Tags: " + esc(a.tags) : ""}</p>
            <p class="body">${esc(a.content)}</p></article>`).join("")
        : `<div class="empty">${q ? "No articles match your search." : "No articles yet."}</div>`;
    } catch (ex) {
      box.innerHTML = `<p class="form-error">${esc(ex.message)}</p>`;
    }
  }

  let kbTimer;
  $("#kb-search").addEventListener("input", () => { clearTimeout(kbTimer); kbTimer = setTimeout(loadKb, 300); });
  $("#kb-search").addEventListener("submit", (e) => e.preventDefault());

  $("#new-article-btn").addEventListener("click", () => {
    $("#article-form").reset();
    clearError($("#article-error"));
    $("#article-dialog").showModal();
  });

  $("#article-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    const form = e.target;
    const err = $("#article-error");
    clearError(err);
    const d = new FormData(form);
    const payload = {
      title: String(d.get("title")).trim(),
      category: String(d.get("category")).trim(),
      content: String(d.get("content")).trim(),
      tags: String(d.get("tags")).trim(),
    };
    await withBusy($("button[type=submit]", form), async () => {
      try {
        await api.createArticle(payload);
        $("#article-dialog").close();
        toast("Article published.");
        loadKb();
      } catch (ex) { showError(err, ex.message); }
    });
  });

  // ------------------------------------------------------------ team (admin)
  async function loadTeam() {
    const box = $("#team-list");
    box.innerHTML = '<p class="muted">Loading people…</p>';
    try {
      const users = await api.users();
      const rows = users.map((u) => {
        const self = u.id === state.user.id;
        const options = ["EMPLOYEE", "AGENT", "ADMIN"].map((r) =>
          `<option value="${r}" ${u.role === r ? "selected" : ""}>${esc(label(r))}</option>`).join("");
        return `<tr data-user="${u.id}"><td>${esc(u.name)}${self ? ' <span class="muted">(you)</span>' : ""}</td><td>${esc(u.email)}</td>
          <td>${esc(u.department || "")}</td>
          <td><select aria-label="Role for ${esc(u.name)}" ${self ? "disabled" : ""}>${options}</select></td>
          <td>${self ? "" : '<button type="button" class="btn btn-ghost btn-small" data-save-role>Save</button>'}</td></tr>`;
      }).join("");
      box.innerHTML = `<div class="table-wrap"><table><thead><tr><th>Name</th><th>Email</th><th>Department</th><th>Role</th><th></th></tr></thead><tbody>${rows}</tbody></table></div>`;
    } catch (ex) {
      box.innerHTML = `<p class="form-error">${esc(ex.message)}</p>`;
    }
  }

  $("#team-list").addEventListener("click", async (e) => {
    const btn = e.target.closest("[data-save-role]");
    if (!btn) return;
    const row = btn.closest("tr");
    try {
      await withBusy(btn, () => api.setRole(Number(row.dataset.user), $("select", row).value));
      state.agents = [];
      toast("Role updated.");
      loadTeam();
    } catch (ex) { toast(ex.message, true); }
  });

  // ------------------------------------------------------------ demo mode
  function showDemoRole(role) {
    $$("[data-demo-role]").forEach((b) => b.setAttribute("aria-pressed", b.dataset.demoRole === role ? "true" : "false"));
  }

  $("#demo-btn").addEventListener("click", () => {
    const user = DemoMode.start("ADMIN");
    $("#demo-banner").hidden = false;
    document.body.classList.add("has-banner");
    document.documentElement.style.setProperty("--banner-h", $("#demo-banner").offsetHeight + "px");
    showDemoRole("ADMIN");
    enter(user);
  });

  $$("[data-demo-role]").forEach((btn) => btn.addEventListener("click", () => {
    showDemoRole(btn.dataset.demoRole);
    enter(DemoMode.switchRole(btn.dataset.demoRole));
  }));

  $("#demo-exit").addEventListener("click", () => { Session.clear(); leave(); });

  // ------------------------------------------------------------ slow-start (sleeping server) notice
  window.addEventListener("niyam:waking", () => { $("#wake-banner").hidden = false; });
  window.addEventListener("niyam:awake", () => { $("#wake-banner").hidden = true; });

  // ------------------------------------------------------------ start
  (async function init() {
    if (api.warmUp) api.warmUp();
    if (!Session.token) return;
    try { enter(await api.me()); } catch (ex) { Session.clear(); }
  })();
})();
