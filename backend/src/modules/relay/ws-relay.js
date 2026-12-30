"use strict";

const crypto = require("crypto");
const { selectEligibleNode } = require("../scheduler/node-scheduler");

const WS_MAGIC = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";
const MAX_FRAME_BYTES = 1_048_576; // 1 MB safety limit
const DEFAULT_FORWARD_TIMEOUT_MS = 15_000;
const DEFAULT_ALLOWLIST = ["example.com", "httpbin.org", "jsonplaceholder.typicode.com"];

function encodeWsFrame(payloadBuffer, opcode = 0x1) {
  const payload = Buffer.isBuffer(payloadBuffer)
    ? payloadBuffer
    : Buffer.from(String(payloadBuffer), "utf8");
  const len = payload.length;
  let header;
  if (len < 126) {
    header = Buffer.alloc(2);
    header[0] = 0x80 | opcode;
    header[1] = len;
  } else if (len < 65536) {
    header = Buffer.alloc(4);
    header[0] = 0x80 | opcode;
    header[1] = 126;
    header.writeUInt16BE(len, 2);
  } else {
    header = Buffer.alloc(10);
    header[0] = 0x80 | opcode;
    header[1] = 127;
    header.writeBigUInt64BE(BigInt(len), 2);
  }
  return Buffer.concat([header, payload]);
}

function sendJson(socket, obj) {
  if (socket.destroyed || !socket.writable) return false;
  try {
    socket.write(encodeWsFrame(JSON.stringify(obj), 0x1));
    return true;
  } catch {
    return false;
  }
}

function attachWsDecoder(socket, { onMessage, onClose }) {
  let buffer = Buffer.alloc(0);
  let closed = false;

  const finish = () => {
    if (closed) return;
    closed = true;
    onClose();
  };

  socket.on("data", (chunk) => {
    buffer = Buffer.concat([buffer, chunk]);
    while (buffer.length >= 2) {
      const byte0 = buffer[0];
      const byte1 = buffer[1];
      const opcode = byte0 & 0x0f;
      const masked = (byte1 & 0x80) !== 0;
      let payloadLen = byte1 & 0x7f;
      let offset = 2;

      if (payloadLen === 126) {
        if (buffer.length < 4) return;
        payloadLen = buffer.readUInt16BE(2);
        offset = 4;
      } else if (payloadLen === 127) {
        if (buffer.length < 10) return;
        const bigLen = buffer.readBigUInt64BE(2);
        if (bigLen > BigInt(MAX_FRAME_BYTES)) {
          socket.destroy();
          finish();
          return;
        }
        payloadLen = Number(bigLen);
        offset = 10;
      }

      if (payloadLen > MAX_FRAME_BYTES) {
        socket.destroy();
        finish();
        return;
      }

      const maskOffset = offset;
      if (masked) offset += 4;
      if (buffer.length < offset + payloadLen) return;

      const rawPayload = buffer.subarray(offset, offset + payloadLen);
      let payload;
      if (masked) {
        const maskKey = buffer.subarray(maskOffset, maskOffset + 4);
        payload = Buffer.alloc(payloadLen);
        for (let i = 0; i < payloadLen; i += 1) {
          payload[i] = rawPayload[i] ^ maskKey[i % 4];
        }
      } else {
        payload = rawPayload;
      }

      buffer = buffer.subarray(offset + payloadLen);

      if (opcode === 0x8) {
        // Close frame
        try {
          if (!socket.destroyed && socket.writable) {
            socket.write(encodeWsFrame(Buffer.alloc(0), 0x8));
          }
        } catch {
          // ignore
        }
        socket.end();
        finish();
        return;
      }
      if (opcode === 0x9) {
        // Ping -> Pong
        try {
          if (!socket.destroyed && socket.writable) {
            socket.write(encodeWsFrame(payload, 0xa));
          }
        } catch {
          // ignore
        }
        continue;
      }
      if (opcode === 0x1) {
        onMessage(payload.toString("utf8"));
      }
    }
  });

  socket.on("close", finish);
  socket.on("end", finish);
  socket.on("error", finish);
}

