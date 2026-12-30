"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const net = require("node:net");
const crypto = require("node:crypto");
const http = require("node:http");
const { createBandwidthHubServer } = require("../src/server");

const TEST_ADMIN_TOKEN = "test_admin_secret_987654";

function encodeClientFrame(text) {
  const payload = Buffer.from(text, "utf8");
  const maskKey = crypto.randomBytes(4);
  const masked = Buffer.alloc(payload.length);
  for (let i = 0; i < payload.length; i += 1) {
    masked[i] = payload[i] ^ maskKey[i % 4];
  }
  let header;
  if (payload.length < 126) {
    header = Buffer.alloc(2);
    header[0] = 0x81;
    header[1] = 0x80 | payload.length;
  } else {
    header = Buffer.alloc(4);
    header[0] = 0x81;
    header[1] = 0x80 | 126;
    header.writeUInt16BE(payload.length, 2);
  }
  return Buffer.concat([header, maskKey, masked]);
}

function connectRawWsNode(port, onJsonMessage) {
  return new Promise((resolve, reject) => {
    const key = crypto.randomBytes(16).toString("base64");
    const socket = net.connect(port, "127.0.0.1", () => {
      socket.write(
        [
          "GET /ws/node HTTP/1.1",
          `Host: 127.0.0.1:${port}`,
          "Upgrade: websocket",
          "Connection: Upgrade",
          `Sec-WebSocket-Key: ${key}`,
          "Sec-WebSocket-Version: 13",
          "\r\n",
        ].join("\r\n")
      );
    });

    let upgraded = false;
    let buf = Buffer.alloc(0);

    socket.on("data", (chunk) => {
      buf = Buffer.concat([buf, chunk]);
      if (!upgraded) {
        const marker = buf.indexOf("\r\n\r\n");
        if (marker === -1) return;
        const head = buf.subarray(0, marker).toString("utf8");
        if (!head.includes("101 Switching Protocols")) {
          reject(new Error(`Unexpected handshake: ${head}`));
          return;
        }
        upgraded = true;
        buf = buf.subarray(marker + 4);
        resolve({
          socket,
          send: (obj) => socket.write(encodeClientFrame(JSON.stringify(obj))),
          close: () => new Promise((r) => {
            const t = setTimeout(() => { socket.destroy(); r(); }, 500);
            socket.once("close", () => { clearTimeout(t); r(); });
            socket.end();
          }),
        });
      }

      while (upgraded && buf.length >= 2) {
        const opcode = buf[0] & 0x0f;
        let len = buf[1] & 0x7f;
        let offset = 2;
        if (len === 126) {
          if (buf.length < 4) return;
          len = buf.readUInt16BE(2);
          offset = 4;
        }
        if (buf.length < offset + len) return;
        const payload = buf.subarray(offset, offset + len);
        buf = buf.subarray(offset + len);
        if (opcode === 0x1) {
          onJsonMessage(JSON.parse(payload.toString("utf8")));
        }
      }
    });

    socket.on("error", reject);
  });
}

function postJson(port, path, body, extraHeaders = {}) {
  return new Promise((resolve, reject) => {
    const data = JSON.stringify(body);
    const req = http.request(
      {
        host: "127.0.0.1",
        port,
        path,
        method: "POST",
        agent: false,
        headers: {
          "content-type": "application/json",
          "content-length": Buffer.byteLength(data),
          connection: "close",
          ...extraHeaders,
        },
      },
      (res) => {
        let raw = "";
        res.on("data", (c) => { raw += c; });
        res.on("end", () => resolve({ status: res.statusCode, body: JSON.parse(raw) }));
      }
    );
    req.on("error", reject);
    req.write(data);
    req.end();
  });
}

function getJson(port, path, extraHeaders = {}) {
  return new Promise((resolve, reject) => {
    http.get({ host: "127.0.0.1", port, path, agent: false, headers: { connection: "close", ...extraHeaders } }, (res) => {
      let raw = "";
      res.on("data", (c) => { raw += c; });
      res.on("end", () => resolve({ status: res.statusCode, body: JSON.parse(raw) }));
    }).on("error", reject);
  });
}

