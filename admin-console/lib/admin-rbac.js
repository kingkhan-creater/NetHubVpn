"use strict";

const HIGH_IMPACT_ACTIONS = new Set([
  "APPROVE_PAYOUT",
  "UPDATE_PRICING_CONFIG",
  "UPDATE_POLICY_CONFIG",
  "SUSPEND_PROVIDER",
  "SUSPEND_BUSINESS",
  "MANUAL_LEDGER_ADJUSTMENT",
]);

const ROLE_SCOPES = {
  ADMIN: new Set([
    "overview:read",
    "providers:read",
    "providers:moderate",
    "businesses:read",
    "businesses:verify",
    "abuse:manage",
    "payouts:review",
    "ledger:read",
    "pricing:propose",
    "policy:propose",
    "health:read",
    "audit:read",
    "support:manage",
  ]),
  SUPPORT: new Set([
    "overview:read",
    "providers:read",
    "businesses:read",
    "abuse:read",
    "support:manage",
    "audit:read",
  ]),
};

function authorizeAdminAction(role, scope) {
  const allowed = ROLE_SCOPES[role];
  if (!allowed) return false;
  return allowed.has(scope);
}

function verifyTwoPersonApproval({ action, proposerId, approverId, reason }) {
  if (!HIGH_IMPACT_ACTIONS.has(action)) {
    return { approved: true };
  }
  if (!proposerId || !approverId || proposerId === approverId) {
    return {
      approved: false,
      error: "Two-person approval required: approverId must be distinct from proposerId.",
    };
  }
  if (!reason || String(reason).trim().length < 8) {
    return {
      approved: false,
      error: "Mandatory audit reason (min 8 chars) required for high-impact admin actions.",
    };
  }
  return { approved: true };
}

module.exports = {
  HIGH_IMPACT_ACTIONS,
  authorizeAdminAction,
  verifyTwoPersonApproval,
};
