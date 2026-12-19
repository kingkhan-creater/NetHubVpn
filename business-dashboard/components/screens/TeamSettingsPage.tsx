"use client";

import React, { useState } from "react";
import { DashboardLayout } from "@/components/DashboardLayout";
import { OrganizationRole } from "@/lib/api-client";

export function TeamSettingsPage() {
  const [role, setRole] = useState<OrganizationRole>("OWNER");
  const [enforce2fa, setEnforce2fa] = useState(true);

  return (
    <DashboardLayout
      activePath="/team"
      organizationName="Acme Research Sandbox Org"
      verificationStatus="PENDING"
      role={role}
      onRoleChange={setRole}
    >
      <h1>Team & Security Settings</h1>
      <div className="bh-card">
        <h3>RBAC Role Matrix</h3>
        <ul style={{ fontSize: 14, color: "#4b5d78" }}>
          <li><strong>OWNER / ADMIN:</strong> Full organization, team, job, and billing governance.</li>
          <li><strong>DEVELOPER:</strong> Create jobs, manage scoped API keys and webhooks.</li>
          <li><strong>BILLING:</strong> Fund workspace, download invoices, manage spend caps.</li>
          <li><strong>READ_ONLY:</strong> View metrics and usage exports only.</li>
        </ul>
        <label style={{ display: "flex", alignItems: "center", gap: 8, marginTop: 12 }}>
          <input type="checkbox" checked={enforce2fa} onChange={(e) => setEnforce2fa(e.target.checked)} />
          <span>Require 2FA for all organization members</span>
        </label>
      </div>
    </DashboardLayout>
  );
}
