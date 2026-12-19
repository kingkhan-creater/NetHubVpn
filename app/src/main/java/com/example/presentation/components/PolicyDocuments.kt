package com.example.presentation.components

object PolicyDocuments {
    const val TERMS_TITLE = "Terms of Service (v1.0.0)"
    const val TERMS_BODY = """BandwidthHub is an opt-in residential bandwidth marketplace — NOT a consumer VPN service.

1. Voluntary Participation: Sharing unused network capacity is 100% optional and defaults to OFF on every new account and device.
2. No Guaranteed Earnings: Rewards depend on verified eligible traffic, regional business demand, network quality, and compliance verification.
3. ISP & Network Authorization: You confirm that you are the authorized owner or account holder of the network connection you share and that your ISP terms permit sharing.
4. Revocable Consent: You may pause, stop, or revoke sharing consent at any time from the Dashboard, Sharing Settings, or persistent notification."""

    const val PRIVACY_TITLE = "Privacy Policy (v1.0.0)"
    const val PRIVACY_BODY = """BandwidthHub follows strict data minimization:

1. Personal Data Protection: The provider gateway never accesses, reads, or transmits your personal files, photos, contacts, SMS, or unrelated device data.
2. Traffic Inspection Minimization: Platform policy enforcement inspects only minimum necessary connection metadata (e.g., target allowlist domain/port, byte counts, and node health).
3. No Sale of Personal Info: BandwidthHub never sells provider personal information and never exposes your home IP or identity to business customers.
4. Retention & Deletion: You can request account deletion at any time in Profile Settings, subject to statutory financial/ledger audit retention."""

    const val AUP_TITLE = "Acceptable Use Policy (v1.0.0)"
    const val AUP_BODY = """Approved Use Cases Only:
• Public web market research & price comparison (respecting robots.txt and rate limits).
• Authorized ad verification and regional availability/QA testing.

Strictly Prohibited Activities:
• Credential theft, brute force, account takeover, spam, phishing, malware, DDoS, or unauthorized access.
• Bypassing paywalls, bans, or security controls.
• Consumer VPN, anonymous unrestricted proxy relay, or unverified third-party network sharing.

Suspected abuse can be reported immediately in Support -> Report Abuse."""
}
