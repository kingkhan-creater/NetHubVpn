"use strict";

const http = require("http");
const crypto = require("crypto");
const { evaluateJobRequest } = require("./modules/policy/policy-engine");
const { selectEligibleNode } = require("./modules/scheduler/node-scheduler");
const { MeteringLedgerService } = require("./modules/metering/metering-ledger.service");
const { AuditLogger, hashApiKey, hasPermission } = require("./modules/auth/rbac");

function createBandwidthHubServer() {
  const metering = new MeteringLedgerService();
  const audit = new AuditLogger();
  const jobs = new Map();
  const apiKeys = new Map();

  const server = http.createServer((req, res) => {
    const correlationId = req.headers["x-correlation-id"] || crypto.randomUUID();
    res.setHeader("x-correlation-id", correlationId);
    res.setHeader("content-type", "application/json");

    const url = new URL(req.url, `http://${req.headers.host || "localhost"}`);

    if (req.method === "GET" && (url.pathname === "/healthz" || url.pathname === "/readyz")) {
      res.writeHead(200);
      res.end(JSON.stringify({ status: "ok", service: "bandwidthhub-control-plane", correlationId }));
      return;
    }

    let body = "";
    req.on("data", (chunk) => {
      body += chunk;
      if (body.length > 1_048_576) {
        req.destroy();
      }
    });

    req.on("end", () => {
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

  return { server, metering, audit, evaluateJobRequest, selectEligibleNode };
}

if (require.main === module) {
  const port = Number(process.env.PORT || 4000);
  const { server } = createBandwidthHubServer();
  server.listen(port, () => {
    console.log(`BandwidthHub Control Plane listening on port ${port}`);
  });
}

module.exports = { createBandwidthHubServer };
