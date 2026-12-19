"use client";

import React, { useState } from "react";
import { DashboardLayout } from "@/components/DashboardLayout";
import { OrganizationRole } from "@/lib/api-client";

export function NetworkAccessPage() {
  const [role, setRole] = useState<OrganizationRole>("OWNER");

  return (
    <DashboardLayout
      activePath="/network-access"
      organizationName="Acme Research Sandbox Org"
      verificationStatus="PENDING"
      role={role}
      onRoleChange={setRole}
    >
      <h1>Approved Network Access</h1>
      <div className="bh-card">
        <span className="bh-chip">Real Inventory Only • Zero Fabricated Regions</span>
        <h3 style={{ marginTop: 12 }}>Live Eligible Provider Inventory</h3>
        <p style={{ color: "#4b5d78", fontSize: 14 }}>
          BandwidthHub only reports capacity from online, explicitly consented, healthy residential nodes
          returned by <code>SchedulerModule</code>. Fake country lists or static node counters are never shown.
        </p>
        <div style={{ padding: 16, borderRadius: 10, background: "#f4f7fb", border: "1px dashed #cbd5e1" }}>
          <strong>Current Live Eligible Nodes:</strong> 0 online in sandbox environment.
          <div style={{ fontSize: 13, color: "#4b5d78", marginTop: 6 }}>
            Requirements per request: Organization Verified, Explicit Provider Consent Active,
            Allowed Target Domain Match, Rate Limit (&le; 10 RPS default), and Daily Cap Remaining.
          </div>
        </div>
      </div>
    </DashboardLayout>
  );
}
