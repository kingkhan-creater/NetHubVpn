"use strict";

const http = require("http");
const crypto = require("crypto");
const { evaluateJobRequest } = require("./modules/policy/policy-engine");
const { selectEligibleNode } = require("./modules/scheduler/node-scheduler");
const { MeteringLedgerService } = require("./modules/metering/metering-ledger.service");
const { AuditLogger, hashApiKey, hasPermission } = require("./modules/auth/rbac");
const { RelayHub, DEFAULT_ALLOWLIST } = require("./modules/relay/ws-relay");

const LIVE_TEST_CONSOLE_HTML = `<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width,initial-scale=1" />
  <title>BandwidthHub Live Relay Test Console</title>
  <style>
    body { font-family: system-ui, sans-serif; background: #0a192f; color: #e6f1ff; margin: 0; padding: 24px; }
    .card { max-width: 780px; margin: 0 auto 18px; background: #112240; border: 1px solid #233554; border-radius: 14px; padding: 20px; }
    input, button { font-size: 14px; padding: 10px 12px; border-radius: 8px; border: 1px solid #233554; }
    input { width: 100%; box-sizing: border-box; background: #0a192f; color: #fff; margin: 8px 0 12px; }
    button { background: #00d4aa; color: #0a192f; font-weight: 700; cursor: pointer; border: none; }
    pre { background: #0a192f; padding: 12px; border-radius: 8px; overflow-x: auto; font-size: 12px; border: 1px solid #233554; }
    .muted { color: #8892b0; font-size: 13px; }
    .badge { display: inline-block; padding: 3px 10px; border-radius: 999px; background: rgba(0,212,170,0.18); color: #00d4aa; font-size: 12px; font-weight: 600; }
  </style>
</head>
<body>
  <div class="card">
    <span class="badge">Prototype • Allowlist-Only Relay • Not a VPN</span>
    <h1>BandwidthHub Live Relay Test Console</h1>
    <p class="muted">Connect your Android Provider App (Sharing Settings → Live Relay Gateway URL) to <code>ws://&lt;THIS_HOST&gt;/ws/node</code>, enable sharing with consent, then send an allowlisted HTTPS test request through your phone below.</p>
    <div id="stats" class="muted">Loading live node inventory...</div>
    <pre id="nodes">[]</pre>
    <button type="button" onclick="refreshNodes()">Refresh Live Nodes</button>
  </div>
  <div class="card">
    <h3>Send Allowlisted Test Request Through Connected Phone</h3>
    <label for="url">HTTPS Target URL (Allowed: example.com, httpbin.org, jsonplaceholder.typicode.com)</label>
    <input id="url" value="https://httpbin.org/ip" />
    <button type="button" onclick="sendFetch()">Fetch Via Connected Android Phone</button>
    <pre id="result">Waiting for test request...</pre>
  </div>
  <script>
    async function refreshNodes() {
      const s = await (await fetch('/api/v1/relay/stats')).json();
      const n = await (await fetch('/api/v1/relay/nodes')).json();
      document.getElementById('stats').textContent = 'Connected: ' + s.connectedNodes + ' | Eligible (Consent+ON): ' + s.eligibleNodes + ' | Forwarded Requests: ' + s.totalForwardedRequests + ' | Bytes: ' + s.totalForwardedBytes;
      document.getElementById('nodes').textContent = JSON.stringify(n.nodes, null, 2);
    }
    async function sendFetch() {
      const out = document.getElementById('result');
      out.textContent = 'Forwarding request over WebSocket to Android provider node...';
      try {
        const res = await fetch('/api/v1/relay/fetch', {
          method: 'POST',
          headers: { 'content-type': 'application/json' },
          body: JSON.stringify({ targetUrl: document.getElementById('url').value.trim() })
        });
        const data = await res.json();
        out.textContent = JSON.stringify(data, null, 2);
        refreshNodes();
      } catch (e) {
        out.textContent = 'Error: ' + e.message;
      }
    }
    refreshNodes();
    setInterval(refreshNodes, 5000);
  </script>
</body>
</html>`;

function createBandwidthHubServer({ forwardTimeoutMs = 15_000 } = {}) {
  const metering = new MeteringLedgerService();
  metering.setOrgBalance("sandbox_org", 100_000); // $1,000 sandbox test balance
  const audit = new AuditLogger();
  const relay = new RelayHub({ metering, audit, forwardTimeoutMs });
  const jobs = new Map();
  const apiKeys = new Map();

  const server = http.createServer((req, res) => {
    const correlationId = req.headers["x-correlation-id"] || crypto.randomUUID();
    res.setHeader("x-correlation-id", correlationId);
    res.setHeader("Access-Control-Allow-Origin", "*");
    res.setHeader("Access-Control-Allow-Methods", "GET,POST,DELETE,OPTIONS");
    res.setHeader("Access-Control-Allow-Headers", "content-type,authorization,x-actor-role,x-actor-id,x-correlation-id");

    if (req.method === "OPTIONS") {
      res.writeHead(204);
      res.end();
      return;
    }

    const url = new URL(req.url, `http://${req.headers.host || "localhost"}`);

    if (req.method === "GET" && url.pathname === "/") {
      res.setHeader("content-type", "text/html; charset=utf-8");
      res.writeHead(200);
      res.end(LIVE_TEST_CONSOLE_HTML);
      return;
    }

    res.setHeader("content-type", "application/json");

    if (req.method === "GET" && (url.pathname === "/healthz" || url.pathname === "/readyz")) {
      res.writeHead(200);
      res.end(JSON.stringify({ status: "ok", service: "bandwidthhub-control-plane", relay: relay.getStats(), correlationId }));
      return;
    }

    if (req.method === "GET" && url.pathname === "/api/v1/relay/nodes") {
      res.writeHead(200);
      res.end(JSON.stringify({ nodes: relay.listPublicNodes(), correlationId }));
      return;
    }

    if (req.method === "GET" && url.pathname === "/api/v1/relay/stats") {
      res.writeHead(200);
      res.end(JSON.stringify({ ...relay.getStats(), correlationId }));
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
            organizationId: json.organizationId || "sandbox_org",
            jobId: json.jobId || "proto_job",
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
        res.writeHead(200);
        res.end(JSON.stringify({ items: Array.from(jobs.values()), correlationId }));
        return;
      }

      if (req.method === "POST" && url.pathname === "/api/v1/api-keys") {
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
    console.log(`BandwidthHub Control Plane & Live Relay listening on http://localhost:${port}`);
    console.log(`Provider Android WebSocket endpoint: ws://<YOUR_LAN_IP>:${port}/ws/node`);
  });
}

module.exports = { createBandwidthHubServer };
