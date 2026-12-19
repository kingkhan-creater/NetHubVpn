"use client";

import React, { useState } from "react";
import { AdminShell } from "@/components/AdminShell";

export function BusinessDetailsPage({ businessId }: { businessId: string }) {
  const [role, setRole] = useState<"ADMIN" | "SUPPORT">("ADMIN");
  return (
    <AdminShell activePath="/businesses" role={role} onRoleChange={setRole}>
      <h1>Business Details: {businessId}</h1>
      <div className="admin-card">
        <p style={{ color: "#4b5d78" }}>
          Displays KYB verification checklist, declared use cases, active job allowlists, billing transactions,
          and risk/anomaly score before approving or suspending the customer.
        </p>
      </div>
    </AdminShell>
  );
}
