"use strict";

const APPROVED_USE_CASES = new Set([
  "MARKET_RESEARCH",
  "PRICE_COMPARISON",
  "AD_VERIFICATION",
  "PUBLIC_DATA",
  "REGIONAL_QA",
]);

const ROLE_CAN_WRITE_JOBS = new Set(["OWNER", "ADMIN", "DEVELOPER"]);
const ROLE_CAN_MANAGE_BILLING = new Set(["OWNER", "ADMIN", "BILLING"]);
const ROLE_CAN_MANAGE_KEYS = new Set(["OWNER", "ADMIN", "DEVELOPER"]);

function validateJobCreationInput(input, orgVerificationStatus) {
  const errors = [];
  if (orgVerificationStatus !== "VERIFIED") {
    errors.push("Organization must complete business verification before activating live jobs.");
  }
  if (!input.name || String(input.name).trim().length < 3) {
    errors.push("Job name must be at least 3 characters.");
  }
  if (!APPROVED_USE_CASES.has(input.useCase)) {
    errors.push("Approved use-case selection is required.");
  }
  const domains = Array.isArray(input.allowedDomains)
    ? input.allowedDomains.map((d) => String(d).trim().toLowerCase()).filter(Boolean)
    : [];
  if (domains.length === 0) {
    errors.push("At least one explicit target domain is required (wildcards/unrestricted relay not permitted).");
  }
  for (const domain of domains) {
    if (domain === "*" || domain.includes("127.0.0.1") || domain.includes("localhost") || domain.startsWith("10.") || domain.startsWith("192.168.")) {
      errors.push(`Disallowed or private target domain blocked by policy: ${domain}`);
    }
  }
  if (!input.complianceConfirmed) {
    errors.push("Acceptable Use Policy compliance confirmation is mandatory.");
  }
  if (Number(input.dataCapMb) <= 0 || Number(input.rateLimitRps) <= 0) {
    errors.push("Positive data cap and rate limit are required.");
  }
  return { valid: errors.length === 0, errors };
}

function canRolePerform(role, action) {
  if (action === "jobs:write") return ROLE_CAN_WRITE_JOBS.has(role);
  if (action === "billing:write") return ROLE_CAN_MANAGE_BILLING.has(role);
  if (action === "apikeys:write") return ROLE_CAN_MANAGE_KEYS.has(role);
  return role === "OWNER" || role === "ADMIN" || role === "READ_ONLY" || role === "DEVELOPER" || role === "BILLING";
}

module.exports = {
  APPROVED_USE_CASES,
  validateJobCreationInput,
  canRolePerform,
};
