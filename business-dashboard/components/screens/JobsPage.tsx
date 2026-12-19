"use client";

import React, { useEffect, useState } from "react";
import Link from "next/link";
import { DashboardLayout } from "@/components/DashboardLayout";
import { apiFetch, BusinessJob, formatBytesHuman, OrganizationRole } from "@/lib/api-client";

export function JobsPage() {
  const [role, setRole] = useState<OrganizationRole>("OWNER");
  const [jobs, setJobs] = useState<BusinessJob[]>([]);
  const [query, setQuery] = useState("");
  const [statusFilter, setStatusFilter] = useState("ALL");

  useEffect(() => {
    apiFetch<{ items?: BusinessJob[] }>("/api/v1/jobs")
      .then((res) => setJobs(res.items || []))
      .catch(() => setJobs([]));
  }, []);

  const filtered = jobs.filter((job) => {
    const matchesQuery = job.name.toLowerCase().includes(query.toLowerCase());
    const matchesStatus = statusFilter === "ALL" || job.status === statusFilter;
    return matchesQuery && matchesStatus;
  });

  return (
    <DashboardLayout
      activePath="/jobs"
      organizationName="Acme Research Sandbox Org"
      verificationStatus="PENDING"
      role={role}
      onRoleChange={setRole}
    >
      <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", marginBottom: 16 }}>
        <h1 style={{ margin: 0 }}>Business Jobs</h1>
        <Link href="/jobs/new" className="bh-btn bh-btn-primary">New Approved Job</Link>
      </div>

      <div className="bh-card" style={{ display: "flex", gap: 12, flexWrap: "wrap" }}>
        <input
          className="bh-input"
          style={{ maxWidth: 320 }}
          placeholder="Search jobs..."
          value={query}
          onChange={(e) => setQuery(e.target.value)}
        />
        <select className="bh-select" style={{ maxWidth: 200 }} value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)}>
          <option value="ALL">All Statuses</option>
          <option value="DRAFT">DRAFT</option>
          <option value="ACTIVE">ACTIVE</option>
          <option value="PAUSED">PAUSED</option>
          <option value="STOPPED">STOPPED</option>
        </select>
      </div>

      <div className="bh-card">
        {filtered.length === 0 ? (
          <p style={{ color: "#4b5d78" }}>No jobs recorded yet. Create an allowlisted draft job to verify preflight policy checks.</p>
        ) : (
          <table className="bh-table">
            <thead>
              <tr>
                <th>Name</th>
                <th>Use Case</th>
                <th>Status</th>
                <th>Domains</th>
                <th>Settled Data</th>
                <th>Details</th>
              </tr>
            </thead>
            <tbody>
              {filtered.map((job) => (
                <tr key={job.id}>
                  <td>{job.name}</td>
                  <td>{job.useCase}</td>
                  <td><span className="bh-chip">{job.status}</span></td>
                  <td>{job.allowedDomains?.join(", ") || "None"}</td>
                  <td>{formatBytesHuman(job.settledBytes || 0)}</td>
                  <td><Link href={`/jobs/${job.id}`} className="bh-btn bh-btn-ghost">Inspect</Link></td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
    </DashboardLayout>
  );
}
