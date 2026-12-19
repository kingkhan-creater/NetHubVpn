"use client";

import React, { useState } from "react";
import { AdminShell } from "@/components/AdminShell";

export function PayoutsPage() {
  const [role, setRole] = useState<"ADMIN" | "SUPPORT">("ADMIN");
  return (
    <AdminShell activePath="/payouts" role={role} onRoleChange={setRole}>
      <h1>Payout Review & Reconciliation</h1>
      <div className="admin-card">
        <span className="admin-chip">MANUAL_REVIEW_SANDBOX • Two-Person Approval Enforced</span>
        <p style={{ color: "#4b5d78", marginTop: 10 }}>
          Pending provider withdrawals undergo anti-fraud checks and reconciliation against the immutable ledger.
          Approvals and settlements require two distinct admin operators until an automated payout provider is enabled by the owner.
        </p>
      </div>
    </AdminShell>
  );
}
