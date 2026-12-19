# BandwidthHub System Architecture & Threat Model

> **Strict Scope Boundary:** BandwidthHub is an opt-in residential bandwidth marketplace for verified businesses. It is **NOT** a consumer VPN product (`VpnService`, server country lists, and consumer VPN tunnels are strictly excluded).

## 1. High-Level Component Architecture

```text
+--------------------------+       HTTPS / TLS 1.3        +-------------------------------+
| Business Web Dashboard   | ---------------------------> | Control Plane & Business API  |
| & Developer REST Clients |       API Key / Session      | (/api/v1, RBAC, PolicyEngine) |
+--------------------------+                              +---------------+---------------+
                                                                          |
+--------------------------+      Outbound Mutual Auth / TLS              v
| Android Provider App     | -----------------------------------> +-------+-------+
| (Jetpack Compose + M3)   |    Heartbeat + Consent State         | Node Registry |
| - Explicit Opt-In        |                                      | & Scheduler   |
| - Data/Battery/Time Caps | <----------------------------------- +-------+-------+
| - DataSync Gateway Proto |      Allowlisted Job Dispatch                |
+------------+-------------+                                              v
             |                                                   +--------+--------+
             | Firestore (nethubvip)                             | Traffic Gateway |
             v                                                   | & Metering Svc  |
+--------------------------+                                     +--------+--------+
| Firebase Auth + Rules    |                                              |
| (Credential Manager)     |                                     +--------v--------+
+--------------------------+                                     | Append-Only     |
                                                                 | Ledger & Wallet |
                                                                 +-----------------+
```

## 2. End-to-End Request Data Flow (Business -> Provider)

1. Business customer registers, completes KYB verification (`business_verifications`), and declares an approved use case (`MARKET_RESEARCH`, `PRICE_COMPARISON`, `AD_VERIFICATION`, `PUBLIC_DATA`, `REGIONAL_QA`).
2. Customer submits a job with explicit target domain allowlists (`job_targets`), rate/concurrency caps, and spend/data caps.
3. `PolicyEngineModule` validates org verification, checks approved use case, enforces explicit target host matching, and blocks private/loopback/metadata IP ranges (SSRF guard).
4. `SchedulerModule` selects only online, unrevoked nodes with active `explicitConsentAccepted`, `sharingEnabled = true`, healthy battery/network constraints, and remaining daily cap.
5. Provider node communicates exclusively via **outbound authenticated sessions** toward the control plane (CGNAT-friendly; zero home-router port forwarding required).
6. Stopping or pausing sharing on the Android Provider App immediately flips state to `OFF`/`PAUSED`, stops `ProviderGatewayService`, and makes the node ineligible.
7. Trusted server-side `MeteringLedgerService` records idempotent ingress/egress byte events (`metering_events`), debits the business account, and credits provider credits and cash balances separately (`ledger_transactions`).

## 3. Security Threat Model Summary

| Threat | Mitigation Implemented |
| :--- | :--- |
| Unauthorized / silent provider sharing | Sharing defaults to `OFF`; affirmative multi-checkbox consent with policy version & timestamp; instant Pause/Emergency Stop; Firestore rules enforce ownership and block client balance writes. |
| Unrestricted proxy / illegal traffic | Unverified organizations blocked; wildcards disallowed; private CIDR/SSRF hosts blocked; HTTP-method & rate caps enforced in `policy-engine.js`. |
| Duplicate billing or reward inflation | Authoritative server-side metering with unique `idempotencyKey` constraint; append-only `ledger_transactions`; credits separated from minor-unit cash balances. |
| Replay attacks on webhooks / API keys | HMAC-SHA256 signatures with 5-minute timestamp window (`verifyWebhookSignature`); API keys stored exclusively as SHA-256 hashes and shown once at creation. |
| Admin privilege escalation | Separate `admin-console/` deployment boundary; role scoping (`ADMIN` vs `SUPPORT`); two-person approval guard + mandatory audit reason for high-impact mutations. |

## 4. Infrastructure & Cost Disclosure

- **Local Development / Closed Prototype:** Docker Compose (`infra/docker/docker-compose.yml`), Firebase Spark/emulators, and `MANUAL_REVIEW_SANDBOX` payouts can run at minimal/zero cloud cost for verification.
- **Production Operations (Real Ongoing Costs):** Global control-plane compute, redundant traffic relay egress, managed PostgreSQL/Redis backups, anti-abuse telemetry, KYB/KYC identity verification fees, and payment-processor payout fees incur real monthly infrastructure and compliance expenses.
