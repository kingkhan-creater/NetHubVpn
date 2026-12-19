"use client";

import React, { useState } from "react";
import { DashboardLayout } from "@/components/DashboardLayout";
import { apiFetch, OrganizationRole } from "@/lib/api-client";

export function CreateJobPage() {
  const [role, setRole] = useState<OrganizationRole>("DEVELOPER");
  const [name, setName] = useState("");
  const [useCase, setUseCase] = useState("MARKET_RESEARCH");
  const [domainsRaw, setDomainsRaw] = useState("");
  const [dataCapMb, setDataCapMb] = useState("1024");
  const [rateLimitRps, setRateLimitRps] = useState("5");
  const [complianceConfirmed, setComplianceConfirmed] = useState(false);
  const [statusMessage, setStatusMessage] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    const domains = domainsRaw.split(",").map((s) => s.trim()).filter(Boolean);
    if (!complianceConfirmed) {
      setStatusMessage("Blocked: Acceptable Use compliance confirmation is required.");
      return;
    }
    if (domains.length === 0) {
      setStatusMessage("Blocked: Enter at least one authorized target domain.");
      return;
    }
    setSubmitting(true);
    setStatusMessage(null);
    try {
      const res = await apiFetch<{ job: { id: string; status: string } }>("/api/v1/jobs", {
        method: "POST",
        headers: { "x-actor-role": role },
        body: JSON.stringify({
          organizationId: "sandbox-org-1",
          name,
          useCase,
          allowedDomains: domains,
          dataCapMb: Number(dataCapMb),
          rateLimitRps: Number(rateLimitRps),
        }),
      });
      setStatusMessage(`Draft job created (${res.job.id}). Activation remains gated until KYB verification completes.`);
    } catch (err) {
      setStatusMessage(err instanceof Error ? err.message : "Failed to submit job to Control Plane.");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <DashboardLayout
      activePath="/jobs/new"
      organizationName="Acme Research Sandbox Org"
      verificationStatus="PENDING"
      role={role}
      onRoleChange={setRole}
    >
      <h1>Create Approved Job</h1>
      <form className="bh-card" onSubmit={handleSubmit} style={{ display: "grid", gap: 14 }}>
        <div>
          <label htmlFor="job-name"><strong>Job Name</strong></label>
          <input id="job-name" className="bh-input" value={name} onChange={(e) => setName(e.target.value)} required placeholder="e.g. Regional Pricing QA" />
        </div>
        <div>
          <label htmlFor="job-usecase"><strong>Approved Use Case</strong></label>
          <select id="job-usecase" className="bh-select" value={useCase} onChange={(e) => setUseCase(e.target.value)}>
            <option value="MARKET_RESEARCH">Public Market Research</option>
            <option value="PRICE_COMPARISON">Public Price & Stock Comparison</option>
            <option value="AD_VERIFICATION">Authorized Ad Verification</option>
            <option value="PUBLIC_DATA">Public Web Data Collection (robots.txt compliant)</option>
            <option value="REGIONAL_QA">Own Website Regional QA</option>
          </select>
        </div>
        <div>
          <label htmlFor="job-domains"><strong>Explicit Target Domain Allowlist (comma-separated)</strong></label>
          <input id="job-domains" className="bh-input" value={domainsRaw} onChange={(e) => setDomainsRaw(e.target.value)} required placeholder="example.com, status.example.org" />
        </div>
        <div className="bh-grid">
          <div>
            <label htmlFor="job-datacap"><strong>Data Cap (MB)</strong></label>
            <input id="job-datacap" type="number" min={1} className="bh-input" value={dataCapMb} onChange={(e) => setDataCapMb(e.target.value)} />
          </div>
          <div>
            <label htmlFor="job-rps"><strong>Rate Limit (Requests/sec)</strong></label>
            <input id="job-rps" type="number" min={1} max={100} className="bh-input" value={rateLimitRps} onChange={(e) => setRateLimitRps(e.target.value)} />
          </div>
        </div>
        <label style={{ display: "flex", gap: 10, alignItems: "flex-start", fontSize: 14 }}>
          <input type="checkbox" checked={complianceConfirmed} onChange={(e) => setComplianceConfirmed(e.target.checked)} />
          <span>
            I confirm target domains are publicly accessible or customer-authorized, comply with robots.txt,
            and involve zero credential stuffing, malware, DDoS, or paywall bypass.
          </span>
        </label>
        <button type="submit" className="bh-btn bh-btn-primary" disabled={submitting}>
          {submitting ? "Submitting..." : "Submit Preflight & Save Draft Job"}
        </button>
        {statusMessage && <div className="bh-card" style={{ marginBottom: 0 }}>{statusMessage}</div>}
      </form>
    </DashboardLayout>
  );
}
