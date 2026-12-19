"use client";

import React, { useEffect, useState } from "react";
import Link from "next/link";
import { DashboardLayout } from "@/components/DashboardLayout";
import { apiFetch, BusinessJob, formatBytesHuman, formatCurrencyMinor, OrganizationRole } from "@/lib/api-client";

export function OverviewPage() {
  const [role, setRole] = useState<OrganizationRole>("OWNER");
  const [jobs, setJobs] = useState<BusinessJob[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    apiFetch<{ items?: BusinessJob[] }>("/api/v1/jobs")
      .then((res) => {
        if (active) {
          setJobs(res.items || []);
          setError(null);
        }
      })
      .catch((err) => {
        if (active) setError(err instanceof Error ? err.message : "Backend API offline (local sandbox mode)");
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, []);

  const totalSettledBytes = jobs.reduce((acc, j) => acc + (j.settledBytes || 0), 0);

  return (
    <DashboardLayout
      activePath="/overview"
      organizationName="Acme Research Sandbox Org"
      verificationStatus="PENDING"
      role={role}
      onRoleChange={setRole}
    >
      <h1>Organization Overview</h1>
      <div className="bh-card" style={{ borderColor: "#f59e0b", background: "#fffbeb" }}>
        <strong>Verification Gate Active:</strong> Your organization verification is <code>PENDING</code>.
        Live residential routing remains blocked until Compliance approves KYB documentation.
      </div>

      {error && (
        <div className="bh-card" style={{ borderColor: "#ef4444" }}>
          <strong>Control Plane Notice:</strong> {error}. Start the Node backend on port 4000 for live job sync.
        </div>
      )}

      <div className="bh-grid">
        <div className="bh-card">
          <div style={{ fontSize: 13, color: "#4b5d78" }}>Available Prepaid Balance</div>
          <div style={{ fontSize: 26, fontWeight: 700, marginTop: 6 }}>{formatCurrencyMinor(0)}</div>
          <div style={{ fontSize: 12, color: "#4b5d78", marginTop: 4 }}>Sandbox ledger • Configure Stripe to fund</div>
        </div>
        <div className="bh-card">
          <div style={{ fontSize: 13, color: "#4b5d78" }}>Active Jobs</div>
          <div style={{ fontSize: 26, fontWeight: 700, marginTop: 6 }}>
            {loading ? "..." : jobs.filter((j) => j.status === "ACTIVE").length}
          </div>
          <div style={{ fontSize: 12, color: "#4b5d78", marginTop: 4 }}>Total jobs in workspace: {jobs.length}</div>
        </div>
        <div className="bh-card">
          <div style={{ fontSize: 13, color: "#4b5d78" }}>Settled Data Usage</div>
          <div style={{ fontSize: 26, fontWeight: 700, marginTop: 6 }}>{formatBytesHuman(totalSettledBytes)}</div>
          <div style={{ fontSize: 12, color: "#4b5d78", marginTop: 4 }}>Authoritative server-side metering</div>
        </div>
      </div>

      <div className="bh-card">
        <h3>Next Actions</h3>
        <div style={{ display: "flex", gap: 12, flexWrap: "wrap", marginTop: 12 }}>
          <Link href="/jobs/new" className="bh-btn bh-btn-primary">Configure Draft Job</Link>
          <Link href="/api-keys" className="bh-btn bh-btn-ghost">Manage API Keys</Link>
          <Link href="/developers" className="bh-btn bh-btn-ghost">View OpenAPI Docs</Link>
        </div>
      </div>
    </DashboardLayout>
  );
}
