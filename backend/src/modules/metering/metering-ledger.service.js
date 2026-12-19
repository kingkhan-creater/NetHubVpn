"use strict";

class MeteringLedgerService {
  constructor() {
    this.processedEventKeys = new Set();
    this.meteringEvents = [];
    this.ledgerEntries = [];
    this.wallets = new Map(); // userId -> { creditsBalance, cashBalanceMinorUnits }
    this.orgBalances = new Map(); // orgId -> balanceMinorUnits
  }

  ensureWallet(userId) {
    if (!this.wallets.has(userId)) {
      this.wallets.set(userId, { creditsBalance: 0, cashBalanceMinorUnits: 0 });
    }
    return this.wallets.get(userId);
  }

  setOrgBalance(orgId, minorUnits) {
    this.orgBalances.set(orgId, minorUnits);
  }

  recordAndSettleEvent({
    idempotencyKey,
    userId,
    deviceId,
    organizationId,
    jobId,
    ingressBytes,
    egressBytes,
    creditsPerGb = 100,
    customerMinorPerGb = 500,
    providerCashShareRatio = 0.4,
  }) {
    if (!idempotencyKey) throw new Error("idempotencyKey is required");
    if (this.processedEventKeys.has(idempotencyKey)) {
      return { duplicate: true, event: null };
    }
    if (ingressBytes < 0 || egressBytes < 0) {
      throw new Error("Byte counts must be non-negative");
    }

    const totalBytes = ingressBytes + egressBytes;
    const gbFraction = totalBytes / (1024 * 1024 * 1024);
    const customerDebitMinor = Math.max(1, Math.round(gbFraction * customerMinorPerGb));
    const providerCashMinor = Math.floor(customerDebitMinor * providerCashShareRatio);
    const providerCredits = Math.max(1, Math.round(gbFraction * creditsPerGb));

    const currentOrgBal = this.orgBalances.get(organizationId) || 0;
    if (currentOrgBal < customerDebitMinor) {
      throw new Error("INSUFFICIENT_CUSTOMER_BALANCE");
    }

    this.processedEventKeys.add(idempotencyKey);
    const event = {
      idempotencyKey,
      userId,
      deviceId,
      organizationId,
      jobId,
      ingressBytes,
      egressBytes,
      totalBytes,
      customerDebitMinor,
      providerCashMinor,
      providerCredits,
      settledAt: new Date().toISOString(),
    };
    this.meteringEvents.push(event);

    // Debit business customer balance
    this.orgBalances.set(organizationId, currentOrgBal - customerDebitMinor);

    // Append-only provider wallet credits (separate credits & cash!)
    const wallet = this.ensureWallet(userId);
    wallet.creditsBalance += providerCredits;
    wallet.cashBalanceMinorUnits += providerCashMinor;

    this.ledgerEntries.push(
      {
        idempotencyKey: `${idempotencyKey}:credits`,
        userId,
        entryType: "CREDIT_REWARD",
        assetType: "CREDITS",
        amountUnits: providerCredits,
        status: "SETTLED",
        referenceId: jobId,
      },
      {
        idempotencyKey: `${idempotencyKey}:cash`,
        userId,
        entryType: "CASH_SETTLEMENT",
        assetType: "CASH",
        amountUnits: providerCashMinor,
        status: "SETTLED",
        referenceId: jobId,
      }
    );

    return { duplicate: false, event };
  }

  reconcileUserWallet(userId) {
    const entries = this.ledgerEntries.filter((e) => e.userId === userId && e.status === "SETTLED");
    const expectedCredits = entries
      .filter((e) => e.assetType === "CREDITS")
      .reduce((acc, e) => acc + e.amountUnits, 0);
    const expectedCash = entries
      .filter((e) => e.assetType === "CASH")
      .reduce((acc, e) => acc + e.amountUnits, 0);
    const wallet = this.ensureWallet(userId);
    return {
      balanced:
        wallet.creditsBalance === expectedCredits &&
        wallet.cashBalanceMinorUnits === expectedCash,
      expectedCredits,
      expectedCash,
      actual: wallet,
    };
  }
}

module.exports = { MeteringLedgerService };
