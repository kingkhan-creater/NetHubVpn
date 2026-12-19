"use client";

import React, { useState } from "react";
import { DashboardLayout } from "@/components/DashboardLayout";
import { OrganizationRole } from "@/lib/api-client";

export function JobDetailsPage({ jobId }: { jobId: string }) {
  const [role, setRole] = useState<OrganizationRole>("OWNER");

  return (
    <DashboardLayout
      activePath="/jobs"
      organizationName="Acme Research Sandbox Org"
      verificationStatus="PENDING"
      role={role}
      onRoleChange={setRole}
    >
      <h1>Job Details: {jobId}</h1>
      <div className="bh-card">
        <span className="bh-chip">Privacy Guard Active</span>
        <p style={{ color: "#4b5d78", marginTop: 10 }}>
          Failure and routing diagnostics never expose residential provider IP addresses, personal identifiers,
          or location details. Audit history and CSV report export pull strictly from aggregated job metering events.
        </p>
        <div style={{ display: "flex", gap: 10 }}>
          <button type="button" className="bh-btn bh-btn-ghost">Pause Job</button>
          <button type="button" className="bh-btn bh-btn-danger">Emergency Stop Job</button>
        </div>
      </div>
    </DashboardLayout>
  );
}
