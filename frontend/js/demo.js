/*
 * Demo mode: the whole app runs in the browser with sample data and no server.
 * It swaps window.api for an in-memory version that follows the same rules as the real backend
 * (priority formula, SLA windows, duplicate detection, role permissions). Nothing is saved; a reload resets it.
 */
(function () {
  "use strict";

  const HOUR = 3600e3;
  const MIN = 60e3;
  const iso = (ms) => new Date(ms).toISOString();
  const clone = (v) => JSON.parse(JSON.stringify(v));
  const round1 = (n) => Math.round(n * 10) / 10;

  // ---- the same rules the backend uses ----
  const LEVEL = { LOW: 1, MEDIUM: 2, HIGH: 3 };
  const RANK = { LOW: 0, MEDIUM: 1, HIGH: 2, CRITICAL: 3 };
  const SLA_HOURS = { CRITICAL: [1, 4], HIGH: [2, 8], MEDIUM: [4, 24], LOW: [8, 48] };
  const RISK_WORDS = /\b(outage|down|breach|data loss|security|production|payment|ransomware)\b/i;
  const NEXT = { OPEN: [], ASSIGNED: ["IN_PROGRESS"], IN_PROGRESS: ["ASSIGNED"], RESOLVED: ["CLOSED", "IN_PROGRESS"], CLOSED: [] };
  const STATUSES = ["OPEN", "ASSIGNED", "IN_PROGRESS", "RESOLVED", "CLOSED"];
  const PRIORITIES = ["LOW", "MEDIUM", "HIGH", "CRITICAL"];
  const STOP_WORDS = new Set(("the and for with that this from have has had are was were not but you your our can cannot when while " +
    "after before into its they them there been being get gets getting since please issue problem again still also any all").split(" "));
  const DUPLICATE_THRESHOLD = 0.4;

  const isActive = (s) => s === "OPEN" || s === "ASSIGNED" || s === "IN_PROGRESS";

  function priorityOf(impact, urgency, text) {
    let score = LEVEL[impact] * LEVEL[urgency];
    if (RISK_WORDS.test(text || "")) score += 2;
    return score >= 9 ? "CRITICAL" : score >= 6 ? "HIGH" : score >= 3 ? "MEDIUM" : "LOW";
  }
  function tokens(text) {
    return new Set(String(text || "").toLowerCase().split(/[^a-z0-9]+/).filter((w) => w.length >= 3 && !STOP_WORDS.has(w)));
  }
  function jaccard(a, b) {
    if (!a.size || !b.size) return 0;
    let shared = 0;
    a.forEach((w) => { if (b.has(w)) shared++; });
    return shared / (a.size + b.size - shared);
  }

  /** Best match among open incidents: the higher of the title-only and title+description scores. */
  function detectDuplicate(title, description) {
    const newTitle = tokens(title);
    const newAll = tokens(title + " " + description);
    let best = null;
    db.incidents.filter((i) => isActive(i.status)).forEach((i) => {
      const score = Math.max(jaccard(newTitle, tokens(i.title)), jaccard(newAll, tokens(i.title + " " + i.description)));
      if (score >= DUPLICATE_THRESHOLD && (!best || score > best.score)) best = { id: i.id, score };
    });
    return best;
  }
  const matchNote = (m) => (m ? " (looks similar to #" + m.id + ", " + Math.round(m.score * 100) + "% match)" : "");

  // ---- state ----
  let db = null;
  let current = null;
  let realApi = null;
  const DEFAULT_PERSON = { ADMIN: 1, AGENT: 2, EMPLOYEE: 3 };

  const fail = (message, status) => { const e = new Error(message); e.status = status; return e; };
  const person = (id) => db.people.find((p) => p.id === id) || null;
  const isStaff = () => current.role === "AGENT" || current.role === "ADMIN";
  const requireStaff = () => { if (!isStaff()) throw fail("You don't have permission to do that.", 403); };
  const requireAdmin = () => { if (current.role !== "ADMIN") throw fail("You don't have permission to do that.", 403); };

  function addIncident(o) {
    const created = Date.now() - o.hoursAgo * HOUR;
    const priority = priorityOf(o.impact, o.urgency, o.title + " " + o.description);
    const [respH, resH] = SLA_HOURS[priority];
    const rec = {
      id: db.nextId++, title: o.title, description: o.description, category: o.category,
      impact: o.impact, urgency: o.urgency, priority, status: o.status,
      reporterId: o.reporterId, assigneeId: o.assigneeId || null,
      createdAt: iso(created), updatedAt: iso(created),
      responseDeadline: iso(created + respH * HOUR), resolveDeadline: iso(created + resH * HOUR),
      firstResponseAt: o.assigneeId ? iso(created + 10 * MIN) : null,
      resolvedAt: null, rootCause: o.rootCause || null, resolutionNotes: o.notes || null,
      duplicateOfId: o.duplicateOfId || null, slaBreached: false,
      comments: [],
      history: [{ actor: person(o.reporterId).name, action: "Reported the incident with " + priority + " priority" + (o.note || ""), createdAt: iso(created) }],
    };
    if (o.assigneeId) {
      rec.history.push({ actor: person(o.assigneeId).name, action: "Assigned the incident to " + person(o.assigneeId).name, createdAt: iso(created + 10 * MIN) });
    }
    if (o.resolvedAfterH != null) {
      const resolved = created + o.resolvedAfterH * HOUR;
      rec.resolvedAt = iso(resolved);
      rec.updatedAt = iso(resolved);
      rec.slaBreached = resolved > Date.parse(rec.resolveDeadline);
      rec.history.push({ actor: person(o.assigneeId).name, action: "Resolved the incident", createdAt: iso(resolved) });
    }
    (o.comments || []).forEach(([authorId, text, minutesAfter]) => {
      rec.comments.push({ id: db.nextCommentId++, authorId, text, createdAt: iso(created + minutesAfter * MIN) });
    });
    db.incidents.push(rec);
    return rec;
  }

  function seed() {
    db = { nextId: 1, nextCommentId: 1, nextArticleId: 1, incidents: [], articles: [], people: [
      { id: 1, name: "Alex Morgan", email: "alex.morgan@example.com", role: "ADMIN", department: "IT" },
      { id: 2, name: "David Chen", email: "david.chen@example.com", role: "AGENT", department: "IT Support" },
      { id: 3, name: "Sarah Johnson", email: "sarah.johnson@example.com", role: "EMPLOYEE", department: "Finance" },
      { id: 4, name: "Priya Nair", email: "priya.nair@example.com", role: "AGENT", department: "IT Support" },
      { id: 5, name: "Rahul Verma", email: "rahul.verma@example.com", role: "EMPLOYEE", department: "Sales" },
    ] };
    addIncident({ title: "Payment gateway returns 500 error at checkout", description: "Customers see a 500 error when paying by card. Started about two hours ago.",
      category: "Software", impact: "HIGH", urgency: "HIGH", status: "IN_PROGRESS", reporterId: 3, assigneeId: 2, hoursAgo: 2.5,
      comments: [[2, "Checked the logs: the payment provider is timing out. Contacting them now.", 30], [3, "Thanks. Several customers are asking about it.", 45]] });
    const dupTitle = "Payment gateway 500 error at checkout page";
    const dupText = "Card payments fail with a 500 error on the checkout page.";
    const dup = detectDuplicate(dupTitle, dupText);
    addIncident({ title: dupTitle, description: dupText, category: "Software", impact: "MEDIUM", urgency: "HIGH", status: "OPEN",
      reporterId: 5, hoursAgo: 1.5, duplicateOfId: dup ? dup.id : null, note: matchNote(dup) });
    addIncident({ title: "VPN disconnects every few minutes", description: "The VPN drops and reconnects every 5 minutes while working from home.",
      category: "Network", impact: "MEDIUM", urgency: "MEDIUM", status: "OPEN", reporterId: 5, hoursAgo: 5 });
    addIncident({ title: "Cannot log in to the HR portal after password reset", description: "The new password is rejected on the HR portal but works on email.",
      category: "Access & accounts", impact: "MEDIUM", urgency: "HIGH", status: "ASSIGNED", reporterId: 3, assigneeId: 4, hoursAgo: 3,
      comments: [[4, "Looking into the account sync. Can you confirm which browser you use?", 20]] });
    addIncident({ title: "Office printer on floor 2 shows a paper jam", description: "The printer reports a paper jam but nothing is stuck.",
      category: "Hardware", impact: "LOW", urgency: "LOW", status: "OPEN", reporterId: 5, hoursAgo: 20 });
    addIncident({ title: "Production database slow during month-end reports", description: "Reports that normally take seconds now take several minutes.",
      category: "Database", impact: "HIGH", urgency: "MEDIUM", status: "IN_PROGRESS", reporterId: 3, assigneeId: 4, hoursAgo: 9,
      comments: [[4, "Found a missing index on the reporting table. Testing the fix.", 90]] });
    addIncident({ title: "Email not syncing on mobile", description: "New emails do not appear on the phone until the app is reopened.",
      category: "Software", impact: "LOW", urgency: "MEDIUM", status: "RESOLVED", reporterId: 5, assigneeId: 2, hoursAgo: 30, resolvedAfterH: 6,
      notes: "Re-added the account and enabled push sync.", rootCause: "Stale sync token on the device." });
    addIncident({ title: "Wi-Fi drops in meeting room B", description: "The connection drops several times during video calls in meeting room B.",
      category: "Network", impact: "MEDIUM", urgency: "MEDIUM", status: "RESOLVED", reporterId: 3, assigneeId: 4, hoursAgo: 52, resolvedAfterH: 20,
      notes: "Updated the access point firmware.", rootCause: "Firmware bug in the access point." });
    addIncident({ title: "Suspected phishing email reported by Finance", description: "Several staff received an email asking them to confirm bank details.",
      category: "Security", impact: "HIGH", urgency: "HIGH", status: "RESOLVED", reporterId: 3, assigneeId: 2, hoursAgo: 70, resolvedAfterH: 6,
      notes: "Blocked the sender, removed the email from all inboxes and warned staff.", rootCause: "Spoofed sender domain." });
    addIncident({ title: "Laptop battery drains quickly", description: "The battery lasts about one hour after a full charge.",
      category: "Hardware", impact: "LOW", urgency: "LOW", status: "CLOSED", reporterId: 5, assigneeId: 2, hoursAgo: 120, resolvedAfterH: 30,
      notes: "Replaced the battery.", rootCause: "Worn-out battery." });

    const article = (title, category, content, tags) => db.articles.push({ id: db.nextArticleId++, title, category, content, tags, createdAt: iso(Date.now() - db.nextArticleId * 5 * HOUR) });
    article("Reset a forgotten password", "Access & accounts", "1. Open the sign-in page and choose 'Forgot password'.\n2. Enter your work email and follow the link.\n3. Choose a password of at least 12 characters.\nIf the email never arrives, check spam, then report an incident.", "password, login, account");
    article("VPN keeps disconnecting", "Network", "1. Switch from Wi-Fi to a wired connection if possible.\n2. Restart the VPN client and try a different gateway.\n3. Update the client to the latest version.\nIf drops continue, report an incident with the time of each drop.", "vpn, network, remote");
    article("Printer shows a paper jam but nothing is stuck", "Hardware", "1. Turn the printer off and wait 30 seconds.\n2. Open every tray and door and check for torn scraps.\n3. Clean the paper sensor with a dry cloth.\nIf the message stays, report an incident with the printer's location.", "printer, hardware");
    article("Email not syncing on your phone", "Software", "1. Check that background data is allowed for the mail app.\n2. Remove the account and add it again.\n3. Make sure push or automatic sync is switched on.", "email, mobile, sync");
  }

  // ---- DTO helpers (same shapes the real API returns) ----
  function dto(rec) {
    const late = isActive(rec.status) && Date.parse(rec.resolveDeadline) < Date.now();
    const out = {};
    ["id", "title", "description", "category", "impact", "urgency", "priority", "status", "createdAt", "updatedAt",
      "responseDeadline", "resolveDeadline", "firstResponseAt", "resolvedAt", "rootCause", "resolutionNotes", "duplicateOfId"]
      .forEach((k) => { out[k] = rec[k]; });
    out.reporter = clone(person(rec.reporterId));
    out.assignee = rec.assigneeId ? clone(person(rec.assigneeId)) : null;
    out.slaBreached = rec.slaBreached || late;
    return out;
  }
  const visible = (rec) => current.role !== "EMPLOYEE" || rec.reporterId === current.id;
  function find(id) {
    const rec = db.incidents.find((i) => i.id === Number(id));
    if (!rec || !visible(rec)) throw fail("Incident not found.", 404);
    return rec;
  }
  function log(rec, action) {
    const now = iso(Date.now());
    rec.history.push({ actor: current.name, action, createdAt: now });
    rec.updatedAt = now;
  }
  function requireWorker(rec) {
    if (current.role === "ADMIN") return;
    if (current.role === "AGENT" && rec.assigneeId === current.id) return;
    throw fail("Only the assigned agent or an admin can do that.", 403);
  }

  // ---- the fake API ----
  const demoApi = {
    warmUp: () => {},
    login: async () => { throw fail("Sign-in is disabled in demo mode.", 400); },
    register: async () => { throw fail("Account creation is disabled in demo mode.", 400); },
    logout: async () => null,
    me: async () => clone(current),

    incidents: async (p = {}) => {
      let items = db.incidents.filter(visible);
      if (p.status) items = items.filter((i) => i.status === p.status);
      if (p.priority) items = items.filter((i) => i.priority === p.priority);
      if ((p.mine === "true" || p.mine === true) && current.role !== "EMPLOYEE") items = items.filter((i) => i.assigneeId === current.id);
      if (p.q) { const q = String(p.q).toLowerCase(); items = items.filter((i) => (i.title + " " + i.description).toLowerCase().includes(q)); }
      items.sort((a, b) => Date.parse(b.createdAt) - Date.parse(a.createdAt));
      const size = Math.min(Math.max(Number(p.size) || 10, 1), 50);
      const page = Math.max(Number(p.page) || 0, 0);
      return { items: items.slice(page * size, page * size + size).map(dto), page, size, totalElements: items.length, totalPages: Math.ceil(items.length / size) };
    },

    incident: async (id) => {
      const rec = find(id);
      return {
        incident: dto(rec),
        comments: rec.comments.map((c) => ({ id: c.id, author: person(c.authorId).name, authorRole: person(c.authorId).role, text: c.text, createdAt: c.createdAt })),
        history: clone(rec.history),
        allowedStatuses: clone(NEXT[rec.status]),
      };
    },

    queue: async () => {
      requireStaff();
      return db.incidents.filter((i) => isActive(i.status))
        .sort((a, b) => RANK[b.priority] - RANK[a.priority] || Date.parse(a.resolveDeadline) - Date.parse(b.resolveDeadline))
        .slice(0, 8).map(dto);
    },

    createIncident: async (p) => {
      const title = String(p.title || "").trim();
      const description = String(p.description || "").trim();
      if (!title || !description) throw fail("title and description are required.", 400);
      const best = detectDuplicate(title, description);
      const rec = addIncident({ title, description, category: p.category, impact: p.impact, urgency: p.urgency, status: "OPEN",
        reporterId: current.id, hoursAgo: 0, duplicateOfId: best ? best.id : null, note: matchNote(best) });
      return dto(rec);
    },

    assign: async (id, agentId) => {
      requireStaff();
      const rec = find(id);
      if (!isActive(rec.status)) throw fail("Resolved or closed incidents can't be reassigned.", 400);
      if (current.role === "AGENT" && agentId !== current.id) throw fail("You don't have permission to do that.", 403);
      const agent = person(Number(agentId));
      if (!agent) throw fail("That agent does not exist.", 404);
      if (agent.role === "EMPLOYEE") throw fail("Incidents can only be assigned to agents or admins.", 400);
      rec.assigneeId = agent.id;
      if (rec.status === "OPEN") rec.status = "ASSIGNED";
      if (!rec.firstResponseAt) rec.firstResponseAt = iso(Date.now());
      log(rec, "Assigned the incident to " + agent.name);
      return dto(rec);
    },

    setStatus: async (id, status) => {
      requireStaff();
      const rec = find(id);
      requireWorker(rec);
      if (status === "RESOLVED") throw fail("Use the resolve form to mark an incident as resolved.", 400);
      if (!NEXT[rec.status].includes(status)) throw fail("An incident can't move from " + rec.status + " to " + status + ".", 400);
      if (rec.status === "RESOLVED") rec.resolvedAt = null;
      log(rec, "Changed status from " + rec.status + " to " + status);
      rec.status = status;
      if (status === "IN_PROGRESS" && !rec.firstResponseAt) rec.firstResponseAt = iso(Date.now());
      return dto(rec);
    },

    resolve: async (id, notes, rootCause) => {
      requireStaff();
      const rec = find(id);
      requireWorker(rec);
      if (!isActive(rec.status)) throw fail("This incident is already resolved or closed.", 400);
      if (!rec.assigneeId) throw fail("Assign the incident to someone before resolving it.", 400);
      if (!String(notes || "").trim()) throw fail("resolutionNotes: must not be blank", 400);
      const now = Date.now();
      rec.status = "RESOLVED";
      rec.resolvedAt = iso(now);
      rec.resolutionNotes = String(notes).trim();
      rec.rootCause = String(rootCause || "").trim() || null;
      if (now > Date.parse(rec.resolveDeadline)) rec.slaBreached = true;
      log(rec, "Resolved the incident");
      return dto(rec);
    },

    comment: async (id, text) => {
      const rec = find(id);
      const body = String(text || "").trim();
      if (!body) throw fail("text: must not be blank", 400);
      const c = { id: db.nextCommentId++, authorId: current.id, text: body, createdAt: iso(Date.now()) };
      rec.comments.push(c);
      return { id: c.id, author: current.name, authorRole: current.role, text: body, createdAt: c.createdAt };
    },

    analytics: async () => {
      requireStaff();
      const all = db.incidents.map(dto);
      const byStatus = {}; STATUSES.forEach((s) => { byStatus[s] = 0; });
      const byPriority = {}; PRIORITIES.forEach((p) => { byPriority[p] = 0; });
      all.forEach((i) => { byStatus[i.status]++; byPriority[i.priority]++; });
      const resolved = all.filter((i) => i.resolvedAt);
      const onTime = resolved.filter((i) => Date.parse(i.resolvedAt) <= Date.parse(i.resolveDeadline)).length;
      const hours = resolved.reduce((sum, i) => sum + (Date.parse(i.resolvedAt) - Date.parse(i.createdAt)) / HOUR, 0);
      const perAgent = {};
      all.filter((i) => i.assignee).forEach((i) => {
        const row = perAgent[i.assignee.name] || (perAgent[i.assignee.name] = { agent: i.assignee.name, active: 0, done: 0 });
        if (isActive(i.status)) row.active++; else row.done++;
      });
      const trend = [];
      for (let d = 6; d >= 0; d--) {
        const day = new Date(Date.now() - d * 24 * HOUR).toISOString().slice(0, 10);
        trend.push({ date: day, count: all.filter((i) => i.createdAt.slice(0, 10) === day).length });
      }
      return {
        total: all.length, active: all.filter((i) => isActive(i.status)).length, breached: all.filter((i) => i.slaBreached).length,
        slaCompliancePercent: resolved.length ? round1(onTime * 100 / resolved.length) : 100,
        avgResolutionHours: resolved.length ? round1(hours / resolved.length) : 0,
        byStatus, byPriority,
        workload: Object.values(perAgent).sort((a, b) => b.active - a.active || a.agent.localeCompare(b.agent)),
        trend,
      };
    },

    articles: async (q) => {
      let items = db.articles.slice();
      if (q) { const needle = String(q).toLowerCase(); items = items.filter((a) => (a.title + " " + a.content + " " + (a.tags || "")).toLowerCase().includes(needle)); }
      return clone(items.sort((a, b) => Date.parse(b.createdAt) - Date.parse(a.createdAt)));
    },

    createArticle: async (p) => {
      requireStaff();
      const rec = { id: db.nextArticleId++, title: String(p.title).trim(), category: String(p.category).trim(), content: String(p.content).trim(), tags: String(p.tags || "").trim() || null, createdAt: iso(Date.now()) };
      db.articles.push(rec);
      return clone(rec);
    },

    agents: async () => { requireStaff(); return clone(db.people.filter((p) => p.role !== "EMPLOYEE")); },
    users: async () => { requireAdmin(); return clone(db.people); },
    setRole: async (id, role) => {
      requireAdmin();
      if (Number(id) === current.id) throw fail("You can't change your own role. Ask another admin.", 400);
      const target = person(Number(id));
      if (!target) throw fail("User not found.", 404);
      target.role = role;
      return clone(target);
    },
  };

  function useRole(role) {
    const who = person(DEFAULT_PERSON[role]);
    who.role = role; // keep the three demo personas matching their buttons
    current = who;
    return clone(who);
  }

  window.DemoMode = {
    active: false,
    start(role) {
      if (!db) seed();
      if (!realApi) realApi = window.api;
      window.api = demoApi;
      this.active = true;
      return useRole(role);
    },
    switchRole(role) { return useRole(role); },
    stop() {
      if (realApi) window.api = realApi;
      this.active = false;
      db = null;
      current = null;
    },
  };
})();
