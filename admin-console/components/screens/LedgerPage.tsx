"use client";

import React, { useState } from "react";
import { AdminShell } from "@/components/AdminShell";

export function LedgerPage() {
  const [role, setRole] = useState<"ADMIN" | "SUPPORT">("ADMIN");
  return (
    <AdminShell activePath="/ledger" role={role} onRoleChange={setRole}>
      <h1>Immutable Financial Ledger</h1>
      <div className="admin-card">
        <p style={{ color: "#4b5d78" }}>
          Append-only ledger tracking credits, minor-unit cash rewards, business debits, and reversal entries.
          Past ledger records cannot be edited or deleted; manual adjustments require two-person approval and a linked reason.
        </p>
      </div>
    </AdminShell>
  );
}
