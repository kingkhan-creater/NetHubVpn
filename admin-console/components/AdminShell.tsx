"use client";

import React from "react";
import Link from "next/link";

interface AdminShellProps {
  activePath: string;
  role: "ADMIN" | "SUPPORT";
  onRoleChange?: (role: "ADMIN" | "SUPPORT") => void;
  children: React.ReactNode;
}

const LINKS = [
  { href: "/", label: "Overview" },
  { href: "/providers", label: "Providers" },
  { href: "/businesses", label: "Businesses" },
  { href: "/abuse", label: "Abuse Cases" },
  { href: "/payouts", label: "Payouts" },
  { href: "/ledger", label: "Ledger" },
  { href: "/pricing", label: "Pricing Config" },
  { href: "/health", label: "System Health" },
  { href: "/audit-logs", label: "Audit Logs" },
  { href: "/support", label: "Support Queue" },
  { href: "/policy", label: "Policy Config" },
];

export function AdminShell({ activePath, role, onRoleChange, children }: AdminShellProps) {
  return (
    <div className="admin-shell">
      <aside className="admin-nav" aria-label="Admin navigation">
        <div style={{ paddingBottom: 14, borderBottom: "1px solid #374151" }}>
          <strong style={{ color: "#00d4aa", fontSize: 17 }}>BandwidthHub Ops</strong>
          <div style={{ fontSize: 12, color: "#9ca3af" }}>Isolated Admin Boundary</div>
        </div>
        {LINKS.map((item) => (
          <Link key={item.href} href={item.href} className={activePath === item.href ? "active" : ""}>
            {item.label}
          </Link>
        ))}
        <div style={{ marginTop: "auto", fontSize: 12, color: "#9ca3af", borderTop: "1px solid #374151", paddingTop: 12 }}>
          All admin mutations require RBAC + immutable audit trail. High-impact changes enforce two-person approval.
        </div>
      </aside>
      <main className="admin-main">
        <div className="admin-card" style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: 10 }}>
          <span><strong>Operator Role:</strong> <span className="admin-chip">{role}</span></span>
          <label style={{ fontSize: 13 }}>
            Role Preview:{" "}
            <select value={role} onChange={(e) => onRoleChange?.(e.target.value as "ADMIN" | "SUPPORT")}>
              <option value="ADMIN">ADMIN</option>
              <option value="SUPPORT">SUPPORT (Read/Triage Only)</option>
            </select>
          </label>
        </div>
        {children}
      </main>
    </div>
  );
}
