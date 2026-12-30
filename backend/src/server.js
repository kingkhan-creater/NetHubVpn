"use strict";

const http = require("http");
const crypto = require("crypto");
const { evaluateJobRequest } = require("./modules/policy/policy-engine");
const { selectEligibleNode } = require("./modules/scheduler/node-scheduler");
const { MeteringLedgerService } = require("./modules/metering/metering-ledger.service");
const { AuditLogger, hashApiKey, hasPermission } = require("./modules/auth/rbac");
const { RelayHub, DEFAULT_ALLOWLIST } = require("./modules/relay/ws-relay");
const { createAdminAuthVerifier } = require("./modules/auth/google-admin-auth");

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
    <p class="muted">Provider phones connect automatically over encrypted WebSocket (<code>/ws/node</code>). Node details, buyer activity, and controls are locked to the owner Google account.</p>
    <div class="grid">
      <div class="stat"><div id="connected" class="num">-</div><div class="lbl">Connected Nodes</div></div>
      <div class="stat"><div id="eligible" class="num">-</div><div class="lbl">Active (Consent + ON)</div></div>
      <div class="stat"><div id="reqs" class="num">-</div><div class="lbl">Requests Served</div></div>
      <div class="stat"><div id="bytes" class="num">-</div><div class="lbl">Bytes Transferred</div></div>
    </div>
    <a class="btn" href="/admin">Open Owner Admin Panel</a>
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

