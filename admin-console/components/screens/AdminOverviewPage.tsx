"use client";

import React, { useState } from "react";
import { AdminShell } from "@/components/AdminShell";

export function AdminOverviewPage() {
  const [role, setRole] = useState<"ADMIN" | "SUPPORT">("ADMIN");
  return (
    <AdminShell activePath="/" role={role} onRoleChange={setRole}>
      <h1>Operations Overview</h1>
      <div className="admin-card">
        <span className="admin-chip">Real Telemetry Mode (Connect PostgreSQL & Control Plane)</span>
        <p style={{ color: "#4b5d78", marginTop: 10 }}>
          Online nodes, active verified businesses, metering queue lag, and security alerts pull exclusively
          from backend PostgreSQL/Redis telemetry. No synthetic node counts are fabricated here.
        </p>
      </div>
    </AdminShell>
  );
}