test("Admin Panel strictly locks access to verified king.khan648k@gmail.com Google ID token", { timeout: 6000 }, async (t) => {
  const futureExp = Math.floor(Date.now() / 1000) + 3600;
  const pastExp = Math.floor(Date.now() / 1000) - 60;
  const clientId = "176297897882-lc1499tncf5g2o0ij939j5g713tdoh1p.apps.googleusercontent.com";
  const makeFakeJwt = (tag) => `eyJhbGciOiJSUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.${tag}_sig_padding_value_123456`;

  const tokens = {
    [makeFakeJwt("owner")]: { aud: clientId, iss: "https://accounts.google.com", exp: String(futureExp), email: "king.khan648k@gmail.com", email_verified: "true" },
    [makeFakeJwt("other")]: { aud: clientId, iss: "https://accounts.google.com", exp: String(futureExp), email: "stranger@gmail.com", email_verified: "true" },
    [makeFakeJwt("unverified")]: { aud: clientId, iss: "https://accounts.google.com", exp: String(futureExp), email: "king.khan648k@gmail.com", email_verified: "false" },
    [makeFakeJwt("wrongaud")]: { aud: "other-app.apps.googleusercontent.com", iss: "https://accounts.google.com", exp: String(futureExp), email: "king.khan648k@gmail.com", email_verified: "true" },
    [makeFakeJwt("expired")]: { aud: clientId, iss: "https://accounts.google.com", exp: String(pastExp), email: "king.khan648k@gmail.com", email_verified: "true" },
  };

  const { server } = createBandwidthHubServer({
    forwardTimeoutMs: 2000,
    adminToken: "",
    tokenInfoFetcher: async (tok) => tokens[tok] || null,
  });
  await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));
  t.after(() => { server.closeAllConnections?.(); server.close(); });
  const port = server.address().port;

  // Missing auth -> 401
  assert.equal((await getJson(port, "/api/v1/admin/overview")).status, 401);
  // Different Gmail -> 403
  assert.equal((await getJson(port, "/api/v1/admin/overview", { authorization: `Bearer ${makeFakeJwt("other")}` })).status, 403);
  // Unverified email -> 403
  assert.equal((await getJson(port, "/api/v1/admin/overview", { authorization: `Bearer ${makeFakeJwt("unverified")}` })).status, 403);
  // Wrong audience -> 401
  assert.equal((await getJson(port, "/api/v1/admin/overview", { authorization: `Bearer ${makeFakeJwt("wrongaud")}` })).status, 401);
  // Expired -> 401
  assert.equal((await getJson(port, "/api/v1/admin/overview", { authorization: `Bearer ${makeFakeJwt("expired")}` })).status, 401);
  // Verified owner -> 200!
  const okRes = await getJson(port, "/api/v1/admin/overview", { authorization: `Bearer ${makeFakeJwt("owner")}` });
  assert.equal(okRes.status, 200);
  assert.equal(okRes.body.authenticatedEmail, "king.khan648k@gmail.com");
  assert.equal(okRes.body.authMethod, "GOOGLE_ID_TOKEN");
});

