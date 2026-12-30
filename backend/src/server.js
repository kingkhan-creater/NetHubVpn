"use strict";

const http = require("http");
const crypto = require("crypto");
const { evaluateJobRequest } = require("./modules/policy/policy-engine");
const { selectEligibleNode } = require("./modules/scheduler/node-scheduler");
const { MeteringLedgerService } = require("./modules/metering/metering-ledger.service");
const { AuditLogger, hashApiKey, hasPermission } = require("./modules/auth/rbac");
const { RelayHub, DEFAULT_ALLOWLIST } = require("./modules/relay/ws-relay");

const PUBLIC_STATUS_HTML = `<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width,initial-scale=1" />
  <title>BandwidthHub Relay Status</title>
  <style>
    body { font-family: system-ui, sans-serif; background: #0a192f; color: #e6f1ff; margin: 0; padding: 24px; }
    .card { max-width: 560px; margin: 36px auto; background: #112240; border: 1px solid #233554; border-radius: 16px; padding: 24px; text-align: center; }
    .badge { display: inline-block; padding: 4px 12px; border-radius: 999px; background: rgba(0,212,170,0.18); color: #00d4aa; font-size: 12px; font-weight: 700; }
    .grid { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; margin: 20px 0; }
    .stat { background: #0a192f; border: 1px solid #233554; border-radius: 12px; padding: 14px; }
    .num { font-size: 26px; font-weight: 700; color: #00d4aa; }
    .lbl { font-size: 12px; color: #8892b0; margin-top: 4px; }
    a.btn { display: inline-block; margin-top: 10px; background: #00d4aa; color: #0a192f; text-decoration: none; font-weight: 700; padding: 12px 22px; border-radius: 10px; }
    .muted { color: #8892b0; font-size: 13px; line-height: 1.5; }
  </style>
</head>
<body>
  <div class="card">
    <span class="badge">LIVE • ALLOWLIST-ONLY • NOT A VPN</span>
    <h1>BandwidthHub Relay</h1>
    <p class="muted">Provider phones connect automatically over encrypted WebSocket (<code>/ws/node</code>). Node details, activity logs, and forwarding controls are protected in the Admin Panel.</p>
    <div class="grid">
      <div class="stat"><div id="connected" class="num">-</div><div class="lbl">Connected Nodes</div></div>
      <div class="stat"><div id="eligible" class="num">-</div><div class="lbl">Active (Consent + ON)</div></div>
      <div class="stat"><div id="reqs" class="num">-</div><div class="lbl">Requests Served</div></div>
      <div class="stat"><div id="bytes" class="num">-</div><div class="lbl">Bytes Transferred</div></div>
    </div>
    <a class="btn" href="/admin">Open Protected Admin Panel</a>
  </div>
  <script>
    async function load() {
      try {
        const s = await (await fetch('/api/v1/relay/stats')).json();
        document.getElementById('connected').textContent = String(s.connectedNodes ?? 0);
        document.getElementById('eligible').textContent = String(s.eligibleNodes ?? 0);
        document.getElementById('reqs').textContent = String(s.totalForwardedRequests ?? 0);
        document.getElementById('bytes').textContent = String(s.totalForwardedBytes ?? 0);
      } catch {}
    }
    load();
    setInterval(load, 5000);
  </script>
</body>
</html>`;

