"use strict";

const APPROVED_USE_CASES = new Set([
  "MARKET_RESEARCH",
  "PRICE_COMPARISON",
  "AD_VERIFICATION",
  "PUBLIC_DATA_COLLECTION",
  "REGIONAL_QA",
]);

const ALLOWED_METHODS = new Set(["GET", "HEAD"]);

const BLOCKED_HOST_PATTERNS = [
  /^localhost$/i,
  /^127\./,
  /^10\./,
  /^192\.168\./,
  /^172\.(1[6-9]|2\d|3[0-1])\./,
  /\.internal$/i,
  /\.local$/i,
];

function evaluateJobRequest({ organization, job, targetUrl, method = "GET" }) {
  if (!organization || organization.verificationStatus !== "VERIFIED") {
    return {
      allowed: false,
      code: "ORG_UNVERIFIED",
      reason: "Business verification must be VERIFIED before live network access.",
    };
  }
  if (!job || job.status !== "ACTIVE") {
    return {
      allowed: false,
      code: "JOB_INACTIVE",
      reason: "Job must be ACTIVE.",
    };
  }
  if (!APPROVED_USE_CASES.has(job.useCase)) {
    return {
      allowed: false,
      code: "USE_CASE_PROHIBITED",
      reason: "Use case is not in the approved business policy list.",
    };
  }
  const upperMethod = String(method).toUpperCase();
  if (!ALLOWED_METHODS.has(upperMethod)) {
    return {
      allowed: false,
      code: "METHOD_BLOCKED",
      reason: `HTTP method ${upperMethod} is prohibited by policy.`,
    };
  }

  let parsed;
  try {
    parsed = new URL(targetUrl);
  } catch {
    return { allowed: false, code: "INVALID_TARGET_URL", reason: "Malformed target URL." };
  }

  if (parsed.protocol !== "https:") {
    return {
      allowed: false,
      code: "INSECURE_PROTOCOL",
      reason: "Only HTTPS targets are permitted.",
    };
  }

  const host = parsed.hostname.toLowerCase();
  if (BLOCKED_HOST_PATTERNS.some((re) => re.test(host))) {
    return {
      allowed: false,
      code: "SSRF_PRIVATE_HOST_BLOCKED",
      reason: "Private, loopback, and internal network hosts are prohibited.",
    };
  }

  const allowedDomains = Array.isArray(job.allowedDomains)
    ? job.allowedDomains.map((d) => d.toLowerCase())
    : [];
  const matchesAllowlist = allowedDomains.some(
    (allowed) => host === allowed || host.endsWith(`.${allowed}`)
  );
  if (!matchesAllowlist) {
    return {
      allowed: false,
      code: "DOMAIN_NOT_ALLOWLISTED",
      reason: `Target host ${host} is not in job's approved domain allowlist.`,
    };
  }

  return { allowed: true, code: "APPROVED", host };
}

module.exports = {
  APPROVED_USE_CASES,
  ALLOWED_METHODS,
  evaluateJobRequest,
};