function buildAdminConsoleHtml({ adminEmail, googleClientId, tokenFallbackConfigured }) {
  const safeCfg = JSON.stringify({ adminEmail, googleClientId, tokenFallbackConfigured })
    .replace(/</g, "\\u003c");
  return `<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width,initial-scale=1" />
  <title>BandwidthHub Owner Admin Monitor</title>
  <script src="https://accounts.google.com/gsi/client" async defer></script>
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
    .muted { color: #8892b0; font-size: 13px; line-height: 1.5; }
    pre { background: #0a192f; padding: 12px; border-radius: 8px; overflow-x: auto; font-size: 12px; border: 1px solid #233554; }
    details { margin-top: 16px; border-top: 1px solid #233554; padding-top: 12px; }
    summary { cursor: pointer; color: #8892b0; font-size: 13px; }
    .hidden { display: none; }
    .gsi-box { display: flex; justify-content: center; margin: 18px 0 10px; min-height: 44px; }
  </style>
</head>
<body>
  <div class="wrap">
    <div id="loginCard" class="card" style="max-width:460px;margin:40px auto;text-align:center;">
      <span class="badge ok">OWNER GOOGLE SIGN-IN ONLY</span>
      <h2 style="margin:12px 0 6px;">BandwidthHub Admin Panel</h2>
      <p class="muted">Yeh panel sirf <strong id="ownerEmailLbl"></strong> ke verified Google account se khulta hai. Kisi aur Gmail ID ko access nahi milega.</p>
      <div id="googleBtnWrap" class="gsi-box"></div>
      <p id="loginErr" class="muted" style="color:#ff6b8b;margin-top:8px;"></p>

      <details id="tokenFallbackBox" style="text-align:left;">
        <summary>Backup: Login with ADMIN_TOKEN (optional)</summary>
        <input id="tokenInput" type="password" placeholder="Optional ADMIN_TOKEN" autocomplete="off" />
        <button type="button" id="loginTokenBtn" style="width:100%;" class="secondary">Unlock with Token</button>
      </details>
    </div>

    <div id="dashboard" class="hidden">
      <div class="card">
        <div class="row">
          <div>
            <span class="badge ok" id="authBadge">VERIFIED OWNER</span>
            <h1 style="margin:6px 0 2px;font-size:22px;">Live Bandwidth Monitor</h1>
            <div class="muted">Dekhein kaun sa phone net de raha hai (Providers) aur kaun sa buyer le raha hai (Activity).</div>
          </div>
          <div style="display:flex;gap:8px;">
            <button type="button" class="secondary" id="refreshBtn">Refresh</button>
            <button type="button" class="secondary" id="logoutBtn">Sign Out</button>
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
        <label for="buyerOrg" class="muted">Buyer / Customer Org ID (test balance: sandbox_org)</label>
        <input id="buyerOrg" value="sandbox_org" />
        <label for="targetUrl" class="muted">HTTPS URL (Allowed: example.com, httpbin.org, jsonplaceholder.typicode.com)</label>
        <input id="targetUrl" value="https://httpbin.org/ip" />
        <button type="button" id="fetchBtn">Fetch Via Connected Android Phone</button>
        <pre id="fetchResult">Ready.</pre>
      </div>
    </div>
  </div>
  <script>
    const CFG = ${safeCfg};
    const SESSION_CRED_KEY = 'bh_admin_cred';
    const SESSION_MODE_KEY = 'bh_admin_mode';
    let pollTimer = null;

    document.getElementById('ownerEmailLbl').textContent = CFG.adminEmail;
    if (!CFG.tokenFallbackConfigured) {
      document.getElementById('tokenFallbackBox').classList.add('hidden');
    }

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
      const cred = sessionStorage.getItem(SESSION_CRED_KEY) || '';
      const mode = sessionStorage.getItem(SESSION_MODE_KEY) || 'google';
      const h = { 'content-type': 'application/json' };
      if (mode === 'token') h['x-admin-token'] = cred;
      else h['authorization'] = 'Bearer ' + cred;
      return h;
    }

    function showLogin(msg) {
      if (pollTimer) { clearInterval(pollTimer); pollTimer = null; }
      document.getElementById('dashboard').classList.add('hidden');
      document.getElementById('loginCard').classList.remove('hidden');
      document.getElementById('loginErr').textContent = msg || '';
    }

    function renderOverview(data) {
      const s = data.stats || {};
      if (data.authenticatedEmail) {
        document.getElementById('authBadge').textContent = 'OWNER: ' + data.authenticatedEmail;
      }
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
      if (res.status === 401 || res.status === 403) {
        sessionStorage.removeItem(SESSION_CRED_KEY);
        showLogin(data.message || 'Access denied.');
        return false;
      }
      if (!res.ok) {
        showLogin(data.message || 'Failed to load overview (' + res.status + ').');
        return false;
      }
      document.getElementById('loginCard').classList.add('hidden');
      document.getElementById('dashboard').classList.remove('hidden');
      renderOverview(data);
      return true;
    }

    async function onGoogleCredential(resp) {
      if (!resp || !resp.credential) {
        showLogin('Google Sign-In did not return a credential.');
        return;
      }
      sessionStorage.setItem(SESSION_MODE_KEY, 'google');
      sessionStorage.setItem(SESSION_CRED_KEY, resp.credential);
      const ok = await loadOverview();
      if (ok) {
        if (pollTimer) clearInterval(pollTimer);
        pollTimer = setInterval(loadOverview, 5000);
      }
    }

    function initGoogleButton() {
      if (window.google && window.google.accounts && window.google.accounts.id) {
        window.google.accounts.id.initialize({
          client_id: CFG.googleClientId,
          callback: onGoogleCredential,
          auto_select: false,
        });
        window.google.accounts.id.renderButton(document.getElementById('googleBtnWrap'), {
          theme: 'filled_black',
          size: 'large',
          text: 'signin_with',
          shape: 'pill',
          width: 280,
        });
        return;
      }
      setTimeout(initGoogleButton, 250);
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
      if (res.status === 401 || res.status === 403) showLogin(data.message || 'Access denied.');
      else loadOverview();
    }

    document.getElementById('loginTokenBtn').addEventListener('click', async () => {
      const tok = document.getElementById('tokenInput').value.trim();
      if (!tok) { document.getElementById('loginErr').textContent = 'Please enter ADMIN_TOKEN.'; return; }
      sessionStorage.setItem(SESSION_MODE_KEY, 'token');
      sessionStorage.setItem(SESSION_CRED_KEY, tok);
      const ok = await loadOverview();
      if (ok) {
        if (pollTimer) clearInterval(pollTimer);
        pollTimer = setInterval(loadOverview, 5000);
      }
    });
    document.getElementById('refreshBtn').addEventListener('click', loadOverview);
    document.getElementById('fetchBtn').addEventListener('click', sendTestFetch);
    document.getElementById('logoutBtn').addEventListener('click', () => {
      sessionStorage.removeItem(SESSION_CRED_KEY);
      sessionStorage.removeItem(SESSION_MODE_KEY);
      if (window.google && window.google.accounts && window.google.accounts.id) {
        window.google.accounts.id.disableAutoSelect();
      }
      showLogin('');
    });

    initGoogleButton();
    if (sessionStorage.getItem(SESSION_CRED_KEY)) {
      loadOverview().then((ok) => { if (ok) pollTimer = setInterval(loadOverview, 5000); });
    }
  </script>
</body>
</html>`;
}