test("RelayHub enforces ADMIN_TOKEN, allowlist/SSRF, consent gating, forwards, logs buyer/provider activity, and cleans up on disconnect", { timeout: 8000 }, async (t) => {
  const { server, metering } = createBandwidthHubServer({ forwardTimeoutMs: 3000, adminToken: TEST_ADMIN_TOKEN });
  metering.setOrgBalance("buyer_acme_corp", 50_000);
  const openSockets = [];
  await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));
  t.after(() => {
    for (const s of openSockets) s.destroy();
    server.closeAllConnections?.();
    server.close();
  });
  const port = server.address().port;
  const auth = { "x-admin-token": TEST_ADMIN_TOKEN };

  // 0) Unauthorized requests blocked
  const noAuthOverview = await getJson(port, "/api/v1/admin/overview");
  assert.equal(noAuthOverview.status, 401);
  const badAuthNodes = await getJson(port, "/api/v1/relay/nodes", { "x-admin-token": "wrong" });
  assert.equal(badAuthNodes.status, 401);
  const noAuthFetch = await postJson(port, "/api/v1/relay/fetch", { targetUrl: "https://httpbin.org/ip" });
  assert.equal(noAuthFetch.status, 401);

  // 1) Block private IP / SSRF targets even with valid admin token
  const ssrfRes = await postJson(port, "/api/v1/relay/fetch", { targetUrl: "https://127.0.0.1/secret" }, auth);
  assert.equal(ssrfRes.status, 403);

  // 2) Block non-allowlisted domain
  const blockedDomain = await postJson(port, "/api/v1/relay/fetch", { targetUrl: "https://evil.example.org/data" }, auth);
  assert.equal(blockedDomain.status, 403);

  // 3) Connect unconsented/paused node -> still 503 NO_ELIGIBLE_NODE
  const pausedNode = await connectRawWsNode(port, () => {});
  openSockets.push(pausedNode.socket);
  pausedNode.send({
    type: "REGISTER",
    nodeId: "node_paused_1",
    userId: "user_secret_pii_1",
    consentActive: false,
    sharingEnabled: true,
    revoked: false,
    networkType: "Wi-Fi",
    region: "PK",
  });
  await new Promise((r) => setTimeout(r, 50));
  const pausedFetch = await postJson(port, "/api/v1/relay/fetch", { targetUrl: "https://httpbin.org/ip" }, auth);
  assert.equal(pausedFetch.status, 503);
  assert.equal(pausedFetch.body.error, "NO_ELIGIBLE_NODE");
  await pausedNode.close();

  // 4) Connect consented ONLINE node -> forwards request, settles bytes, and records buyer->provider activity
  let activeNode;
  activeNode = await connectRawWsNode(port, (msg) => {
    if (msg.type === "FORWARD_REQUEST") {
      activeNode.send({
        type: "FORWARD_RESPONSE",
        requestId: msg.requestId,
        statusCode: 200,
        ingressBytes: 22,
        egressBytes: 1024,
        bodyPreview: '{"origin":"203.0.113.42"}',
      });
    }
  });
  openSockets.push(activeNode.socket);
  activeNode.send({
    type: "REGISTER",
    nodeId: "node_live_1",
    userId: "private_user_id_should_not_leak",
    consentActive: true,
    sharingEnabled: true,
    revoked: false,
    networkType: "Wi-Fi",
    region: "PK",
  });
  await new Promise((r) => setTimeout(r, 50));

  const nodesRes = await getJson(port, "/api/v1/relay/nodes", auth);
  assert.equal(nodesRes.status, 200);
  assert.equal(nodesRes.body.nodes.length, 1);
  assert.equal(nodesRes.body.nodes[0].eligible, true);
  assert.equal(nodesRes.body.nodes[0].userId, undefined); // No provider PII exposed

  const fetchRes = await postJson(
    port,
    "/api/v1/relay/fetch",
    { targetUrl: "https://httpbin.org/ip", organizationId: "buyer_acme_corp" },
    auth
  );
  assert.equal(fetchRes.status, 200);
  assert.equal(fetchRes.body.buyerOrgId, "buyer_acme_corp");
  assert.equal(fetchRes.body.proxiedViaNodeId, "node_live_1");
  assert.equal(fetchRes.body.statusCode, 200);
  assert.equal(fetchRes.body.totalBytes, 1046);
  assert.equal(fetchRes.body.settled, true);

  // Admin overview shows who took (buyer_acme_corp) and who gave (node_live_1)
  const overview = await getJson(port, "/api/v1/admin/overview", auth);
  assert.equal(overview.status, 200);
  assert.equal(overview.body.stats.activeBuyersSeen, 1);
  assert.equal(overview.body.nodes.length, 1);
  assert.equal(overview.body.nodes[0].userId, undefined);
  assert.equal(overview.body.activity.length, 1);
  assert.equal(overview.body.activity[0].buyerOrgId, "buyer_acme_corp");
  assert.equal(overview.body.activity[0].providerNodeId, "node_live_1");
  assert.equal(overview.body.activity[0].targetHost, "httpbin.org");

  // 5) Disconnect immediately removes node from eligibility
  await activeNode.close();
  await new Promise((r) => setTimeout(r, 50));
  const afterClose = await postJson(port, "/api/v1/relay/fetch", { targetUrl: "https://httpbin.org/ip" }, auth);
  assert.equal(afterClose.status, 503);
  assert.equal(afterClose.body.error, "NO_ELIGIBLE_NODE");
});
