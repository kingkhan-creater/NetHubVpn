"use client";

import React, { useState } from "react";
import { DashboardLayout } from "@/components/DashboardLayout";
import { OrganizationRole } from "@/lib/api-client";

export function SupportPage() {
  const [role, setRole] = useState<OrganizationRole>("OWNER");
  const [category, setCategory] = useState("TECHNICAL");
  const [subject, setSubject] = useState("");
  const [submitted, setSubmitted] = useState(false);

  return (
    <DashboardLayout
      activePath="/support"
      organizationName="Acme Research Sandbox Org"
      verificationStatus="PENDING"
      role={role}
      onRoleChange={setRole}
    >
      <h1>Support & Abuse Desk</h1>
      <form
        className="bh-card"
        onSubmit={(e) => {
          e.preventDefault();
          setSubmitted(true);
        }}
        style={{ display: "grid", gap: 12 }}
      >
        <label>
          <strong>Category</strong>
          <select className="bh-select" value={category} onChange={(e) => setCategory(e.target.value)}>
            <option value="TECHNICAL">Technical Integration</option>
            <option value="BILLING">Billing Inquiry</option>
            <option value="ABUSE">Abuse / Compliance Report</option>
          </select>
        </label>
        <label>
          <strong>Subject</strong>
          <input className="bh-input" value={subject} onChange={(e) => setSubject(e.target.value)} required placeholder="Describe request without sensitive payloads" />
        </label>
        <button type="submit" className="bh-btn bh-btn-primary">Create Support Ticket</button>
        {submitted && <div className="bh-chip">Ticket recorded locally (connect backend mail/ticket adapter for dispatch).</div>}
      </form>
    </DashboardLayout>
  );
}