function createBandwidthHubServer({
  forwardTimeoutMs = 15_000,
  adminToken = process.env.ADMIN_TOKEN || "",
  adminEmail = process.env.ADMIN_EMAIL,
  googleClientId = process.env.GOOGLE_OAUTH_CLIENT_ID,
  tokenInfoFetcher,
} = {}) {
  const adminAuth = createAdminAuthVerifier({
    adminEmail,
    googleClientId,
    adminToken,
    ...(tokenInfoFetcher ? { tokenInfoFetcher } : {}),
  });
  const adminHtml = buildAdminConsoleHtml({
    adminEmail: adminAuth.adminEmail,
    googleClientId: adminAuth.googleClientId,
    tokenFallbackConfigured: adminAuth.tokenFallbackConfigured,
  });

  const metering = new MeteringLedgerService();
  metering.setOrgBalance("sandbox_org", 100_000); // $1,000 sandbox test balance
  const audit = new AuditLogger();
  const relay = new RelayHub({ metering, audit, forwardTimeoutMs });
  const jobs = new Map();
  const apiKeys = new Map();

  async function requireAdmin(req, res, correlationId) {
    const check = await adminAuth.verifyAdminRequest(req);
    if (!check.ok) {
      res.writeHead(check.status);
      res.end(
        JSON.stringify({
          error: check.error,
          message: check.message,
          correlationId,
        })
      );
      return null;
    }
    return check;
  }

  const server = http.createServer(async (req, res) => {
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
      res.end(adminHtml);
      return;
    }

    res.setHeader("content-type", "application/json");

    if (req.method === "GET" && (url.pathname === "/healthz" || url.pathname === "/readyz")) {
      res.writeHead(200);
      res.end(JSON.stringify({ status: "ok", service: "bandwidthhub-control-plane", relay: relay.getStats(), ownerGoogleAuthEnabled: true, correlationId }));
      return;
    }

    if (req.method === "GET" && url.pathname === "/api/v1/relay/stats") {
      res.writeHead(200);
      res.end(JSON.stringify({ ...relay.getStats(), ownerGoogleAuthEnabled: true, correlationId }));
      return;
    }

    if (req.method === "GET" && url.pathname === "/api/v1/admin/overview") {
      const admin = await requireAdmin(req, res, correlationId);
      if (!admin) return;
      res.writeHead(200);
      res.end(
        JSON.stringify({
          authenticatedEmail: admin.email,
          authMethod: admin.method,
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
      const admin = await requireAdmin(req, res, correlationId);
      if (!admin) return;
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
        const admin = await requireAdmin(req, res, correlationId);
        if (!admin) return;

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
        const admin = await requireAdmin(req, res, correlationId);
        if (!admin) return;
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
          actorUserId: req.headers["x-actor-id"] || admin.email,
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
        const admin = await requireAdmin(req, res, correlationId);
        if (!admin) return;
        res.writeHead(200);
        res.end(JSON.stringify({ items: Array.from(jobs.values()), correlationId }));
        return;
      }

      if (req.method === "POST" && url.pathname === "/api/v1/api-keys") {
        const admin = await requireAdmin(req, res, correlationId);
        if (!admin) return;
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

  return { server, relay, metering, audit, adminAuth, evaluateJobRequest, selectEligibleNode };
}

if (require.main === module) {
  const port = Number(process.env.PORT || 4000);
  const { server, adminAuth } = createBandwidthHubServer();
  server.listen(port, "0.0.0.0", () => {
    console.log(`BandwidthHub Control Plane & Live Relay listening on port ${port}`);
    console.log(`Admin Panel: /admin (Google Sign-In locked to: ${adminAuth.adminEmail})`);
  });
}

module.exports = { createBandwidthHubServer };
