"use client";

import React from "react";
import Link from "next/link";

export function LandingPage() {
  return (
    <div style={{ maxWidth: 1080, margin: "0 auto", padding: "32px 20px" }}>
      <header style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: 12, marginBottom: 40 }}>
        <div>
          <strong style={{ fontSize: 22, color: "#0066cc" }}>BandwidthHub</strong>
          <div style={{ fontSize: 13, color: "#4b5d78" }}>Opt-In Residential Bandwidth Marketplace</div>
        </div>
        <nav style={{ display: "flex", gap: 12, flexWrap: "wrap" }}>
          <Link href="/overview" className="bh-btn bh-btn-primary">Business Console</Link>
          <Link href="/developers" className="bh-btn bh-btn-ghost">Developer API</Link>
          <Link href="/support" className="bh-btn bh-btn-ghost">Compliance & Support</Link>
        </nav>
      </header>

      <section className="bh-card">
        <span className="bh-chip">Policy-Gated • Consent-First • No VPN Product</span>
        <h1 style={{ fontSize: 34, marginTop: 12, marginBottom: 12 }}>
          Compliant residential network access for verified businesses
        </h1>
        <p style={{ color: "#4b5d78", lineHeight: 1.6 }}>
          BandwidthHub connects verified business workloads with residential providers who explicitly opt in,
          set strict data and schedule caps, and can pause or stop sharing at any instant. Every job is checked
          against domain allowlists, rate limits, and Acceptable Use rules.
        </p>
      </section>

      <section className="bh-grid">
        <div className="bh-card">
          <h3>How It Works</h3>
          <p style={{ color: "#4b5d78", fontSize: 14 }}>
            Businesses verify identity, declare an approved use case, and submit allowlisted HTTP jobs.
            Trusted server-side metering settles verified ingress/egress bytes into an append-only ledger.
          </p>
        </div>
        <div className="bh-card">
          <h3>Approved Use Cases</h3>
          <ul style={{ fontSize: 14, color: "#4b5d78", paddingLeft: 18 }}>
            <li>Public web market research & price comparison</li>
            <li>Authorized ad verification & brand safety</li>
            <li>Regional QA and public availability checks</li>
          </ul>
        </div>
        <div className="bh-card">
          <h3>Provider Protection</h3>
          <p style={{ color: "#4b5d78", fontSize: 14 }}>
            Sharing is OFF by default. Personal files, contacts, and unrelated traffic are never accessed.
            Earnings depend on verified demand and eligibility and are never guaranteed.
          </p>
        </div>
      </section>

      <section className="bh-card">
        <h3>Configurable Pricing, Trust & Legal Disclaimers</h3>
        <p style={{ fontSize: 14, color: "#4b5d78" }}>
          Pricing and provider payout rates are configured server-side by the platform operator and disclosed
          before any job runs. BandwidthHub does not claim &ldquo;100% anonymous&rdquo;, &ldquo;unlimited&rdquo;,
          &ldquo;risk-free&rdquo;, or &ldquo;guaranteed earnings&rdquo;. Prohibited traffic (credential stuffing,
          spam, DDoS, unauthorized access, or bypassing paywalls/bans) results in immediate suspension.
        </p>
      </section>
    </div>
  );
}