class RelayHub {
  constructor({ metering, audit, forwardTimeoutMs = DEFAULT_FORWARD_TIMEOUT_MS }) {
    this.metering = metering;
    this.audit = audit;
    this.forwardTimeoutMs = forwardTimeoutMs;
    this.nodes = new Map(); // nodeId -> node record
    this.pending = new Map(); // requestId -> { resolve, reject, timer, nodeId, startedAt, url }
    this.totalForwardedRequests = 0;
    this.totalForwardedBytes = 0;
    this.recentActivity = []; // newest first, capped at 100 entries
  }

  recordActivity(entry) {
    this.recentActivity.unshift(entry);
    if (this.recentActivity.length > 100) {
      this.recentActivity.length = 100;
    }
  }

  handleUpgrade(req, socket) {
    const key = req.headers["sec-websocket-key"];
    if (!key) {
      socket.write("HTTP/1.1 400 Bad Request\r\n\r\n");
      socket.destroy();
      return;
    }
    const accept = crypto
      .createHash("sha1")
      .update(`${key}${WS_MAGIC}`)
      .digest("base64");

    socket.write(
      [
        "HTTP/1.1 101 Switching Protocols",
        "Upgrade: websocket",
        "Connection: Upgrade",
        `Sec-WebSocket-Accept: ${accept}`,
        "\r\n",
      ].join("\r\n")
    );

    let boundNodeId = null;

    const cleanupNode = () => {
      if (!boundNodeId) return;
      const existing = this.nodes.get(boundNodeId);
      if (existing && existing.socket === socket) {
        this.nodes.delete(boundNodeId);
      }
      // Reject in-flight requests bound to disconnected node
      for (const [reqId, pending] of this.pending.entries()) {
        if (pending.nodeId === boundNodeId) {
          clearTimeout(pending.timer);
          this.pending.delete(reqId);
          pending.reject(new Error("NODE_DISCONNECTED"));
        }
      }
      boundNodeId = null;
    };

    attachWsDecoder(socket, {
      onMessage: (raw) => {
        let msg;
        try {
          msg = JSON.parse(raw);
        } catch {
          sendJson(socket, { type: "ERROR", code: "INVALID_JSON" });
          return;
        }
        if (msg.type === "REGISTER" || msg.type === "STATUS_UPDATE") {
          const id = String(msg.nodeId || boundNodeId || `node_${crypto.randomBytes(6).toString("hex")}`);
          boundNodeId = id;
          const prev = this.nodes.get(id);
          const node = {
            id,
            opaqueUserKey: msg.userId ? crypto.createHash("sha256").update(String(msg.userId)).digest("hex").slice(0, 12) : "anon_node",
            socket,
            consentActive: msg.consentActive === true,
            sharingEnabled: msg.sharingEnabled === true,
            revoked: msg.revoked === true,
            connectionState: msg.sharingEnabled === true && msg.consentActive === true && msg.revoked !== true ? "ONLINE" : "PAUSED",
            healthStatus: msg.healthStatus || "HEALTHY",
            networkType: String(msg.networkType || "Wi-Fi"),
            region: String(msg.region || "Global"),
            dailyCapBytes: typeof msg.dailyCapBytes === "number" ? msg.dailyCapBytes : 2 * 1024 * 1024 * 1024,
            todayBytes: typeof msg.todayBytes === "number" ? msg.todayBytes : (prev ? prev.todayBytes : 0),
            forwardedRequests: prev ? prev.forwardedRequests : 0,
            lastHeartbeatAt: new Date().toISOString(),
          };
          this.nodes.set(id, node);
          sendJson(socket, {
            type: msg.type === "REGISTER" ? "REGISTERED" : "STATUS_ACK",
            nodeId: id,
            eligible: node.consentActive && node.sharingEnabled && !node.revoked && node.connectionState === "ONLINE",
            allowlist: DEFAULT_ALLOWLIST,
            serverTime: new Date().toISOString(),
          });
          return;
        }

        if (msg.type === "HEARTBEAT") {
          if (boundNodeId && this.nodes.has(boundNodeId)) {
            const node = this.nodes.get(boundNodeId);
            node.lastHeartbeatAt = new Date().toISOString();
            if (typeof msg.todayBytes === "number") node.todayBytes = msg.todayBytes;
            if (typeof msg.sharingEnabled === "boolean") {
              node.sharingEnabled = msg.sharingEnabled;
              node.connectionState = node.sharingEnabled && node.consentActive && !node.revoked ? "ONLINE" : "PAUSED";
            }
            if (typeof msg.consentActive === "boolean") {
              node.consentActive = msg.consentActive;
              if (!node.consentActive) node.connectionState = "PAUSED";
            }
            sendJson(socket, { type: "HEARTBEAT_ACK", serverTime: node.lastHeartbeatAt });
          }
          return;
        }

        if (msg.type === "FORWARD_RESPONSE" && msg.requestId) {
          const entry = this.pending.get(msg.requestId);
          if (!entry) return;
          clearTimeout(entry.timer);
          this.pending.delete(msg.requestId);
          entry.resolve(msg);
        }
      },
      onClose: cleanupNode,
    });
  }

