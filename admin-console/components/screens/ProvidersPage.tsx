"use client";

import React, { useState } from "react";
import Link from "next/link";
import { AdminShell } from "@/components/AdminShell";

export function ProvidersPage() {
  const [role, setRole] = useState<"ADMIN" | "SUPPORT">("ADMIN");
  const [query, setQuery] = useState("");

  return (
    <AdminShell activePath="/providers" role={role} onRoleChange={setRole}>
      <h1>Provider Nodes & Consent Governance</h1>
      <div className="admin-card">
        <input
          placeholder="Search provider ID or email..."
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          style={{ width: "100%", padding: 10, borderRadius: 8, border: "1px solid #cbd5e1" }}
        />
        <p style={{ color: "#4b5d78", marginTop: 12 }}>
          Suspend/reinstate actions require <code>ADMIN</code> role, mandatory audit reason, and immediate node session revocation.
        </p>
        <Link href="/providers/sample-provider" className="admin-btn">Inspect Provider Record View</Link>
      </div>
    </AdminShell>
  );
}
