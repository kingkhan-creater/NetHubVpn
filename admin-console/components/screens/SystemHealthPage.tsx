"use client";

import React, { useState } from "react";
import { AdminShell } from "@/components/AdminShell";

export function SystemHealthPage() {
  const [role, setRole] = useState<"ADMIN" | "SUPPORT">("ADMIN");
  return (
    <AdminShell activePath="/health" role={role} onRoleChange={setRole}>
      <h1>System & Gateway Health</h1>
      <div className="admin-card">
        <p style={{ color: "#4b5d78" }}>
          Monitors <code>/healthz</code>, <code>/readyz</code>, PostgreSQL connection pool, Redis queue depth,
          metering settlement lag, and gateway error rates.
        </p>
      </div>
    </AdminShell>
  );
}
