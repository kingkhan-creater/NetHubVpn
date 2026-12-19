# Privacy, Retention & Pre-Launch Gate

## 1. Provider Data Minimization & Privacy Policy Baseline

- **What Is Not Shared:** Personal files, photos, contacts, SMS, call logs, or local LAN devices are never accessed or transmitted.
- **Traffic Inspection Limits:** Traffic payload bodies are not stored for marketing or monetization. Security enforcement stores only minimum necessary operational metadata (job ID, target domain allowlist check result, timestamp, ingress/egress byte counts).
- **Retention & Deletion:** Account deletion requests in `ProfileScreen.kt` trigger profile/device soft-deactivation and anonymization workflows subject to mandatory financial/audit retention laws.

## 2. Incident Response & Emergency Shutdown Runbook

1. **Detection:** Anomaly alert or abuse ticket identifies a suspicious business job, compromised API key, or compromised provider account.
2. **Containment:** Operator executes `SUSPEND_BUSINESS` or `SUSPEND_PROVIDER` (two-person approved, audit-logged) and revokes active node sessions/API keys.
3. **Emergency Network Shutdown:** Set `maintenanceMode = true` in platform config to halt all job dispatch immediately.
4. **Evidence Preservation:** Export immutable `audit_logs`, `metering_events`, and `abuse_reports` without modifying historical ledger entries.

## 3. Key Rotation Runbook

- **Android Upload Keystore:** Stored strictly offline and in GitHub Secrets (`KEYSTORE_BASE64`). Never committed to Git. If compromised, contact Google Play App Signing support to register a new upload certificate.
- **Business API Keys & Webhooks:** Rotate immediately via `ApiKeysPage.tsx`; old key hash is invalidated with timestamped audit record.
- **Node Session Credentials:** Short-lived outbound tokens expire cleanly and re-issue only after device consent verification.

## 4. Mandatory Pre-Launch Legal, ISP & Compliance Checklist

Do **NOT** open BandwidthHub to public traffic until qualified counsel and engineering complete every gate below:

- [ ] **ISP / Telecom Terms Review:** Confirm residential ISP contracts in target countries do not prohibit opt-in bandwidth sharing/resale.
- [ ] **Legal Review of Policies:** Finalize Terms of Service, Privacy Policy, Acceptable Use Policy, and DMCA/Abuse Takedown procedure per operating jurisdiction.
- [ ] **Payment Provider & KYC/KYB:** Replace `MANUAL_REVIEW_SANDBOX` payouts with a licensed payment processor (Stripe Connect / Payoneer / bank rails), tax reporting (W-9/W-8BEN), and sanctions/AML screening.
- [ ] **Live Transport Gateway:** Deploy and penetration-test the production outbound CGNAT relay cluster (`TrafficGatewayModule`) replacing the Android prototype service loop.
- [ ] **Ad Network Production Review:** Replace debug test banner ID (`BuildConfig.AD_BANNER_UNIT_ID`) via `BANDWIDTHHUB_PROD_BANNER_AD_ID` and wire GDPR/UMP consent SDK in `Ads.kt` before enabling production ads.