  listPublicNodes() {
    return Array.from(this.nodes.values()).map((n) => ({
      nodeId: n.id,
      connectionState: n.connectionState,
      eligible: n.consentActive && n.sharingEnabled && !n.revoked && n.connectionState === "ONLINE" && n.healthStatus === "HEALTHY",
      networkType: n.networkType,
      region: n.region,
      todayBytes: n.todayBytes,
      remainingCapBytes: Math.max(0, n.dailyCapBytes - n.todayBytes),
      forwardedRequests: n.forwardedRequests,
      lastHeartbeatAt: n.lastHeartbeatAt,
    }));
  }

  listAdminNodes() {
    return Array.from(this.nodes.values()).map((n) => ({
      nodeId: n.id,
      opaqueUserKey: n.opaqueUserKey,
      connectionState: n.connectionState,
      eligible: n.consentActive && n.sharingEnabled && !n.revoked && n.connectionState === "ONLINE" && n.healthStatus === "HEALTHY",
      consentActive: n.consentActive,
      sharingEnabled: n.sharingEnabled,
      revoked: n.revoked,
      networkType: n.networkType,
      region: n.region,
      dailyCapBytes: n.dailyCapBytes,
      todayBytes: n.todayBytes,
      remainingCapBytes: Math.max(0, n.dailyCapBytes - n.todayBytes),
      forwardedRequests: n.forwardedRequests,
      lastHeartbeatAt: n.lastHeartbeatAt,
    }));
  }

  listRecentActivity(limit = 50) {
    return this.recentActivity.slice(0, Math.max(1, Math.min(100, limit)));
  }

  getStats() {
    const publicNodes = this.listPublicNodes();
    const buyers = new Set(this.recentActivity.map((a) => a.buyerOrgId).filter(Boolean));
    return {
      connectedNodes: publicNodes.length,
      eligibleNodes: publicNodes.filter((n) => n.eligible).length,
      totalForwardedRequests: this.totalForwardedRequests,
      totalForwardedBytes: this.totalForwardedBytes,
      activeBuyersSeen: buyers.size,
      defaultAllowlist: DEFAULT_ALLOWLIST,
    };
  }

