"use client";

import React, { useState } from "react";
import { AdminShell } from "@/components/AdminShell";

export function SupportAdminPage() {
  const [role, setRole] = useState<"ADMIN" | "SUPPORT">("SUPPORT");
  return (
    <AdminShell activePath="/support" role={role} onRoleChange={setRole}>
      <h1>Support Queue & Internal Notes</h1>
      <div className="admin-card">
        <p style={{ color: "#4b5d78" }}>
          Allows <code>SUPPORT</code> and <code>ADMIN</code> staff to triage provider and business tickets with
          internal compliance notes, without exposing unrelated billing mutations or universal bypasses.
        </p>
      </div>
    </AdminShell>
  );
}
