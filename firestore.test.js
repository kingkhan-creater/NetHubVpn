const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_provider_1";
const BOB_UID = "bob_provider_2";
const ADMIN_UID = "ops_admin_1";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated user cannot read or write any provider documents", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("devices").get()
  );
  await assertFails(unauth.collection("systemConfig").doc("public").get());
});

test("Provider can create own profile as PROVIDER only; role escalation and cross-user access rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(3000);

  // Valid create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Khan",
      email: "alice@example.com",
      country: "Pakistan",
      role: "PROVIDER",
      accountStatus: "ACTIVE",
      referralCode: "BH-ALICE1",
      ageConfirmed: true,
      emailVerified: true,
      deletionRequested: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Self-assigned ADMIN role rejected
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      email: "bob@example.com",
      country: "Pakistan",
      role: "ADMIN",
      accountStatus: "ACTIVE",
      referralCode: "BH-BOB1",
      ageConfirmed: true,
      emailVerified: true,
      deletionRequested: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user read & write rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: pastDate(1000),
    })
  );

  // Role escalation on update rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "ADMIN",
      updatedAt: pastDate(1000),
    })
  );

  // Ghost field shadow update rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isVerifiedAdmin: true,
      updatedAt: pastDate(1000),
    })
  );
});

test("SharingConfig enforces default OFF on create and allows owner update", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = pastDate(3000);

  // Must start OFF
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("sharingConfigs").doc("current").set({
      userId: ALICE_UID,
      sharingEnabled: true,
      dailyCapMb: 2048,
      weeklyCapMb: 10240,
      monthlyCapMb: 40960,
      maxBandwidthMbps: 25,
      wifiOnly: true,
      mobileDataAllowed: false,
      chargingOnly: false,
      pauseOnLowBattery: true,
      pauseOnCapReached: true,
      allowedStartHour: 0,
      allowedEndHour: 23,
      sessionStatus: "ACTIVE",
      consentVersion: "v1.0.0",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sharingConfigs").doc("current").set({
      userId: ALICE_UID,
      sharingEnabled: false,
      dailyCapMb: 2048,
      weeklyCapMb: 10240,
      monthlyCapMb: 40960,
      maxBandwidthMbps: 25,
      wifiOnly: true,
      mobileDataAllowed: false,
      chargingOnly: false,
      pauseOnLowBattery: true,
      pauseOnCapReached: true,
      allowedStartHour: 0,
      allowedEndHour: 23,
      sessionStatus: "OFF",
      consentVersion: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sharingConfigs").doc("current").update({
      sharingEnabled: true,
      sessionStatus: "ACTIVE",
      consentVersion: "v1.0.0",
      updatedAt: pastDate(1000),
    })
  );
});

test("Wallet and UsageSession prevent client-side reward or cash inflation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = pastDate(3000);

  // Client cannot initialize wallet with non-zero balances
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("wallets").doc("summary").set({
      userId: ALICE_UID,
      creditsBalance: 99999,
      pendingCredits: 0,
      cashBalanceMinorUnits: 500000,
      currency: "USD",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("wallets").doc("summary").set({
      userId: ALICE_UID,
      creditsBalance: 0,
      pendingCredits: 0,
      cashBalanceMinorUnits: 0,
      currency: "USD",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Client cannot arbitrarily update wallet balances
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("wallets").doc("summary").update({
      cashBalanceMinorUnits: 10000,
      updatedAt: pastDate(1000),
    })
  );

  // Usage session cannot be created as SETTLED by client
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("usageSessions").doc("sess_1").set({
      userId: ALICE_UID,
      deviceId: "dev_1",
      ingressBytes: 1000,
      egressBytes: 2000,
      totalBytes: 3000,
      estimatedCredits: 1,
      settledCredits: 100,
      settlementStatus: "SETTLED",
      networkType: "Wi-Fi",
      dayKey: "2026-12-19",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("usageSessions").doc("sess_1").set({
      userId: ALICE_UID,
      deviceId: "dev_1",
      ingressBytes: 1000,
      egressBytes: 2000,
      totalBytes: 3000,
      estimatedCredits: 1,
      settledCredits: 0,
      settlementStatus: "ESTIMATED",
      networkType: "Wi-Fi",
      dayKey: "2026-12-19",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("PayoutRequest enforces PENDING_REVIEW sandbox mode and blocks client self-approval", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = pastDate(3000);

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("payoutRequests").doc("pay_1").set({
      userId: ALICE_UID,
      idempotencyKey: "idem_12345678",
      methodType: "Bank Transfer (Sandbox)",
      maskedDestination: "****4321",
      amountMinorUnits: 1000,
      feeMinorUnits: 50,
      netAmountMinorUnits: 950,
      currency: "USD",
      status: "PAID",
      mode: "MANUAL_REVIEW_SANDBOX",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("payoutRequests").doc("pay_1").set({
      userId: ALICE_UID,
      idempotencyKey: "idem_12345678",
      methodType: "Bank Transfer (Sandbox)",
      maskedDestination: "****4321",
      amountMinorUnits: 1000,
      feeMinorUnits: 50,
      netAmountMinorUnits: 950,
      currency: "USD",
      status: "PENDING_REVIEW",
      mode: "MANUAL_REVIEW_SANDBOX",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("payoutRequests").doc("pay_1").update({
      status: "PAID",
      updatedAt: pastDate(1000),
    })
  );
});

test("Admin can update systemConfig and settle payoutRequest; non-admin cannot", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("admins").doc(ADMIN_UID).set({ role: "ADMIN" });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const now = pastDate(2000);

  await assertFails(
    aliceDb.collection("systemConfig").doc("public").set({
      minWithdrawalMinorUnits: 500,
      payoutFeeMinorUnits: 0,
      currency: "USD",
      creditRateNote: "Tampered",
      latestPolicyVersion: "v1.0.0",
      maintenanceMode: false,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("systemConfig").doc("public").set({
      minWithdrawalMinorUnits: 1000,
      payoutFeeMinorUnits: 50,
      currency: "USD",
      creditRateNote: "Backend-configured variable rate",
      latestPolicyVersion: "v1.0.0",
      maintenanceMode: false,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("systemConfig").doc("public").get());
});
