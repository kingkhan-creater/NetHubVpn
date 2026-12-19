"use strict";

const VALID_TRANSITIONS = {
  PENDING_REVIEW: new Set(["APPROVED", "REJECTED", "FAILED"]),
  APPROVED: new Set(["PAID", "FAILED", "REJECTED"]),
  PAID: new Set(),
  REJECTED: new Set(),
  FAILED: new Set(),
};

function transitionPayoutStatus(currentStatus, nextStatus, actorRole) {
  if (actorRole !== "ADMIN" && actorRole !== "FINANCE_OPS") {
    return { ok: false, error: "FORBIDDEN_ROLE" };
  }
  const allowed = VALID_TRANSITIONS[currentStatus];
  if (!allowed || !allowed.has(nextStatus)) {
    return {
      ok: false,
      error: `INVALID_STATE_TRANSITION: ${currentStatus} -> ${nextStatus}`,
    };
  }
  return { ok: true, status: nextStatus };
}

module.exports = { transitionPayoutStatus, VALID_TRANSITIONS };
