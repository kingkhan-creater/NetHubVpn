"use strict";

const { test } = require("node:test");
const assert = require("node:assert/strict");
const { evaluateJobRequest } = require("../src/modules/policy/policy-engine");
const { selectEligibleNode } = require("../src/modules/scheduler/node-scheduler");
const { MeteringLedgerService } = require("../src/modules/metering/metering-ledger.service");
const { transitionPayoutStatus } = require("../src/modules/payouts/payout-state-machine");
const { hasPermission, signWebhookPayload, verifyWebhookSignature, AuditLogger } = require("../src/modules/auth/rbac");

test("Unverified business customer is blocked by policy engine", () => {
  const res = evaluateJobRequest({
    organization: { verificationStatus: "PENDING" },
    job: { status: "ACTIVE", useCase: "MARKET_RESEARCH", allowedDomains: ["example.com"] },
    targetUrl: "https://example.com/pricing",
    method: "GET",
  });
  assert.equal(res.allowed, false);
  assert.equal(res.code, "ORG_UNVERIFIED");
});

test("Verified business approved job passes allowlist and blocks SSRF/non-allowlisted hosts", () => {
  const ok = evaluateJobRequest({
    organization: { verificationStatus: "VERIFIED" },
    job: { status: "ACTIVE", useCase: "PRICE_COMPARISON", allowedDomains: ["example.com"] },
    targetUrl: "https://www.example.com/items",
    method: "GET",
  });
  assert.equal(ok.allowed, true);

  const ssrf = evaluateJobRequest({
    organization: { verificationStatus: "VERIFIED" },
    job: { status: "ACTIVE", useCase: "PRICE_COMPARISON", allowedDomains: ["127.0.0.1"] },
    targetUrl: "https://127.0.0.1/admin",
    method: "GET",
  });
  assert.equal(ssrf.allowed, false);
  assert.equal(ssrf.code, "SSRF_PRIVATE_HOST_BLOCKED");
});

test("Scheduler rejects nodes with sharing OFF or revoked consent", () => {
  const nodes = [
    { id: "n1", consentActive: false, sharingEnabled: true, connectionState: "ONLINE", healthStatus: "HEALTHY", revoked: false },
    { id: "n2", consentActive: true, sharingEnabled: false, connectionState: "ONLINE", healthStatus: "HEALTHY", revoked: false },
    { id: "n3", consentActive: true, sharingEnabled: true, connectionState: "ONLINE", healthStatus: "HEALTHY", revoked: false, todayBytes: 500, dailyCapBytes: 10000 },
  ];
  const selected = selectEligibleNode(nodes);
  assert.equal(selected.id, "n3");

  // Stopping sharing immediately makes node ineligible
  nodes[2].sharingEnabled = false;
  assert.equal(selectEligibleNode(nodes), null);
});

test("Metering and append-only ledger are idempotent and keep credits & cash separate", () => {
  const ledger = new MeteringLedgerService();
  ledger.setOrgBalance("org_1", 10000);

  const first = ledger.recordAndSettleEvent({
    idempotencyKey: "evt_001",
    userId: "prov_1",
    deviceId: "dev_1",
    organizationId: "org_1",
    jobId: "job_1",
    ingressBytes: 500_000_000,
    egressBytes: 573_741_824,
  });
  assert.equal(first.duplicate, false);

  // Duplicate retry must be ignored
  const dup = ledger.recordAndSettleEvent({
    idempotencyKey: "evt_001",
    userId: "prov_1",
    deviceId: "dev_1",
    organizationId: "org_1",
    jobId: "job_1",
    ingressBytes: 500_000_000,
    egressBytes: 573_741_824,
  });
  assert.equal(dup.duplicate, true);

  const rec = ledger.reconcileUserWallet("prov_1");
  assert.equal(rec.balanced, true);
  assert.ok(rec.expectedCredits > 0);
  assert.ok(rec.expectedCash > 0);
});

test("Payout state machine enforces admin role and prevents terminal reversals", () => {
  assert.equal(transitionPayoutStatus("PENDING_REVIEW", "PAID", "PROVIDER").ok, false);
  assert.equal(transitionPayoutStatus("PENDING_REVIEW", "APPROVED", "ADMIN").ok, true);
  assert.equal(transitionPayoutStatus("APPROVED", "PAID", "ADMIN").ok, true);
  assert.equal(transitionPayoutStatus("PAID", "REJECTED", "ADMIN").ok, false);
});

test("RBAC, HMAC webhook replay protection, and audit logs work", () => {
  assert.equal(hasPermission("READ_ONLY", "jobs:write"), false);
  assert.equal(hasPermission("DEVELOPER", "jobs:write"), true);

  const ts = 1700000000;
  const sig = signWebhookPayload("wh_secret", ts, '{"event":"job.completed"}');
  assert.equal(verifyWebhookSignature("wh_secret", ts, '{"event":"job.completed"}', sig, ts + 60), true);
  assert.equal(verifyWebhookSignature("wh_secret", ts, '{"event":"job.completed"}', sig, ts + 999), false);

  const audit = new AuditLogger();
  const entry = audit.record({ actorUserId: "adm_1", actorRole: "ADMIN", action: "SUSPEND_ORG", targetType: "organization", targetId: "org_9", reason: "Abuse detected" });
  assert.equal(entry.action, "SUSPEND_ORG");
});
