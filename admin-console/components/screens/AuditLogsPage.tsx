"use client";

import React, { useState } from "react";
import { AdminShell } from "@/components/AdminShell";

export function AuditLogsPage() {
  const [role, setRole] = useState<"ADMIN" | "SUPPORT">("ADMIN");
  return (
    <AdminShell activePath="/audit-logs" role={role} onRoleChange={setRole}>
      <h1>Append-Only Audit Logs</h1>
      <div className="admin-card">
        <p style={{ color: "#4b5d78" }}>
          Searchable immutable log of all admin, compliance, business verification, payout, and policy configuration events.
          Sensitive credentials, raw tokens, and payment details are redacted prior to logging.
        </p>
      </div>
    </AdminShell>
  );
}