const ADMIN_CONSOLE_HTML = `<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width,initial-scale=1" />
  <title>BandwidthHub Admin Live Monitor</title>
  <style>
    * { box-sizing: border-box; }
    body { font-family: system-ui, sans-serif; background: #0a192f; color: #e6f1ff; margin: 0; padding: 16px; }
    .wrap { max-width: 960px; margin: 0 auto; }
    .card { background: #112240; border: 1px solid #233554; border-radius: 14px; padding: 18px; margin-bottom: 16px; }
    .row { display: flex; flex-wrap: wrap; gap: 10px; align-items: center; justify-content: space-between; }
    .grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(140px, 1fr)); gap: 10px; margin-top: 12px; }
    .stat { background: #0a192f; border: 1px solid #233554; border-radius: 10px; padding: 12px; }
    .num { font-size: 22px; font-weight: 700; color: #00d4aa; }
    .lbl { font-size: 12px; color: #8892b0; margin-top: 2px; }
    input, button { font-size: 14px; padding: 10px 12px; border-radius: 8px; border: 1px solid #233554; }
    input { width: 100%; background: #0a192f; color: #fff; margin: 6px 0 10px; }
    button { background: #00d4aa; color: #0a192f; font-weight: 700; cursor: pointer; border: none; }
    button.secondary { background: #1d3557; color: #e6f1ff; border: 1px solid #355070; }
    .table-wrap { overflow-x: auto; }
    table { width: 100%; border-collapse: collapse; font-size: 13px; margin-top: 8px; }
    th, td { text-align: left; padding: 8px 10px; border-bottom: 1px solid #233554; white-space: nowrap; }
    th { color: #8892b0; font-weight: 600; }
    .badge { display: inline-block; padding: 2px 8px; border-radius: 999px; font-size: 11px; font-weight: 700; }
    .ok { background: rgba(0,212,170,0.2); color: #00d4aa; }
    .warn { background: rgba(255,193,7,0.2); color: #ffd166; }
    .err { background: rgba(239,71,111,0.2); color: #ff6b8b; }
    .muted { color: #8892b0; font-size: 13px; }
    pre { background: #0a192f; padding: 12px; border-radius: 8px; overflow-x: auto; font-size: 12px; border: 1px solid #233554; }
    .hidden { display: none; }
  </style>
</head>
<body>
  <div class="wrap">
    <div id="loginCard" class="card" style="max-width:460px;margin:40px auto;">
      <span class="badge warn">ADMIN ONLY • PROTECTED</span>
      <h2 style="margin:10px 0 6px;">BandwidthHub Admin Login</h2>
      <p class="muted">Enter the <code>ADMIN_TOKEN</code> configured in your Render Environment Variables. Nobody else can access provider nodes, buyer activity, or forwarding controls.</p>
      <label for="tokenInput" class="muted">Admin Secret Token</label>
      <input id="tokenInput" type="password" placeholder="Paste ADMIN_TOKEN here" autocomplete="off" />
      <button type="button" id="loginBtn" style="width:100%;">Unlock Admin Monitor</button>
      <p id="loginErr" class="muted" style="color:#ff6b8b;margin-top:10px;"></p>
    </div>

    <div id="dashboard" class="hidden">
      <div class="card">
        <div class="row">
          <div>
            <span class="badge ok">AUTHENTICATED ADMIN</span>
            <h1 style="margin:6px 0 2px;font-size:22px;">Live Bandwidth Monitor</h1>
            <div class="muted">Dekhein kaun sa phone net de raha hai (Providers) aur kaun sa buyer le raha hai (Activity).</div>
          </div>
          <div style="display:flex;gap:8px;">
            <button type="button" class="secondary" id="refreshBtn">Refresh</button>
            <button type="button" class="secondary" id="logoutBtn">Lock</button>
          </div>
        </div>
        <div class="grid">
          <div class="stat"><div id="kConnected" class="num">0</div><div class="lbl">Connected Phones</div></div>
          <div class="stat"><div id="kEligible" class="num">0</div><div class="lbl">Eligible (ON+Consent)</div></div>
          <div class="stat"><div id="kBuyers" class="num">0</div><div class="lbl">Buyers Seen</div></div>
          <div class="stat"><div id="kReqs" class="num">0</div><div class="lbl">Requests Served</div></div>
          <div class="stat"><div id="kBytes" class="num">0 B</div><div class="lbl">Total Bytes</div></div>
        </div>
      </div>

      <div class="card">
        <h3 style="margin:0 0 6px;">1) Kaun Net De Raha Hai (Live Connected Providers)</h3>
        <div class="table-wrap">
          <table>
            <thead><tr><th>Node ID</th><th>User Hash</th><th>Status</th><th>Region / Net</th><th>Today Bytes</th><th>Requests</th><th>Last Heartbeat</th></tr></thead>
            <tbody id="nodesBody"><tr><td colspan="7" class="muted">Loading...</td></tr></tbody>
          </table>
        </div>
      </div>

      <div class="card">
        <h3 style="margin:0 0 6px;">2) Kaun Le Raha Hai (Live Buyer → Provider Activity)</h3>
        <div class="table-wrap">
          <table>
            <thead><tr><th>Time</th><th>Buyer (Org ID)</th><th>Provider Node</th><th>Target Host</th><th>Status</th><th>Bytes</th><th>Latency</th></tr></thead>
            <tbody id="activityBody"><tr><td colspan="7" class="muted">No requests yet.</td></tr></tbody>
          </table>
        </div>
      </div>

      <div class="card">
        <h3 style="margin:0 0 6px;">3) Send Protected Allowlisted Test Request</h3>
        <label for="buyerOrg" class="muted">Buyer / Customer Org ID</label>
        <input id="buyerOrg" value="sandbox_org" />
        <label for="targetUrl" class="muted">HTTPS URL (Allowed: example.com, httpbin.org, jsonplaceholder.typicode.com)</label>
        <input id="targetUrl" value="https://httpbin.org/ip" />
        <button type="button" id="fetchBtn">Fetch Via Connected Android Phone</button>
        <pre id="fetchResult">Ready.</pre>
      </div>
    </div>
  </div>
  <script>
    const TOKEN_KEY = 'bh_admin_token';
    let pollTimer = null;

    function fmtBytes(b) {
      const n = Number(b || 0);
      if (n < 1024) return n + ' B';
      if (n < 1048576) return (n / 1024).toFixed(1) + ' KB';
      return (n / 1048576).toFixed(2) + ' MB';
    }

    function cell(text, cls) {
      const td = document.createElement('td');
      td.textContent = text == null ? '' : String(text);
      if (cls) td.className = cls;
      return td;
    }

    function badgeCell(text, kind) {
      const td = document.createElement('td');
      const sp = document.createElement('span');
      sp.className = 'badge ' + kind;
      sp.textContent = text;
      td.appendChild(sp);
      return td;
    }

    function authHeaders() {
      const token = sessionStorage.getItem(TOKEN_KEY) || '';
      return { 'x-admin-token': token, 'content-type': 'application/json' };
    }

    function showLogin(msg) {
      if (pollTimer) { clearInterval(pollTimer); pollTimer = null; }
      document.getElementById('dashboard').classList.add('hidden');
      document.getElementById('loginCard').classList.remove('hidden');
      document.getElementById('loginErr').textContent = msg || '';
    }

    function renderOverview(data) {
      const s = data.stats || {};
      document.getElementById('kConnected').textContent = String(s.connectedNodes ?? 0);
      document.getElementById('kEligible').textContent = String(s.eligibleNodes ?? 0);
      document.getElementById('kBuyers').textContent = String(s.activeBuyersSeen ?? 0);
      document.getElementById('kReqs').textContent = String(s.totalForwardedRequests ?? 0);
      document.getElementById('kBytes').textContent = fmtBytes(s.totalForwardedBytes ?? 0);

      const nodesBody = document.getElementById('nodesBody');
      nodesBody.replaceChildren();
      const nodes = data.nodes || [];
      if (!nodes.length) {
        const tr = document.createElement('tr');
        const td = cell('No phones connected right now. Open app and tap Start Sharing.', 'muted');
        td.colSpan = 7;
        tr.appendChild(td);
        nodesBody.appendChild(tr);
      } else {
        for (const n of nodes) {
          const tr = document.createElement('tr');
          tr.appendChild(cell(n.nodeId));
          tr.appendChild(cell(n.opaqueUserKey));
          tr.appendChild(badgeCell(n.eligible ? 'ELIGIBLE' : n.connectionState, n.eligible ? 'ok' : 'warn'));
          tr.appendChild(cell((n.region || 'Global') + ' / ' + (n.networkType || 'Wi-Fi')));
          tr.appendChild(cell(fmtBytes(n.todayBytes)));
          tr.appendChild(cell(String(n.forwardedRequests || 0)));
          tr.appendChild(cell(n.lastHeartbeatAt ? new Date(n.lastHeartbeatAt).toLocaleTimeString() : '-'));
          nodesBody.appendChild(tr);
        }
      }

      const actBody = document.getElementById('activityBody');
      actBody.replaceChildren();
      const acts = data.activity || [];
      if (!acts.length) {
        const tr = document.createElement('tr');
        const td = cell('No forwarding requests recorded yet.', 'muted');
        td.colSpan = 7;
        tr.appendChild(td);
        actBody.appendChild(tr);
      } else {
        for (const a of acts) {
          const tr = document.createElement('tr');
          tr.appendChild(cell(a.timestamp ? new Date(a.timestamp).toLocaleTimeString() : '-'));
          tr.appendChild(cell(a.buyerOrgId || 'unknown'));
          tr.appendChild(cell(a.providerNodeId || '-'));
          tr.appendChild(cell(a.targetHost || '-'));
          tr.appendChild(badgeCell(a.outcome === 'OK' ? String(a.statusCode) : 'ERR', a.outcome === 'OK' ? 'ok' : 'err'));
          tr.appendChild(cell(fmtBytes(a.totalBytes)));
          tr.appendChild(cell((a.durationMs || 0) + ' ms'));
          actBody.appendChild(tr);
        }
      }
    }

    async function loadOverview() {
      const res = await fetch('/api/v1/admin/overview', { headers: authHeaders() });
      const data = await res.json().catch(() => ({}));
      if (res.status === 503) {
        showLogin('Server ADMIN_TOKEN is not set yet. Set ADMIN_TOKEN in Render Environment Variables first.');
        return false;
      }
      if (res.status === 401 || res.status === 403) {
        sessionStorage.removeItem(TOKEN_KEY);
        showLogin('Invalid Admin Token. Access denied.');
        return false;
      }
      if (!res.ok) {
        showLogin('Failed to load overview (' + res.status + ').');
        return false;
      }
      document.getElementById('loginCard').classList.add('hidden');
      document.getElementById('dashboard').classList.remove('hidden');
      renderOverview(data);
      return true;
    }

    async function unlock() {
      const tok = document.getElementById('tokenInput').value.trim();
      if (!tok) { document.getElementById('loginErr').textContent = 'Please enter ADMIN_TOKEN.'; return; }
      sessionStorage.setItem(TOKEN_KEY, tok);
      const ok = await loadOverview();
      if (ok) {
        if (pollTimer) clearInterval(pollTimer);
        pollTimer = setInterval(loadOverview, 5000);
      }
    }

    async function sendTestFetch() {
      const out = document.getElementById('fetchResult');
      out.textContent = 'Sending allowlisted request to connected provider phone...';
      const res = await fetch('/api/v1/relay/fetch', {
        method: 'POST',
        headers: authHeaders(),
        body: JSON.stringify({
          organizationId: document.getElementById('buyerOrg').value.trim() || 'sandbox_org',
          targetUrl: document.getElementById('targetUrl').value.trim(),
        }),
      });
      const data = await res.json().catch(() => ({ error: 'INVALID_RESPONSE' }));
      out.textContent = JSON.stringify(data, null, 2);
      if (res.status === 401) showLogin('Session expired or invalid token.');
      else loadOverview();
    }

    document.getElementById('loginBtn').addEventListener('click', unlock);
    document.getElementById('tokenInput').addEventListener('keydown', (e) => { if (e.key === 'Enter') unlock(); });
    document.getElementById('refreshBtn').addEventListener('click', loadOverview);
    document.getElementById('fetchBtn').addEventListener('click', sendTestFetch);
    document.getElementById('logoutBtn').addEventListener('click', () => {
      sessionStorage.removeItem(TOKEN_KEY);
      document.getElementById('tokenInput').value = '';
      showLogin('');
    });

    if (sessionStorage.getItem(TOKEN_KEY)) {
      loadOverview().then((ok) => { if (ok) pollTimer = setInterval(loadOverview, 5000); });
    }
  </script>
</body>
</html>`;

