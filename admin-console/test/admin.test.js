"use strict";

const { test } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const { authorizeAdminAction, verifyTwoPersonApproval } = require("../lib/admin-rbac");

test("Admin RBAC restricts SUPPORT role from high-impact mutations", () => {
  assert.equal(authorizeAdminAction("SUPPORT", "support:manage"), true);
  assert.equal(authorizeAdminAction("SUPPORT", "payouts:review"), false);
  assert.equal(authorizeAdminAction("SUPPORT", "providers:moderate"), false);
  assert.equal(authorizeAdminAction("UNKNOWN_BYPASS", "overview:read"), false);
});

test("High-impact admin actions require distinct second approver and audit reason", () => {
  const selfApprove = verifyTwoPersonApproval({
    action: "APPROVE_PAYOUT",
    proposerId: "admin_1",
    approverId: "admin_1",
    reason: "Manual payout verification complete",
  });
  assert.equal(selfApprove.approved, false);

  const shortReason = verifyTwoPersonApproval({
    action: "APPROVE_PAYOUT",
    proposerId: "admin_1",
    approverId: "admin_2",
    reason: "ok",
  });
  assert.equal(shortReason.approved, false);

  const valid = verifyTwoPersonApproval({
    action: "APPROVE_PAYOUT",
    proposerId: "admin_1",
    approverId: "admin_2",
    reason: "Verified ledger reconciliation batch #42",
  });
  assert.equal(valid.approved, true);
});

test("All 13 PRD Admin Console screen files exist", () => {
  const screens = [
    "AdminOverviewPage.tsx",
    "ProvidersPage.tsx",
    "ProviderDetailsPage.tsx",
    "BusinessesPage.tsx",
    "BusinessDetailsPage.tsx",
    "AbuseCasesPage.tsx",
    "PayoutsPage.tsx",
    "LedgerPage.tsx",
    "PricingConfigPage.tsx",
    "SystemHealthPage.tsx",
    "AuditLogsPage.tsx",
    "SupportAdminPage.tsx",
    "PolicyConfigPage.tsx",
  ];
  for (const screen of screens) {
    assert.ok(fs.existsSync(path.join(__dirname, "../components/screens", screen)), `Missing ${screen}`);
  }
});