  async forwardRequest({ targetUrl, method = "GET", organizationId = "sandbox_org", jobId = "proto_job", requiredRegion = null }) {
    const node = selectEligibleNode(Array.from(this.nodes.values()), requiredRegion);
    if (!node) {
      const err = new Error("No online, consented provider node is currently available.");
      err.code = "NO_ELIGIBLE_NODE";
      err.httpStatus = 503;
      throw err;
    }

    const requestId = `req_${crypto.randomUUID()}`;
    const startedAt = Date.now();
    const payload = {
      type: "FORWARD_REQUEST",
      requestId,
      url: targetUrl,
      method,
      maxBytes: 131_072,
    };

    const response = await new Promise((resolve, reject) => {
      const timer = setTimeout(() => {
        this.pending.delete(requestId);
        const timeoutErr = new Error("Provider node timed out executing allowlisted request.");
        timeoutErr.code = "NODE_TIMEOUT";
        timeoutErr.httpStatus = 504;
        reject(timeoutErr);
      }, this.forwardTimeoutMs);

      this.pending.set(requestId, { resolve, reject, timer, nodeId: node.id, startedAt, url: targetUrl });
      const sent = sendJson(node.socket, payload);
      if (!sent) {
        clearTimeout(timer);
        this.pending.delete(requestId);
        const sendErr = new Error("Failed to send frame to provider node.");
        sendErr.code = "NODE_WRITE_FAILED";
        sendErr.httpStatus = 503;
        reject(sendErr);
      }
    });

    const durationMs = Date.now() - startedAt;
    const targetHost = (() => {
      try { return new URL(targetUrl).hostname; } catch { return "unknown"; }
    })();

    if (response.error) {
      this.recordActivity({
        requestId,
        timestamp: new Date().toISOString(),
        buyerOrgId: organizationId,
        jobId,
        providerNodeId: node.id,
        providerOpaqueUserKey: node.opaqueUserKey,
        region: node.region,
        networkType: node.networkType,
        method,
        targetHost,
        statusCode: 0,
        ingressBytes: 0,
        egressBytes: 0,
        totalBytes: 0,
        durationMs,
        outcome: "ERROR",
        error: String(response.error).slice(0, 140),
      });
      const nodeErr = new Error(String(response.error));
      nodeErr.code = "NODE_FORWARD_ERROR";
      nodeErr.httpStatus = 502;
      throw nodeErr;
    }

    const ingressBytes = Math.max(0, Number(response.ingressBytes || Buffer.byteLength(targetUrl, "utf8")));
    const egressBytes = Math.max(0, Number(response.egressBytes || 0));
    const totalBytes = ingressBytes + egressBytes;

    node.todayBytes += totalBytes;
    node.forwardedRequests += 1;
    this.totalForwardedRequests += 1;
    this.totalForwardedBytes += totalBytes;

    this.recordActivity({
      requestId,
      timestamp: new Date().toISOString(),
      buyerOrgId: organizationId,
      jobId,
      providerNodeId: node.id,
      providerOpaqueUserKey: node.opaqueUserKey,
      region: node.region,
      networkType: node.networkType,
      method,
      targetHost,
      statusCode: Number(response.statusCode || 0),
      ingressBytes,
      egressBytes,
      totalBytes,
      durationMs,
      outcome: "OK",
    });

    let ledgerResult = null;
    if (this.metering && totalBytes > 0) {
      ledgerResult = this.metering.recordAndSettleEvent({
        idempotencyKey: requestId,
        userId: node.opaqueUserKey,
        deviceId: node.id,
        organizationId,
        jobId,
        ingressBytes,
        egressBytes,
      });
    }

    if (this.audit) {
      this.audit.record({
        actorUserId: organizationId,
        actorRole: "BUSINESS_API",
        action: "RELAY_FORWARD_COMPLETED",
        targetType: "provider_node",
        targetId: node.id,
        reason: `${method} ${targetHost} (${totalBytes} bytes)`,
      });
    }

    return {
      requestId,
      buyerOrgId: organizationId,
      proxiedViaNodeId: node.id,
      region: node.region,
      networkType: node.networkType,
      targetUrl,
      statusCode: Number(response.statusCode || 0),
      ingressBytes,
      egressBytes,
      totalBytes,
      durationMs,
      bodyPreview: String(response.bodyPreview || "").slice(0, 1200),
      settled: ledgerResult && !ledgerResult.duplicate ? true : false,
      walletSummary: this.metering ? this.metering.reconcileUserWallet(node.opaqueUserKey) : null,
    };
  }
}

module.exports = {
  RelayHub,
  encodeWsFrame,
  DEFAULT_ALLOWLIST,
};
