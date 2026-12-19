"use client";

import React, { useState } from "react";
import { DashboardLayout } from "@/components/DashboardLayout";
import { formatBytesHuman, OrganizationRole } from "@/lib/api-client";

export function UsagePage() {
  const [role, setRole] = useState<OrganizationRole>("OWNER");
  const [range, setRange] = useState("7d");

  return (
    <DashboardLayout
      activePath="/usage"
      organizationName="Acme Research Sandbox Org"
      verificationStatus="PENDING"
      role={role}
      onRoleChange={setRole}
    >
      <h1>Usage & Metering</h1>
      <div className="bh-card" style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: 12 }}>
        <div>
          <strong>Window:</strong>{" "}
          <select className="bh-select" style={{ width: "auto", display: "inline-block" }} value={range} onChange={(e) => setRange(e.target.value)}>
            <option value="24h">Last 24 hours</option>
            <option value="7d">Last 7 days</option>
            <option value="30d">Last 30 days</option>
          </select>
        </div>
        <button type="button" className="bh-btn bh-btn-ghost">Download Usage CSV</button>
      </div>

      <div className="bh-grid">
        <div className="bh-card">
          <div style={{ fontSize: 13, color: "#4b5d78" }}>Estimated Usage</div>
          <div style={{ fontSize: 24, fontWeight: 700 }}>{formatBytesHuman(0)}</div>
        </div>
        <div className="bh-card">
          <div style={{ fontSize: 13, color: "#4b5d78" }}>Settled Usage (Authoritative)</div>
          <div style={{ fontSize: 24, fontWeight: 700 }}>{formatBytesHuman(0)}</div>
        </div>
      </div>

      <div className="bh-card">
        <h3>Ingress vs Egress Definitions</h3>
        <p style={{ fontSize: 14, color: "#4b5d78" }}>
          Ingress counts verified request payload bytes accepted by the Traffic Gateway; Egress counts verified
          response bytes returned to the customer. Billing settles strictly from idempotent server-side metering events.
        </p>
      </div>
    </DashboardLayout>
  );
}