function safeTokenEquals(provided, expected) {
  if (!provided || !expected) return false;
  const a = crypto.createHash("sha256").update(String(provided)).digest();
  const b = crypto.createHash("sha256").update(String(expected)).digest();
  return crypto.timingSafeEqual(a, b);
}

function extractAdminToken(req) {
  const headerToken = req.headers["x-admin-token"];
  if (typeof headerToken === "string" && headerToken.trim()) {
    return headerToken.trim();
  }
  const authHeader = req.headers.authorization;
  if (typeof authHeader === "string" && authHeader.toLowerCase().startsWith("bearer ")) {
    return authHeader.slice(7).trim();
  }
  return "";
}

function createBandwidthHubServer({
  forwardTimeoutMs = 15_000,
  adminToken = process.env.ADMIN_TOKEN || "",
} = {}) {
  const configuredAdminToken = String(adminToken || "").trim();
  const metering = new MeteringLedgerService();
  metering.setOrgBalance("sandbox_org", 100_000); // $1,000 sandbox test balance
  const audit = new AuditLogger();
  const relay = new RelayHub({ metering, audit, forwardTimeoutMs });
  const jobs = new Map();
  const apiKeys = new Map();

  function requireAdmin(req, res, correlationId) {
    if (!configuredAdminToken) {
      res.writeHead(503);
      res.end(
        JSON.stringify({
          error: "ADMIN_TOKEN_NOT_CONFIGURED",
          message: "Set ADMIN_TOKEN environment variable on your server to enable admin and relay API access.",
          correlationId,
        })
      );
      return false;
    }
    const provided = extractAdminToken(req);
    if (!safeTokenEquals(provided, configuredAdminToken)) {
      res.writeHead(401);
      res.end(
        JSON.stringify({
          error: "UNAUTHORIZED",
          message: "Valid admin token required.",
          correlationId,
        })
      );
      return false;
    }
    return true;
  }

  const server = http.createServer((req, res) => {
    const correlationId = req.headers["x-correlation-id"] || crypto.randomUUID();
    res.setHeader("x-correlation-id", correlationId);
    res.setHeader("Access-Control-Allow-Origin", "*");
    res.setHeader("Access-Control-Allow-Methods", "GET,POST,DELETE,OPTIONS");
    res.setHeader("Access-Control-Allow-Headers", "content-type,authorization,x-admin-token,x-actor-role,x-actor-id,x-correlation-id");

    if (req.method === "OPTIONS") {
      res.writeHead(204);
      res.end();
      return;
    }

    const url = new URL(req.url, `http://${req.headers.host || "localhost"}`);

    if (req.method === "GET" && url.pathname === "/") {
      res.setHeader("content-type", "text/html; charset=utf-8");
      res.writeHead(200);
      res.end(PUBLIC_STATUS_HTML);
      return;
    }

    if (req.method === "GET" && (url.pathname === "/admin" || url.pathname === "/admin/")) {
      res.setHeader("content-type", "text/html; charset=utf-8");
      res.writeHead(200);
      res.end(ADMIN_CONSOLE_HTML);
      return;
    }

    res.setHeader("content-type", "application/json");

    if (req.method === "GET" && (url.pathname === "/healthz" || url.pathname === "/readyz")) {
      res.writeHead(200);
      res.end(JSON.stringify({ status: "ok", service: "bandwidthhub-control-plane", relay: relay.getStats(), adminConfigured: Boolean(configuredAdminToken), correlationId }));
      return;
    }

    if (req.method === "GET" && url.pathname === "/api/v1/relay/stats") {
      res.writeHead(200);
      res.end(JSON.stringify({ ...relay.getStats(), adminConfigured: Boolean(configuredAdminToken), correlationId }));
      return;
    }

    if (req.method === "GET" && url.pathname === "/api/v1/admin/overview") {
      if (!requireAdmin(req, res, correlationId)) return;
      res.writeHead(200);
      res.end(
        JSON.stringify({
          stats: relay.getStats(),
          nodes: relay.listAdminNodes(),
          activity: relay.listRecentActivity(50),
          auditCount: audit.events ? audit.events.length : 0,
          correlationId,
        })
      );
      return;
    }

    if (req.method === "GET" && url.pathname === "/api/v1/relay/nodes") {
      if (!requireAdmin(req, res, correlationId)) return;
      res.writeHead(200);
      res.end(JSON.stringify({ nodes: relay.listPublicNodes(), correlationId }));
      return;
    }

    let body = "";
    req.on("data", (chunk) => {
      body += chunk;
      if (body.length > 1_048_576) {
        req.destroy();
      }
    });

    req.on("end", async () => {
      let json = {};
      if (body) {
        try {
          json = JSON.parse(body);
        } catch {
          res.writeHead(400);
          res.end(JSON.stringify({ error: "INVALID_JSON", correlationId }));
          return;
        }
      }

      if (req.method === "POST" && url.pathname === "/api/v1/relay/fetch") {
        if (!requireAdmin(req, res, correlationId)) return;

        const targetUrl = String(json.targetUrl || "");
        const method = String(json.method || "GET").toUpperCase();
        const orgStatus = String(json.verificationStatus || "VERIFIED");
        const allowedDomains = Array.isArray(json.allowedDomains) && json.allowedDomains.length > 0
          ? json.allowedDomains.filter((d) => DEFAULT_ALLOWLIST.includes(String(d).toLowerCase()))
          : DEFAULT_ALLOWLIST;

        const decision = evaluateJobRequest({
          organization: { verificationStatus: orgStatus },
          job: {
            status: "ACTIVE",
            useCase: json.useCase || "REGIONAL_QA",
            allowedDomains,
          },
          targetUrl,
          method,
        });

        if (!decision.allowed) {
          res.writeHead(403);
          res.end(JSON.stringify({ error: decision.code, reason: decision.reason, allowedDomains: DEFAULT_ALLOWLIST, correlationId }));
          return;
        }

        try {
          const result = await relay.forwardRequest({
            targetUrl,
            method,
            organizationId: String(json.organizationId || "sandbox_org").slice(0, 64),
            jobId: String(json.jobId || "proto_job").slice(0, 64),
            requiredRegion: json.region || null,
          });
          res.writeHead(200);
          res.end(JSON.stringify({ ...result, correlationId }));
        } catch (err) {
          res.writeHead(err.httpStatus || 502);
          res.end(JSON.stringify({ error: err.code || "RELAY_FAILED", message: err.message, correlationId }));
        }
        return;
      }

      if (req.method === "POST" && url.pathname === "/api/v1/jobs") {
        if (!requireAdmin(req, res, correlationId)) return;
        const role = req.headers["x-actor-role"] || "READ_ONLY";
        if (!hasPermission(role, "jobs:write")) {
          res.writeHead(403);
          res.end(JSON.stringify({ error: "FORBIDDEN", correlationId }));
          return;
        }
        const jobId = crypto.randomUUID();
        const job = {
          id: jobId,
          organizationId: json.organizationId,
          name: json.name,
          useCase: json.useCase,
          allowedDomains: json.allowedDomains || [],
          status: "DRAFT",
        };
        jobs.set(jobId, job);
        audit.record({
          actorUserId: req.headers["x-actor-id"] || "unknown",
          actorRole: role,
          action: "JOB_CREATED",
          targetType: "business_job",
          targetId: jobId,
        });
        res.writeHead(201);
        res.end(JSON.stringify({ job, correlationId }));
        return;
      }

      if (req.method === "GET" && url.pathname === "/api/v1/jobs") {
        if (!requireAdmin(req, res, correlationId)) return;
        res.writeHead(200);
        res.end(JSON.stringify({ items: Array.from(jobs.values()), correlationId }));
        return;
      }

      if (req.method === "POST" && url.pathname === "/api/v1/api-keys") {
        if (!requireAdmin(req, res, correlationId)) return;
        const rawKey = `bh_live_${crypto.randomBytes(24).toString("hex")}`;
        const keyId = crypto.randomUUID();
        apiKeys.set(keyId, {
          id: keyId,
          name: json.name || "Default Key",
          prefix: rawKey.slice(0, 14),
          hash: hashApiKey(rawKey),
          scopes: json.scopes || ["jobs:read"],
        });
        res.writeHead(201);
        res.end(JSON.stringify({ id: keyId, secretShownOnce: rawKey, correlationId }));
        return;
      }

      res.writeHead(404);
      res.end(JSON.stringify({ error: "NOT_FOUND", correlationId }));
    });
  });

  server.on("upgrade", (req, socket) => {
    const reqUrl = new URL(req.url, `http://${req.headers.host || "localhost"}`);
    if (reqUrl.pathname === "/ws/node") {
      relay.handleUpgrade(req, socket);
    } else {
      socket.write("HTTP/1.1 404 Not Found\r\n\r\n");
      socket.destroy();
    }
  });

  return { server, relay, metering, audit, evaluateJobRequest, selectEligibleNode };
}

if (require.main === module) {
  const port = Number(process.env.PORT || 4000);
  const { server } = createBandwidthHubServer();
  server.listen(port, "0.0.0.0", () => {
    console.log(`BandwidthHub Control Plane & Live Relay listening on port ${port}`);
    console.log(`Admin Panel: /admin (protected by ADMIN_TOKEN env var: ${process.env.ADMIN_TOKEN ? "CONFIGURED" : "NOT SET - LOCKED"})`);
  });
}

module.exports = { createBandwidthHubServer };
