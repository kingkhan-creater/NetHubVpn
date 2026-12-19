"use client";

import React, { useState } from "react";
import { AdminShell } from "@/components/AdminShell";

export function PricingConfigPage() {
  const [role, setRole] = useState<"ADMIN" | "SUPPORT">("ADMIN");
  return (
    <AdminShell activePath="/pricing" role={role} onRoleChange={setRole}>
      <h1>Pricing & Reward Rules Config</h1>
      <div className="admin-card">
        <p style={{ color: "#4b5d78" }}>
          Separately configures customer per-GB pricing and provider credit/cash reward rules, minimum payout thresholds,
          and platform fee margins. Every rule change versions into <code>reward_rules</code> and requires secondary sign-off.
        </p>
      </div>
    </AdminShell>
  );
}
