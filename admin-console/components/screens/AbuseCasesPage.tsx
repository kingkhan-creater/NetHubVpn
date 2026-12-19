"use client";

import React, { useState } from "react";
import { AdminShell } from "@/components/AdminShell";

export function AbuseCasesPage() {
  const [role, setRole] = useState<"ADMIN" | "SUPPORT">("ADMIN");
  return (
    <AdminShell activePath="/abuse" role={role} onRoleChange={setRole}>
      <h1>Abuse & Compliance Case Queue</h1>
      <div className="admin-card">
        <p style={{ color: "#4b5d78" }}>
          Tracks SSRF attempts, non-allowlisted domain probes, rate anomalies, and external abuse complaints.
          Evidence retains minimum necessary security metadata without storing arbitrary user payloads.
        </p>
      </div>
    </AdminShell>
  );
}
