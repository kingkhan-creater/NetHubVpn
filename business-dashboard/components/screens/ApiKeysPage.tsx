"use client";

import React, { useState } from "react";
import { DashboardLayout } from "@/components/DashboardLayout";
import { apiFetch, OrganizationRole } from "@/lib/api-client";

export function ApiKeysPage() {
  const [role, setRole] = useState<OrganizationRole>("DEVELOPER");
  const [keyName, setKeyName] = useState("");
  const [createdSecretOnce, setCreatedSecretOnce] = useState<string | null>(null);
  const [statusError, setStatusError] = useState<string | null>(null);

  async function handleCreateKey(e: React.FormEvent) {
    e.preventDefault();
    setStatusError(null);
    try {
      const res = await apiFetch<{ secretShownOnce: string }>("/api/v1/api-keys", {
        method: "POST",
        body: JSON.stringify({ name: keyName, scopes: ["jobs:read", "jobs:write"] }),
      });
      setCreatedSecretOnce(res.secretShownOnce);
      setKeyName("");
    } catch (err) {
      setStatusError(err instanceof Error ? err.message : "Failed to issue API key.");
    }
  }

  return (
    <DashboardLayout
      activePath="/api-keys"
      organizationName="Acme Research Sandbox Org"
      verificationStatus="PENDING"
      role={role}
      onRoleChange={setRole}
    >
      <h1>Scoped API Keys</h1>
      <form className="bh-card" onSubmit={handleCreateKey} style={{ display: "grid", gap: 12 }}>
        <label htmlFor="api-key-name"><strong>New Key Label</strong></label>
        <input id="api-key-name" className="bh-input" value={keyName} onChange={(e) => setKeyName(e.target.value)} required placeholder="ci-pipeline-runner" />
        <button type="submit" className="bh-btn bh-btn-primary">Create Scoped API Key</button>
      </form>

      {createdSecretOnce && (
        <div className="bh-card" style={{ borderColor: "#009e82", background: "#ecfdf5" }}>
          <strong>Copy Now — Shown Only Once:</strong>
          <pre style={{ marginTop: 8, overflowX: "auto" }}>{createdSecretOnce}</pre>
          <div style={{ fontSize: 13, color: "#4b5d78" }}>
            Only a SHA-256 hash is retained server-side. Rotate immediately if exposed.
          </div>
        </div>
      )}

      {statusError && <div className="bh-card">{statusError}</div>}
    </DashboardLayout>
  );
}
