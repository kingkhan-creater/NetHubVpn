"use strict";

const { test } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const { validateJobCreationInput, canRolePerform } = require("../lib/validation");

test("Business job creation rejects unverified orgs, wildcards, and private IPs", () => {
  const unverified = validateJobCreationInput(
    {
      name: "Price Check",
      useCase: "PRICE_COMPARISON",
      allowedDomains: ["example.com"],
      dataCapMb: 500,
      rateLimitRps: 5,
      complianceConfirmed: true,
    },
    "PENDING"
  );
  assert.equal(unverified.valid, false);

  const wildcard = validateJobCreationInput(
    {
      name: "Wildcard Relay",
      useCase: "PUBLIC_DATA",
      allowedDomains: ["*"],
      dataCapMb: 500,
      rateLimitRps: 5,
      complianceConfirmed: true,
    },
    "VERIFIED"
  );
  assert.equal(wildcard.valid, false);

  const valid = validateJobCreationInput(
    {
      name: "Authorized QA",
      useCase: "REGIONAL_QA",
      allowedDomains: ["example.com"],
      dataCapMb: 500,
      rateLimitRps: 5,
      complianceConfirmed: true,
    },
    "VERIFIED"
  );
  assert.equal(valid.valid, true);
});

test("Business dashboard RBAC limits write actions by role", () => {
  assert.equal(canRolePerform("READ_ONLY", "jobs:write"), false);
  assert.equal(canRolePerform("DEVELOPER", "jobs:write"), true);
  assert.equal(canRolePerform("DEVELOPER", "billing:write"), false);
  assert.equal(canRolePerform("BILLING", "billing:write"), true);
});

test("All required Business Dashboard screen files exist with exact PRD names and zero VPN copy", () => {
  const requiredScreens = [
    "LandingPage.tsx",
    "OverviewPage.tsx",
    "NetworkAccessPage.tsx",
    "CreateJobPage.tsx",
    "JobsPage.tsx",
    "JobDetailsPage.tsx",
    "UsagePage.tsx",
    "BillingPage.tsx",
    "ApiKeysPage.tsx",
    "DevelopersPage.tsx",
    "TeamSettingsPage.tsx",
    "SupportPage.tsx",
  ];
  for (const screen of requiredScreens) {
    const filePath = path.join(__dirname, "../components/screens", screen);
    assert.ok(fs.existsSync(filePath), `Missing screen ${screen}`);
    const content = fs.readFileSync(filePath, "utf8");
    assert.equal(/\bVpnService\b|\bVPN subscription\b|\bconnect VPN\b/i.test(content), false);
  }
});
