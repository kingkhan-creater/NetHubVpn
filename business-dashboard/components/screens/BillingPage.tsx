"use client";

import React, { useState } from "react";
import { DashboardLayout } from "@/components/DashboardLayout";
import { formatCurrencyMinor, OrganizationRole } from "@/lib/api-client";

export function BillingPage() {
  const [role, setRole] = useState<OrganizationRole>("BILLING");

  return (
    <DashboardLayout
      activePath="/billing"
      organizationName="Acme Research Sandbox Org"
      verificationStatus="PENDING"
      role={role}
      onRoleChange={setRole}
    >
      <h1>Billing & Invoices</h1>
      <div className="bh-card" style={{ borderColor: "#0066cc" }}>
        <span className="bh-chip">Payment Provider Not Configured (Sandbox)</span>
        <h3 style={{ marginTop: 10 }}>Prepaid Workspace Balance: {formatCurrencyMinor(0)}</h3>
        <p style={{ fontSize: 14, color: "#4b5d78" }}>
          Raw card or bank credentials are never stored on BandwidthHub servers. Top-ups require owner-approved
          tokenized checkout configuration (e.g., Stripe Checkout / PaymentIntent webhooks).
        </p>
        <button type="button" className="bh-btn bh-btn-ghost" disabled>
          Add Funds (Requires Payment Provider Config)
        </button>
      </div>
    </DashboardLayout>
  );
}
