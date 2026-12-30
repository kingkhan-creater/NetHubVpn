"use strict";

const https = require("https");
const crypto = require("crypto");

const DEFAULT_ADMIN_EMAIL = "king.khan648k@gmail.com";
const DEFAULT_GOOGLE_CLIENT_ID = "176297897882-lc1499tncf5g2o0ij939j5g713tdoh1p.apps.googleusercontent.com";
const ALLOWED_ISSUERS = new Set(["https://accounts.google.com", "accounts.google.com"]);
const TOKEN_CACHE_TTL_MS = 60_000;

function fetchGoogleTokenInfo(idToken, timeoutMs = 8000) {
  return new Promise((resolve, reject) => {
    const url = `https://oauth2.googleapis.com/tokeninfo?id_token=${encodeURIComponent(idToken)}`;
    const req = https.get(url, { timeout: timeoutMs }, (res) => {
      let body = "";
      res.on("data", (chunk) => {
        body += chunk;
        if (body.length > 65_536) {
          req.destroy(new Error("TOKENINFO_RESPONSE_TOO_LARGE"));
        }
      });
      res.on("end", () => {
        if (res.statusCode !== 200) {
          resolve(null);
          return;
        }
        try {
          resolve(JSON.parse(body));
        } catch {
          resolve(null);
        }
      });
    });
    req.on("timeout", () => req.destroy(new Error("TOKENINFO_TIMEOUT")));
    req.on("error", reject);
  });
}

function safeTokenEquals(provided, expected) {
  if (!provided || !expected) return false;
  const a = crypto.createHash("sha256").update(String(provided)).digest();
  const b = crypto.createHash("sha256").update(String(expected)).digest();
  return crypto.timingSafeEqual(a, b);
}

function createAdminAuthVerifier({
  adminEmail = process.env.ADMIN_EMAIL || DEFAULT_ADMIN_EMAIL,
  googleClientId = process.env.GOOGLE_OAUTH_CLIENT_ID || DEFAULT_GOOGLE_CLIENT_ID,
  adminToken = process.env.ADMIN_TOKEN || "",
  tokenInfoFetcher = fetchGoogleTokenInfo,
} = {}) {
  const normalizedAdminEmail = String(adminEmail || DEFAULT_ADMIN_EMAIL).trim().toLowerCase();
  const expectedClientId = String(googleClientId || DEFAULT_GOOGLE_CLIENT_ID).trim();
  const configuredToken = String(adminToken || "").trim();
  const cache = new Map(); // sha256(token) -> { email, expSec, cachedUntilMs }

  function looksLikeJwt(value) {
    return typeof value === "string" && value.split(".").length === 3 && value.length > 40;
  }

  async function verifyAdminRequest(req) {
    const xAdminToken = typeof req.headers["x-admin-token"] === "string"
      ? req.headers["x-admin-token"].trim()
      : "";
    const authHeader = typeof req.headers.authorization === "string"
      ? req.headers.authorization.trim()
      : "";
    const bearer = authHeader.toLowerCase().startsWith("bearer ")
      ? authHeader.slice(7).trim()
      : "";

    // 1) Optional ADMIN_TOKEN header fallback (for curl/automation)
    if (configuredToken) {
      if (xAdminToken && safeTokenEquals(xAdminToken, configuredToken)) {
        return { ok: true, method: "ADMIN_TOKEN", email: normalizedAdminEmail };
      }
      if (bearer && !looksLikeJwt(bearer) && safeTokenEquals(bearer, configuredToken)) {
        return { ok: true, method: "ADMIN_TOKEN", email: normalizedAdminEmail };
      }
    }

    // 2) Google Sign-In ID Token verification (strictly locked to normalizedAdminEmail)
    const idToken = bearer && looksLikeJwt(bearer) ? bearer : "";
    if (!idToken) {
      return {
        ok: false,
        status: 401,
        error: "UNAUTHORIZED",
        message: "Sign in with the authorized Google admin account.",
      };
    }

    const tokenHash = crypto.createHash("sha256").update(idToken).digest("hex");
    const nowMs = Date.now();
    const nowSec = Math.floor(nowMs / 1000);
    const cached = cache.get(tokenHash);
    if (cached && cached.cachedUntilMs > nowMs && cached.expSec > nowSec) {
      return { ok: true, method: "GOOGLE_ID_TOKEN", email: cached.email };
    }

    let info;
    try {
      info = await tokenInfoFetcher(idToken);
    } catch {
      return {
        ok: false,
        status: 503,
        error: "GOOGLE_VERIFY_UNAVAILABLE",
        message: "Unable to verify Google Sign-In token right now.",
      };
    }

    if (!info || typeof info !== "object") {
      return {
        ok: false,
        status: 401,
        error: "INVALID_GOOGLE_TOKEN",
        message: "Google Sign-In session is invalid or expired.",
      };
    }

    const aud = String(info.aud || "");
    const iss = String(info.iss || "");
    const expSec = Number(info.exp || 0);
    const emailVerified = info.email_verified === true || String(info.email_verified).toLowerCase() === "true";
    const email = String(info.email || "").trim().toLowerCase();

    if (aud !== expectedClientId || !ALLOWED_ISSUERS.has(iss) || !(expSec > nowSec)) {
      return {
        ok: false,
        status: 401,
        error: "INVALID_GOOGLE_TOKEN",
        message: "Google token audience, issuer, or expiry check failed.",
      };
    }

    if (!emailVerified || email !== normalizedAdminEmail) {
      return {
        ok: false,
        status: 403,
        error: "FORBIDDEN_ADMIN_EMAIL",
        message: `Access denied. Only ${normalizedAdminEmail} can open this Admin Panel.`,
      };
    }

    // Evict expired cache entries occasionally
    if (cache.size > 100) {
      for (const [k, v] of cache.entries()) {
        if (v.cachedUntilMs <= nowMs || v.expSec <= nowSec) cache.delete(k);
      }
    }
    cache.set(tokenHash, {
      email,
      expSec,
      cachedUntilMs: Math.min(nowMs + TOKEN_CACHE_TTL_MS, expSec * 1000),
    });

    return { ok: true, method: "GOOGLE_ID_TOKEN", email };
  }

  return {
    adminEmail: normalizedAdminEmail,
    googleClientId: expectedClientId,
    tokenFallbackConfigured: Boolean(configuredToken),
    verifyAdminRequest,
  };
}

module.exports = {
  createAdminAuthVerifier,
  DEFAULT_ADMIN_EMAIL,
  DEFAULT_GOOGLE_CLIENT_ID,
};
