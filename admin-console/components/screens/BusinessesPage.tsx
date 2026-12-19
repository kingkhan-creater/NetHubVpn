"use client";

import React, { useState } from "react";
import Link from "next/link";
import { AdminShell } from "@/components/AdminShell";

export function BusinessesPage() {
  const [role, setRole] = useState<"ADMIN" | "SUPPORT">("ADMIN");
  return (
    <AdminShell activePath="/businesses" role={role} onRoleChange={setRole}>
      <h1>Business Customer Verification</h1>
      <div className="admin-card">
        <p style={{ color: "#4b5d78" }}>
          All business organizations remain blocked from live residential traffic routing until KYB documents,
          approved use-case declarations, and target domain evidence pass compliance review.
        </p>
        <Link href="/businesses/sample-org" className="admin-btn">Inspect Business Review</Link>
      </div>
    </AdminShell>
  );
}
