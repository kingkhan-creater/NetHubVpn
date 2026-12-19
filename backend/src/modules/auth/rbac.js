"use strict";

const crypto = require("crypto");

const ROLE_PERMISSIONS = {
  PROVIDER: new Set(["provider:self:read", "provider:self:write"]),
  READ_ONLY: new Set(["org:read", "jobs:read", "usage:read"]),
  DEVELOPER: new Set(["org:read", "jobs:read", "jobs:write", "usage:read", "apikeys:read", "apikeys:write", "webhooks:write"]),
  BILLING: new Set(["org:read", "usage:read", "billing:read", "billing:write"]),
  BUSINESS_ADMIN: new Set(["org:read", "org:write", "jobs:read", "jobs:write", "usage:read", "billing:read", "apikeys:write"]),
  OWNER: new Set(["*"]),
  SUPPORT: new Set(["support:read", "support:write", "abuse:read"]),
  ADMIN: new Set(["admin:*"]),
};

function hasPermission(role, permission) {
  const perms = ROLE_PERMISSIONS[role];
  if (!perms) return false;
  if (perms.has("*") || perms.has("admin:*")) return true;
  return perms.has(permission);
}

function hashApiKey(rawKey) {
  return crypto.createHash("sha256").update(String(rawKey)).digest("hex");
}

function signWebhookPayload(secret, timestampSec, payloadString) {
  const data = `${timestampSec}.${payloadString}`;
  return crypto.createHmac("sha256", secret).update(data).digest("hex");
}

function verifyWebhookSignature(secret, timestampSec, payloadString, signatureHex, nowSec = Math.floor(Date.now() / 1000)) {
  if (Math.abs(nowSec - Number(timestampSec)) > 300) {
    return false; // Replay window exceeded (5 min)
  }
  const expected = signWebhookPayload(secret, timestampSec, payloadString);
  const a = Buffer.from(expected, "hex");
  const b = Buffer.from(String(signatureHex), "hex");
  if (a.length !== b.length) return false;
  return crypto.timingSafeEqual(a, b);
}

class AuditLogger {
  constructor() {
    this.entries = [];
  }

  record({ actorUserId, actorRole, action, targetType, targetId, reason }) {
    const entry = {
      id: crypto.randomUUID(),
      actorUserId,
      actorRole,
      action,
      targetType,
      targetId,
      reason: reason || null,
      createdAt: new Date().toISOString(),
    };
    this.entries.push(entry);
    return entry;
  }
}

module.exports = {
  hasPermission,
  hashApiKey,
  signWebhookPayload,
  verifyWebhookSignature,
  AuditLogger,
};
