"use client";

import React from "react";
import Link from "next/link";
import { OrganizationRole, VerificationStatus } from "@/lib/api-client";

interface DashboardLayoutProps {
  activePath: string;
  organizationName: string;
  verificationStatus: VerificationStatus;
  role: OrganizationRole;
  onRoleChange?: (role: OrganizationRole) => void;
  children: React.ReactNode;
}

const NAV_ITEMS = [
  { href: "/overview", label: "Overview" },
  { href: "/network-access", label: "Network Access" },
  { href: "/jobs/new", label: "Create Job" },
  { href: "/jobs", label: "Jobs" },
  { href: "/usage", label: "Usage" },
  { href: "/billing", label: "Billing" },
  { href: "/api-keys", label: "API Keys" },
  { href: "/developers", label: "Developers" },
  { href: "/team", label: "Team & Security" },
  { href: "/support", label: "Support" },
];

export function DashboardLayout({
  activePath,
  organizationName,
  verificationStatus,
  role,
  onRoleChange,
  children,
}: DashboardLayoutProps) {
  return (
    <div className="bh-shell">
      <aside className="bh-sidebar" aria-label="Business navigation">
        <div style={{ padding: "8px 12px 18px", borderBottom: "1px solid rgba(255,255,255,0.12)" }}>
          <Link href="/" style={{ fontWeight: 700, fontSize: 18, color: "#00d4aa" }}>
            BandwidthHub
          </Link>
          <div style={{ fontSize: 12, color: "#9db4d2", marginTop: 4 }}>
            Business & Developer Console
          </div>
        </div>
        <nav style={{ display: "flex", flexDirection: "column", gap: 4, marginTop: 8 }}>
          {NAV_ITEMS.map((item) => (
            <Link
              key={item.href}
              href={item.href}
              className={`bh-nav-item ${activePath === item.href ? "active" : ""}`}
            >
              {item.label}
            </Link>
          ))}
        </nav>
        <div style={{ marginTop: "auto", padding: 12, fontSize: 12, color: "#9db4d2", borderTop: "1px solid rgba(255,255,255,0.12)" }}>
          Verified business workloads only. No VPN services or unrestricted relay access.
        </div>
      </aside>

      <main>
        <header className="bh-topbar">
          <div>
            <strong>{organizationName}</strong>{" "}
            <span className="bh-chip" title="Verification state enforced by backend">
              Verification: {verificationStatus}
            </span>
          </div>
          <div style={{ display: "flex", alignItems: "center", gap: 12 }}>
            <label style={{ fontSize: 13 }}>
              Role:{" "}
              <select
                aria-label="Organization role preview"
                value={role}
                onChange={(e) => onRoleChange?.(e.target.value as OrganizationRole)}
                className="bh-select"
                style={{ width: "auto", display: "inline-block", padding: "6px 10px" }}
              >
                <option value="OWNER">OWNER</option>
                <option value="ADMIN">ADMIN</option>
                <option value="DEVELOPER">DEVELOPER</option>
                <option value="BILLING">BILLING</option>
                <option value="READ_ONLY">READ_ONLY</option>
              </select>
            </label>
            <Link href="/support" className="bh-btn bh-btn-ghost">
              Support
            </Link>
          </div>
        </header>
        <div className="bh-content">{children}</div>
      </main>
    </div>
  );
}
