"use client";

import React, { useState } from "react";
import { AdminShell } from "@/components/AdminShell";

export function ProviderDetailsPage({ providerId }: { providerId: string }) {
  const [role, setRole] = useState<"ADMIN" | "SUPPORT">("ADMIN");
  return (
    <AdminShell activePath="/providers" role={role} onRoleChange={setRole}>
      <h1>Provider Details: {providerId}</h1>
      <div className="admin-card">
        <h3>Device Inventory, Consent Audit & Payout Hold Status</h3>
        <p style={{ color: "#4b5d78" }}>
          Shows registered devices, consent policy versions/timestamps, aggregated metering summary, payout requests,
          and append-only audit log entries for this provider.
        </p>
        {role === "ADMIN" ? (
          <button type="button" className="admin-btn admin-btn-danger">Suspend Provider (Two-Person Approval)</button>
        ) : (
          <span className="admin-chip">SUPPORT role is read-only for account suspension</span>
        )}
      </div>
    </AdminShell>
  );
}
