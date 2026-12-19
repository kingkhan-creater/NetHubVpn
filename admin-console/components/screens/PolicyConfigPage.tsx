"use client";

import React, { useState } from "react";
import { AdminShell } from "@/components/AdminShell";

export function PolicyConfigPage() {
  const [role, setRole] = useState<"ADMIN" | "SUPPORT">("ADMIN");
  return (
    <AdminShell activePath="/policy" role={role} onRoleChange={setRole}>
      <h1>Allow/Deny Traffic Policy Config</h1>
      <div className="admin-card">
        <p style={{ color: "#4b5d78" }}>
          Manages approved business use-case catalog, blocked private/SSRF CIDR ranges, prohibited ports,
          and policy version numbers (triggering Android provider re-consent when material terms change).
        </p>
      </div>
    </AdminShell>
  );
}
