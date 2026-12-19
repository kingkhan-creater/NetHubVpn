"use client";

import React, { useState } from "react";
import { DashboardLayout } from "@/components/DashboardLayout";
import { OrganizationRole } from "@/lib/api-client";

export function DevelopersPage() {
  const [role, setRole] = useState<OrganizationRole>("DEVELOPER");

  return (
    <DashboardLayout
      activePath="/developers"
      organizationName="Acme Research Sandbox Org"
      verificationStatus="PENDING"
      role={role}
      onRoleChange={setRole}
    >
      <h1>Developer API & OpenAPI v1</h1>
      <div className="bh-card">
        <h3>Authentication & Endpoints</h3>
        <p style={{ fontSize: 14, color: "#4b5d78" }}>
          Versioned REST API served under <code>/api/v1</code> (OpenAPI spec at <code>backend/openapi.yaml</code>).
          All webhook deliveries include <code>X-BH-Signature</code> (HMAC-SHA256) and <code>X-BH-Timestamp</code> replay protection.
        </p>
        <pre style={{ background: "#0a192f", color: "#e6f1ff", padding: 14, borderRadius: 10, overflowX: "auto", fontSize: 13 }}>
{`POST /api/v1/jobs
Authorization: Bearer <API_KEY>
Idempotency-Key: job_req_01J...
{
  "organizationId": "org_123",
  "useCase": "PRICE_COMPARISON",
  "allowedDomains": ["example.com"]
}`}
        </pre>
      </div>
    </DashboardLayout>
  );
}
