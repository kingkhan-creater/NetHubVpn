# BandwidthHub --- Complete Product & Engineering Prompt

## 0. Agent ke liye sab se zaroori hidayat

Aap ko **BandwidthHub** naam ka ek global residential bandwidth
marketplace banana hai. Is document ko project ka primary source of
truth samjhein. Koi feature apni taraf se silently remove, simplify, ya
change na karein. Agar koi technical, legal, platform, ya security
blocker ho to implementation rok kar us blocker ko clearly document
karein; insecure shortcut na lagayein.

**Is project mein VPN product bilkul nahi banana.** VPN app, VPN client,
VPN subscription, VPN server/location selector, consumer VPN connection,
WireGuard-based consumer VPN, ya VPN-branded UI/marketing ka koi feature
nahi hona chahiye. Internal infrastructure ke liye encrypted
service-to-service transport/tunnel istemal ho sakta hai, magar woh
consumer VPN service nahi hoga.

### Must-follow coding rules

1.  Har Android screen ka UI aur us screen se related presentation logic
    **alag Kotlin file** mein ho. File ka naam screen ke naam ke mutabiq
    ho, misal: `DashboardScreen.kt`, `EarningsScreen.kt`,
    `SettingsScreen.kt`.
2.  Screen files ko ek bohat bari file mein jama na karein. Reusable
    components ko `components/` mein aur business logic ko `domain/` /
    `data/` mein rakhein.
3.  Ads ka tamam code sirf ek alag file `Ads.kt` mein ho. Test ad IDs
    aur production ad IDs ko isi file ya us ke clearly separated
    configuration section se replace kiya ja sake. Ad IDs source code
    mein hardcode na karein; build configuration/environment variables
    se inject karein. Development builds mein test ads hi chalain.
    Consent aur ad-network policies ka khayal rakhein.
4.  Android signing ke liye ek stable upload/release keystore create
    karein. Password **exactly `khanioo`** ho. Is password ko kabhi
    silently change na karein. Keystore alias aur key password ko create
    karne ke baad stable rakhein aur documented karein. Agar key
    password alag rakhna technically zaroori ho to user ki explicit
    approval ke baghair value invent/change na karein; secure
    configuration ko clearly document karein.
5.  Keystore, passwords, API secrets, signing keys, production
    credentials ya private configuration ko GitHub repository mein
    commit/push **kabhi na karein**. Keystore ka secure local backup
    banayein. GitHub Actions mein GitHub Secrets se restore karein.
6.  Final delivery par user ko **SHA-1 aur SHA-256** signing
    fingerprints, keystore alias, application ID/package name, version
    name/code aur build instructions dein. Fingerprints actual generated
    keystore se calculate hon; invent na karein.
7.  GitHub Actions workflow lazmi banayein jo push/tag par Android APK
    build kare, APK ko version ke mutabiq GitHub Release mein publish
    kare, aur **sirf latest 2 releases** rakhe. Nayi release publish
    hone ke baad purani releases aur un ke APK assets delete hon, taa-ke
    latest 2 hi bachain. Workflow mein deletion se pehle release/tag
    selection verify karein; unrelated releases ko touch na karein.
8.  Har feature ke liye unit/integration tests aur build verification
    likhein. Sirf UI mock bana kar feature complete claim na karein.
9.  Har screen ka loading, empty, error, offline, permission-denied aur
    success state design karein jahan relevant ho.
10. Accessibility, responsive layouts, localization-ready strings,
    dark/light theme aur secure error handling shamil hon.
11. User ki explicit approval ke baghair paid services, paid cloud
    resources, SMS services, payment gateways, domains, ya subscriptions
    activate na karein.
12. Pehle working MVP banayein; lekin architecture ko future scale ke
    liye modular rakhein. Jo feature abhi production-ready nahi, usay
    clearly `Prototype / Not production-ready` mark karein.

------------------------------------------------------------------------

# 1. Product overview

## 1.1 Product ka maqsad

BandwidthHub ek opt-in residential bandwidth marketplace hai:

-   **Provider** apne ghar ya apne authorized network ki unused internet
    capacity voluntarily share karta hai aur verified usage ke badlay
    credits aur eligible cash rewards earn karta hai.
-   **Business customer** verified account ke zariye approved
    residential network access ko legitimate business use cases ke liye
    purchase karta hai.
-   **Developer** approved API ke zariye apne software ko business
    account ke saath integrate karta hai.

Platform ka business model residential bandwidth/proxy access
marketplace hai. Isay VPN service ke taur par market ya implement nahi
karna.

## 1.2 User roles

1.  **Provider:** Android app use karke opt-in sharing, usage, earnings
    aur payout manage karega.
2.  **Business Customer:** Web dashboard se account, billing, usage,
    allowed campaigns/jobs aur API credentials manage karega.
3.  **Developer:** Business account ke andar API keys, docs, usage aur
    integration manage karega.
4.  **Admin / Operations:** Internal admin console se provider nodes,
    customers, abuse reports, payouts, billing, support aur system
    health manage karega.
5.  **Support / Compliance:** Limited permissions ke saath tickets,
    verification aur abuse cases review karega.

Role-based access control (RBAC) lazmi ho. Provider ko doosre provider
ya business ka data kabhi nazar na aaye.

## 1.3 Approved use cases

Platform sirf lawful aur policy-compliant business use ke liye ho,
jaise:

-   Public web pages ki market research.
-   Public prices aur product availability ka comparison, website terms
    aur applicable law ke mutabiq.
-   Ad verification aur regional content availability checks, jab
    customer ke paas relevant authorization ho.
-   Publicly available data collection, robots.txt, website terms, rate
    limits aur applicable law ka ehtiram karte hue.
-   Apni websites/apps ki regional QA aur availability testing.

## 1.4 Prohibited use cases

Platform ko open, anonymous, unrestricted internet relay na banayein. In
activities ko explicitly prohibit aur detect/block karne ke controls
banayein:

-   Credential theft, account takeover, password spraying, brute force.
-   Spam, phishing, malware delivery, botnet activity.
-   Fraud, payment abuse, identity abuse, fake engagement.
-   Unauthorized access, exploitation, vulnerability attacks.
-   DDoS ya kisi service ko disrupt karna.
-   Illegal content ya illegal marketplaces.
-   Access controls, paywalls, bans, rate limits ya security systems ko
    bypass karne ki koshish.
-   Customer ki identity chhupa kar unlawful activity karna.
-   Kisi third party ki network/device ko bina permission use karna.

Terms of Service, Acceptable Use Policy, Privacy Policy aur
abuse-reporting process launch se pehle legal review ke liye draft hon.

------------------------------------------------------------------------

# 2. Scope boundaries --- kya banana hai aur kya nahi

## 2.1 Build karna hai

-   Native Android Provider App.
-   Business Web Dashboard.
-   Developer REST API aur API documentation.
-   Backend services.
-   Provider gateway/node agent ka secure prototype aur documented
    production architecture.
-   Admin/Operations dashboard.
-   Billing, metering, credits, cash payout workflow.
-   Abuse prevention, audit logs, monitoring aur support workflows.
-   GitHub Actions CI/CD aur signed APK release automation.

## 2.2 Bilkul nahi banana

-   Consumer VPN.
-   VPN connect/disconnect button.
-   VPN server country/location list.
-   VPN subscription plans.
-   VPN protocol/client configuration.
-   Android `VpnService` based consumer VPN.
-   Unrestricted public proxy endpoint.
-   Anonymous access without business verification.
-   Aisa feature jo provider ki clear consent ke baghair bandwidth share
    kare.

------------------------------------------------------------------------

# 3. Recommended technology stack

Agent repository ki existing state inspect kare. Agar project pehle se
kisi suitable stack par hai to bina wajah rewrite na kare. Naya project
ho to ye stack prefer kare:

## 3.1 Android Provider App

-   Kotlin.
-   Jetpack Compose.
-   Material 3.
-   MVVM + Clean Architecture principles.
-   Kotlin Coroutines + Flow.
-   Navigation Compose.
-   Hilt dependency injection.
-   Retrofit/OkHttp ya Ktor client.
-   Room sirf local cache/offline state ke liye.
-   DataStore for non-sensitive preferences.
-   Android Keystore for device-held secrets.
-   WorkManager sirf deferred/background sync ke liye; continuous
    network sharing ko WorkManager se force na karein.
-   Foreground service only where Android policy and user-visible
    notification requirements permit; persistent sharing must be
    transparent and stoppable.

## 3.2 Backend

-   TypeScript + Node.js (NestJS preferred) ya existing maintainable
    framework.
-   PostgreSQL as source of truth for users, billing, usage ledger,
    payouts, orders and audit records.
-   Redis for short-lived queues, rate limits, locks and presence where
    required.
-   Object storage for non-sensitive documents/log exports, with
    retention controls.
-   OpenAPI/Swagger API documentation.
-   Queue worker for metering settlement, payout review, notifications
    and cleanup jobs.

## 3.3 Business Dashboard + Admin Console

-   Next.js + TypeScript.
-   Responsive web UI.
-   Shared typed API client.
-   RBAC enforced on backend, not only frontend.
-   Admin console must be a separately permissioned area.

## 3.4 Infrastructure

-   Docker for local development.
-   Docker Compose for local services.
-   GitHub Actions for CI/CD.
-   Production deployment target must be configurable; do not hardcode
    one cloud provider.
-   Secrets from environment/secret manager only.
-   TLS for all external communication.
-   Provider gateway must establish authenticated outbound connectivity
    to the platform control plane, suitable for networks behind CGNAT.
    Do not require inbound port forwarding on a provider's home router.

**Cost note:** Free tiers are acceptable for local development and a
limited prototype. Do not claim a global production network can run
permanently at zero cost. Production bandwidth, relay/egress, storage,
monitoring, compliance and payout operations have real costs. Clearly
separate local demo, closed beta and production deployment.

------------------------------------------------------------------------

# 4. System architecture and data flow

## 4.1 High-level components

1.  Android Provider App --- consent, node status, usage display,
    earnings, payouts and controls.
2.  Provider Gateway Agent --- performs the approved network forwarding
    function on a supported and explicitly authorized provider
    device/network.
3.  Control Plane --- authenticates nodes, schedules eligible work,
    enforces policies and reports health.
4.  Traffic Gateway --- accepts authenticated business requests and
    routes only approved jobs to eligible provider nodes.
5.  Metering Service --- measures verified bytes and generates
    signed/idempotent usage events.
6.  Wallet/Ledger Service --- credits provider rewards and debits
    customer balance based on settled usage.
7.  Business API --- authenticated customer interface.
8.  Billing/Payout Service --- invoices, top-ups, refunds, withdrawal
    requests and reconciliation.
9.  Abuse & Compliance Service --- customer verification, policy checks,
    alerts, suspension and case management.
10. Admin Console --- controlled operational tools.

## 4.2 Request flow --- business customer se provider network tak

1.  Business customer account create kare aur required business
    verification complete kare.
2.  Customer dashboard/API se approved use case aur job/request submit
    kare.
3.  Backend API key, account status, balance, quota, rate limit aur
    policy validate kare.
4.  Traffic Gateway request ko policy engine se pass karaye.
    Destination/domain/port restrictions, request method, rate,
    concurrency aur job limits enforce hon.
5.  Scheduler sirf online, consent-enabled, healthy aur eligible
    provider node select kare.
6.  Provider Gateway secure authenticated outbound session ke zariye
    approved request receive kare. Provider device par sharing OFF ho to
    koi traffic forward na ho.
7.  Gateway request ko provider ke authorized residential connection se
    execute kare.
8.  Response ko gateway ke zariye customer tak return kare.
9.  Trusted metering component actual transferred bytes measure kare.
    Client-side reported numbers ko akela billing source na banayein.
10. Metering event unique ID, node ID, customer ID, job ID, timestamps,
    byte counts aur integrity metadata ke saath record ho.
11. Ledger idempotently customer usage debit aur provider reward credit
    kare.
12. Dashboard mein settled usage, estimated usage aur final billed usage
    ko alag show karein.

**Important:** Ye general unrestricted proxy nahi hai. Sirf vetted
business accounts aur approved use cases ke requests process hon.
Provider ki consent revocable ho. Platform ko traffic content
unnecessarily inspect/store nahi karna; security enforcement ke liye
minimum necessary metadata use karein, aur retention policy document
karein.

## 4.3 Provider node connection

-   Provider node outbound authenticated connection establish kare;
    CGNAT ke peechay bhi kaam karne ka design ho.
-   Mutual authentication / short-lived credentials aur key rotation.
-   TLS 1.2+ (prefer TLS 1.3 where supported).
-   Node identity device-bound ho.
-   Revocation, session expiry aur replay protection.
-   Node heartbeat, health, bandwidth caps, concurrency caps aur
    pause/resume.
-   App mein sharing ka clear state aur persistent notification (jab
    Android rules ke mutabiq required ho).
-   App uninstall, logout, permission revocation ya user pause par
    forwarding stop ho.
-   Android battery optimization aur OEM background restrictions ko user
    se clearly explain karein; bypass tricks na use karein.

## 4.4 Metering aur accounting

-   Authoritative metering trusted gateway/server side par ho.
-   Ingress aur egress byte definitions clearly document karein.
-   Duplicate events ko idempotency key se reject karein.
-   Late-arriving events aur retries safe hon.
-   Estimated usage aur settled usage alag hon.
-   Ledger append-only ho; balance ko direct arbitrary update na karein.
-   Har credit/debit ka source transaction, reason, timestamp aur
    reference ho.
-   Reconciliation job daily run ho.
-   Admin manual adjustment ke liye reason, permission aur audit trail
    mandatory ho.

------------------------------------------------------------------------

# 5. Android Provider App --- complete screens

Har screen ka apna Kotlin file ho. Screen name aur file name match
karein. Suggested package:

`app/src/main/java/<package>/presentation/<feature>/<ScreenName>.kt`

Reusable UI components ko `presentation/components/` mein rakhein.
ViewModels ko screen files mein na ghusayein.

## 5.1 SplashScreen.kt

-   Brand logo aur app name.
-   App initialization.
-   Minimum required config check.
-   Auth state check.
-   Maintenance/forced update state handling.
-   Navigation decision.
-   Splash par fake progress ya unnecessary delay nahi.

## 5.2 OnboardingScreen.kt

-   Product ka clear explanation: unused bandwidth share karna optional
    hai.
-   Kaun sa data/traffic process ho sakta hai aur kya nahi.
-   Earning guaranteed nahi; availability, demand, eligibility aur
    verification par depend karti hai.
-   Battery/data usage disclosure.
-   Terms, Privacy Policy, Acceptable Use Policy links.
-   Consent checkbox default unchecked.
-   User consent ke baghair sharing enable na ho.

## 5.3 SignInScreen.kt

-   Email/password ya approved auth method.
-   Google sign-in optional, properly configured ho.
-   Password reset.
-   Validation, loading, server errors.
-   Secure token storage; logs mein token/password na aaye.

## 5.4 SignUpScreen.kt

-   Name, email, password, country/region (sirf required fields).
-   Email verification.
-   Terms acceptance with policy version and timestamp.
-   Duplicate account handling.
-   Age eligibility and regional availability checks as required by
    legal review.

## 5.5 EmailVerificationScreen.kt

-   Verification status.
-   Resend cooldown.
-   Change email.
-   Expired link and retry states.

## 5.6 DashboardScreen.kt

Main provider home screen:

-   Sharing status: OFF / STARTING / ACTIVE / PAUSED / ERROR.
-   Large Start Sharing / Pause Sharing control.
-   Today's shared data.
-   Total verified shared data.
-   Estimated rewards.
-   Available credits.
-   Cash balance / withdrawable amount (if eligible).
-   Active node/device status.
-   Network health.
-   Data cap remaining.
-   Recent activity.
-   Clear note that earnings are variable and not guaranteed.
-   Sharing OFF by default for new accounts.

## 5.7 SharingConsentScreen.kt

-   Explicit consent explanation.
-   What is shared: only approved traffic forwarded through the node.
-   What is not shared: user's personal files, photos, contacts or
    unrelated device content.
-   Provider's ability to pause/stop at any time.
-   Data cap, time schedule and bandwidth cap.
-   Consent acceptance recorded with policy version, timestamp and
    account/device.
-   Re-consent if material policy changes.

## 5.8 SharingSettingsScreen.kt

-   Enable/disable sharing.
-   Daily/weekly/monthly data cap.
-   Maximum bandwidth cap.
-   Allowed hours/schedule.
-   Wi-Fi only option.
-   Mobile data allowed toggle (default OFF).
-   Charging-only option.
-   Pause automatically when battery low.
-   Pause automatically when data cap reached.
-   Current session details.
-   Clear emergency stop.
-   Settings server par sync hon; offline changes visibly pending hon.

## 5.9 DeviceStatusScreen.kt

-   Registered device/node name.
-   Connection state.
-   Last heartbeat.
-   Gateway/agent version.
-   OS version and app version.
-   Network type.
-   Health status.
-   Revoke/remove device.
-   Unknown device alert.
-   Device-specific data cap.

## 5.10 UsageScreen.kt

-   Today, 7 days, 30 days, all time.
-   Uploaded/downloaded/shared bytes clearly defined.
-   Estimated vs settled usage.
-   Session history.
-   Per-day graph.
-   Export usage statement (CSV optional).
-   Data refresh timestamp.

## 5.11 EarningsScreen.kt

-   Total earned.
-   Pending rewards.
-   Available credits.
-   Cash balance.
-   Reward history.
-   Reward calculation explanation.
-   Minimum withdrawal threshold and fees (backend-configured, clearly
    disclosed).
-   No fabricated rates or guaranteed earning claims.

## 5.12 WalletScreen.kt

-   Credits balance.
-   Cash balance.
-   Ledger transactions.
-   Pending/settled/failed states.
-   Credit-to-cash conversion only if platform rules explicitly support
    it; do not assume credits are cash-equivalent.
-   Currency and rounding rules.
-   Transaction detail.

## 5.13 WithdrawScreen.kt

-   Available payout methods depend on region and approved provider.
-   Payout account details collected securely and minimally.
-   Withdrawal amount.
-   Fees and estimated processing time displayed before confirmation.
-   KYC/identity verification where legally or payment-provider
    required.
-   Confirm step.
-   Withdrawal status and failure reason.
-   Idempotent payout request.
-   Never store full card/bank credentials unless a compliant payment
    provider requires tokenized references.

## 5.14 ReferralScreen.kt

-   Referral code/link.
-   Referral terms.
-   Qualified referral status.
-   Anti-fraud checks.
-   No reward for fake/self-referrals.
-   Referral payout only after server-side eligibility.

## 5.15 NotificationsScreen.kt

-   Account/security notifications.
-   Sharing paused/started.
-   Data cap reached.
-   Reward settled.
-   Withdrawal updates.
-   Policy/maintenance notices.
-   Read/unread states.

## 5.16 SupportScreen.kt

-   FAQ.
-   Create support ticket.
-   Category, description and optional attachment.
-   Ticket history/status.
-   Abuse or suspicious activity reporting shortcut.
-   Do not attach sensitive traffic payloads.

## 5.17 ProfileScreen.kt

-   User profile.
-   Email verification.
-   Country/region.
-   Account status.
-   Edit allowed profile fields.
-   Logout.
-   Delete account request with confirmation and retention disclosure.

## 5.18 SecurityScreen.kt

-   Active sessions/devices.
-   Sign out other sessions.
-   Password change.
-   2FA if supported.
-   Recent security events.
-   Revoke device/node.
-   Report compromised account.

## 5.19 SettingsScreen.kt

-   Theme.
-   Language.
-   Notification preferences.
-   Privacy preferences.
-   Data usage preferences.
-   About/version.
-   Terms, privacy and acceptable-use links.

## 5.20 Ads placement

-   Ads only in non-critical screens/areas where policy permits.
-   Never show ads over sharing consent, start/stop controls, payout
    confirmation, authentication, safety warnings or error dialogs.
-   Ads must not look like system controls.
-   Provide consent and privacy controls required by ad network and
    applicable law.
-   All ad integration code in `Ads.kt` only; screens call a clean
    interface.
-   Test ad IDs in debug builds; production IDs supplied later by owner
    through secure config.

------------------------------------------------------------------------

# 6. Business Web Dashboard --- screens and features

Use responsive Next.js dashboard. Every page/major screen should have
its own file named after the screen, e.g. `OverviewPage.tsx`,
`UsagePage.tsx`. Shared components must remain separate.

## 6.1 Public marketing pages

-   Landing page: product explanation, transparent business model,
    approved use cases.
-   How it works.
-   Provider information.
-   Business solutions.
-   Developer/API page.
-   Pricing page (configurable, no invented final prices).
-   Trust, safety and compliance.
-   FAQ.
-   Contact/support.
-   Terms of Service, Privacy Policy, Acceptable Use Policy.

No misleading claim such as "100% anonymous", "unlimited", "risk-free",
"guaranteed earnings" or "works everywhere".

## 6.2 Authentication

-   Business sign up.
-   Sign in.
-   Email verification.
-   Password reset.
-   2FA.
-   Organization creation.
-   Invite team members.
-   RBAC roles: Owner, Admin, Billing, Developer, Read-only.

## 6.3 OverviewPage.tsx

-   Account verification status.
-   Available balance/credit.
-   Current spend.
-   Data usage.
-   Active jobs/sessions.
-   Success/error rate.
-   Usage trend chart.
-   Alerts and account notices.

## 6.4 NetworkAccessPage.tsx

-   Approved network access products/regions only where available.
-   Availability indicator based on real live inventory.
-   No fake country/node availability.
-   Allowed concurrency and rate limits.
-   Customer's permitted use case.
-   Start/stop job.
-   Clear policy and restrictions.

## 6.5 CreateJobPage.tsx

-   Job name.
-   Approved use-case selection.
-   Target domain(s) or customer-owned/authorized destination.
-   Request type/method restrictions.
-   Rate/concurrency limits.
-   Schedule and expiry.
-   Data cap / spend cap.
-   Compliance confirmation.
-   Preflight validation.
-   Job must be blocked until customer verification and policy checks
    pass.

## 6.6 JobsPage.tsx and JobDetailsPage.tsx

-   Job status.
-   Created by.
-   Approved target scope.
-   Usage and spend.
-   Start/pause/stop.
-   Failure details without exposing provider personal information.
-   Audit history.
-   Export report.

## 6.7 UsagePage.tsx

-   Total data transferred.
-   Ingress/egress definition.
-   Estimated vs settled usage.
-   Date filters.
-   Per-job usage.
-   Download CSV.
-   Billing reconciliation references.

## 6.8 BillingPage.tsx

-   Balance.
-   Add funds via configured payment provider.
-   Transactions.
-   Invoices/receipts.
-   Refund requests.
-   Spending limits.
-   Low-balance alerts.
-   Payment methods via tokenized provider references.
-   Do not store raw card data.

## 6.9 ApiKeysPage.tsx

-   Create/revoke API key.
-   Key shown only once.
-   Key scopes and permissions.
-   Expiration.
-   Last used timestamp.
-   IP allowlist optional.
-   Rate limits.
-   Rotation guidance.
-   Never show complete secret again after creation.
-   Store only secure hash where feasible; use a suitable secret
    management design.

## 6.10 DevelopersPage.tsx

-   API quick start.
-   OpenAPI reference.
-   Authentication guide.
-   Usage examples.
-   Error codes.
-   Webhook setup.
-   Sandbox environment.
-   Versioning/deprecation policy.
-   SDK roadmap.

## 6.11 TeamSettingsPage.tsx

-   Members.
-   Invitations.
-   Roles/permissions.
-   Organization profile.
-   Security settings.
-   2FA enforcement option.

## 6.12 SupportPage.tsx

-   Ticket creation/history.
-   Billing issue.
-   Technical issue.
-   Abuse/compliance inquiry.
-   Service status link.

------------------------------------------------------------------------

# 7. Developer API

Provide versioned REST API under `/api/v1`. Generate OpenAPI
documentation.

Suggested endpoints (final schema must be designed consistently):

## Authentication and organization

-   `POST /api/v1/auth/register`
-   `POST /api/v1/auth/login`
-   `POST /api/v1/auth/refresh`
-   `POST /api/v1/auth/logout`
-   `GET /api/v1/organization`
-   `GET /api/v1/organization/members`

## Jobs

-   `POST /api/v1/jobs`
-   `GET /api/v1/jobs`
-   `GET /api/v1/jobs/{jobId}`
-   `POST /api/v1/jobs/{jobId}/start`
-   `POST /api/v1/jobs/{jobId}/pause`
-   `POST /api/v1/jobs/{jobId}/stop`

## Usage and billing

-   `GET /api/v1/usage`
-   `GET /api/v1/usage/{jobId}`
-   `GET /api/v1/billing/balance`
-   `GET /api/v1/billing/transactions`
-   `GET /api/v1/billing/invoices`

## API keys and webhooks

-   `POST /api/v1/api-keys`
-   `GET /api/v1/api-keys`
-   `DELETE /api/v1/api-keys/{keyId}`
-   `POST /api/v1/webhooks`
-   `GET /api/v1/webhooks`
-   `DELETE /api/v1/webhooks/{webhookId}`

### API security

-   Scoped API keys.
-   Short-lived user access tokens.
-   Rate limiting per account/key/IP.
-   Request size limits.
-   Idempotency keys for create/payment operations.
-   Strict input validation.
-   Audit events.
-   Consistent error schema.
-   Pagination.
-   API versioning.
-   Webhook HMAC signature, timestamp and replay protection.
-   No secrets in logs.
-   No endpoint that grants unrestricted arbitrary proxy access.

------------------------------------------------------------------------

# 8. Admin and Operations Console

Admin console separate protected route and preferably separate
deployment boundary.

Screens:

1.  `AdminOverviewPage.tsx` --- platform health, online nodes, active
    customers, usage and alerts.
2.  `ProvidersPage.tsx` --- provider search, status, consent state, node
    health, suspend/reinstate.
3.  `ProviderDetailsPage.tsx` --- device list, metering summary, payout
    status, audit events.
4.  `BusinessesPage.tsx` --- business verification and account status.
5.  `BusinessDetailsPage.tsx` --- verification, jobs, billing, API
    usage, risk flags.
6.  `AbuseCasesPage.tsx` --- reports, severity, evidence metadata,
    actions and case history.
7.  `PayoutsPage.tsx` --- payout review, approval workflow, failed
    payouts and reconciliation.
8.  `LedgerPage.tsx` --- immutable transaction search and
    reconciliation.
9.  `PricingConfigPage.tsx` --- pricing/reward configuration with
    approval and audit log.
10. `SystemHealthPage.tsx` --- service status, queue depth, gateway
    health and error rates.
11. `AuditLogsPage.tsx` --- searchable append-only audit records.
12. `SupportAdminPage.tsx` --- support tickets and internal notes.
13. `PolicyConfigPage.tsx` --- allow/deny policy configuration with
    change review.

Admin actions must be permission-gated, logged, and where high impact,
require two-person approval. Do not create a universal admin bypass or
hidden backdoor.

------------------------------------------------------------------------

# 9. Backend domain modules

Keep modules separate and testable:

-   `AuthModule`
-   `UsersModule`
-   `OrganizationsModule`
-   `ProviderDevicesModule`
-   `ConsentModule`
-   `NodeRegistryModule`
-   `NodeHeartbeatModule`
-   `SchedulerModule`
-   `TrafficGatewayModule`
-   `PolicyEngineModule`
-   `JobsModule`
-   `MeteringModule`
-   `LedgerModule`
-   `WalletModule`
-   `BillingModule`
-   `PayoutsModule`
-   `ApiKeysModule`
-   `WebhooksModule`
-   `NotificationsModule`
-   `SupportModule`
-   `AbuseModule`
-   `ComplianceModule`
-   `AdminModule`
-   `AuditModule`
-   `HealthModule`
-   `ConfigModule`

Har module ka controller/service/repository/DTO/schema/test alag
rakhein. Business rules controllers mein na likhein.

------------------------------------------------------------------------

# 10. Database design

PostgreSQL migrations ke zariye schema banayein. Minimum entities:

-   `users`
-   `user_sessions`
-   `organizations`
-   `organization_members`
-   `provider_profiles`
-   `provider_devices`
-   `provider_consents`
-   `provider_node_sessions`
-   `node_heartbeats`
-   `provider_usage_caps`
-   `business_verifications`
-   `business_jobs`
-   `job_targets`
-   `job_events`
-   `metering_events`
-   `usage_summaries`
-   `wallets`
-   `ledger_transactions`
-   `reward_rules`
-   `billing_accounts`
-   `payment_transactions`
-   `invoices`
-   `payout_methods` (tokenized references only)
-   `payout_requests`
-   `api_keys`
-   `webhook_endpoints`
-   `webhook_deliveries`
-   `support_tickets`
-   `abuse_reports`
-   `compliance_cases`
-   `audit_logs`
-   `notification_records`
-   `system_config`

### Database rules

-   UUID/ULID identifiers.
-   UTC timestamps.
-   Money ke liye floating point use na karein; integer minor units ya
    exact decimal type use karein.
-   Ledger append-only.
-   Foreign keys and indexes.
-   Unique constraints for idempotency.
-   Soft delete only where legally appropriate; privacy
    deletion/retention policy separately implement ho.
-   Sensitive fields encrypted at rest where appropriate.
-   Migration rollback/forward strategy documented.
-   Seed data sirf development environment mein.

------------------------------------------------------------------------

# 11. Rewards, credits, cash and pricing

Provider ne **credits aur real-money payout dono** earn karne hain,
lekin dono ko alag balances aur ledger entries mein track karein.

-   Credits aur cash ko automatically equivalent na samjhein.
-   Reward rate backend-configurable ho; source code mein fixed fake
    rate na ho.
-   Reward calculation verified eligible bytes, region/network quality,
    demand, fraud checks aur platform policy par depend kar sakti hai.
-   Provider ko estimate aur finalized reward ka difference explain ho.
-   Customer pricing aur provider reward rules alag configurable models
    hon.
-   Gross revenue, platform fee, provider reward, taxes/fees aur net
    margin accounting clear ho.
-   Payout minimum, supported countries, fees aur processing times
    configurable hon.
-   Payout provider integration available na ho to payout feature ko
    `manual review / prototype` mark karein; fake successful payment na
    dikhayein.
-   Financial ledger transaction atomic aur idempotent ho.
-   Chargebacks/refunds ke liye reversal entries banayein; purane ledger
    records edit/delete na karein.

------------------------------------------------------------------------

# 12. Security, privacy and compliance

Security launch blocker hai, optional enhancement nahi.

## 12.1 Provider protection

-   Sharing default OFF.
-   Clear, affirmative opt-in.
-   Pause/stop instantly.
-   Data/bandwidth/time caps.
-   Provider personal data/files/contacts ko access na karein.
-   No silent background traffic.
-   Device revocation.
-   Provider IP/location ko customer ke saamne expose na karein.
-   Provider identity/location data ko minimum necessary level par
    process karein.
-   User-facing explanation ke baghair traffic category ya data use na
    badlein.

## 12.2 Business verification and abuse controls

-   Business identity verification before live network access.
-   Use-case declaration.
-   Domain/target authorization evidence where required.
-   Destination allowlist or reviewed target policy.
-   Protocol/method/port restrictions.
-   Concurrency and request-rate limits.
-   Per-customer spend/data caps.
-   Risk scoring and anomaly alerts.
-   Abuse reporting contact.
-   Emergency customer/node suspension.
-   Repeat offender offboarding.
-   Documented incident response and evidence preservation.

## 12.3 Privacy

-   Data minimization.
-   Clear privacy notice.
-   Retention schedule.
-   User data export/delete workflow subject to legal retention.
-   Encrypt data in transit and at rest.
-   Avoid storing request bodies or page content unless strictly
    necessary and explicitly justified.
-   Logs should avoid credentials, tokens, payment details and sensitive
    payloads.
-   Access to sensitive records audited.
-   No sale of provider personal information.

## 12.4 Legal and operational launch gate

Before public launch, obtain qualified legal/compliance review for each
operating country, including telecom/ISP contract restrictions,
privacy/data protection, consumer protection, payment/payout, tax,
sanctions and cross-border data transfer requirements. Confirm that
provider ISP terms permit the intended sharing/resale. Do not assume a
provider's ordinary home internet plan permits commercial resale. Do not
claim legal approval or regulatory licensing unless independently
verified.

------------------------------------------------------------------------

# 13. Notifications and email

Events:

-   Welcome and email verification.
-   New device sign-in.
-   Sharing started/paused/stopped.
-   Data cap reached.
-   Node disconnected.
-   Reward finalized.
-   Withdrawal submitted/approved/rejected/paid.
-   Business verification updates.
-   Customer low balance.
-   Job completed/failed.
-   API key created/revoked.
-   Abuse/compliance action.
-   Security alerts.

Email/SMS/push provider must be configurable. Do not hardcode paid
provider credentials. In local development use console/mock delivery.

------------------------------------------------------------------------

# 14. UI/UX design system

Design premium, clean, modern fintech/network-infrastructure product
jaisa ho --- cluttered gaming UI nahi.

## Android design

-   Material 3.
-   Consistent spacing scale.
-   Clear typography hierarchy.
-   Accessible contrast.
-   Touch targets at least platform-recommended size.
-   Bottom navigation: Home, Usage, Earnings, Profile (adjust if
    navigation research supports better).
-   Sharing status prominent but not confusing.
-   Red/destructive style only for stop/revoke actions.
-   No fake live counters.
-   Charts have labels and accessible summaries.
-   Dark and light themes.
-   Skeleton loading, empty states, retry states.

## Web design

-   Desktop-first dashboard, fully responsive.
-   Left navigation sidebar.
-   Top bar with organization selector, notifications and profile.
-   Tables with search/filter/sort/pagination.
-   Clear status chips.
-   Charts with date range controls.
-   Destructive actions require confirmation.
-   Billing and usage data should be precise and auditable.
-   Avoid displaying provider-identifying personal information.

## Shared UX rules

-   Consistent design tokens.
-   Reusable buttons, fields, cards, dialogs, tables and charts.
-   Form validation both client and server side.
-   Error messages explain next step.
-   Never show success before server confirms.
-   Empty states explain how to proceed.
-   Confirm irreversible actions.
-   Keyboard navigation for web.
-   Screen-reader semantics.

------------------------------------------------------------------------

# 15. Ads implementation

Create exactly one dedicated Android ads integration file:

`Ads.kt`

Responsibilities:

-   Initialize ad SDK safely.
-   Provide reusable banner/native/interstitial interfaces only where
    allowed.
-   Use test IDs in debug builds.
-   Read production IDs from secure build config.
-   Respect consent and privacy settings.
-   Handle no-fill/network errors.
-   Never block core functionality if ad service fails.
-   Never show ads during consent, sharing control, payout,
    authentication or critical security flows.
-   Do not add ads to business dashboard/API.
-   Add clear comments showing where owner can replace test IDs.
-   If no ad network is selected yet, implement a no-op interface and
    document the exact integration point; do not invent credentials.

------------------------------------------------------------------------

# 16. GitHub repository structure

Suggested monorepo:

``` text
bandwidthhub/
  android-provider/
    app/
      src/main/java/<package>/
        presentation/
          splash/SplashScreen.kt
          onboarding/OnboardingScreen.kt
          auth/SignInScreen.kt
          auth/SignUpScreen.kt
          dashboard/DashboardScreen.kt
          sharing/SharingConsentScreen.kt
          sharing/SharingSettingsScreen.kt
          device/DeviceStatusScreen.kt
          usage/UsageScreen.kt
          earnings/EarningsScreen.kt
          wallet/WalletScreen.kt
          wallet/WithdrawScreen.kt
          referral/ReferralScreen.kt
          notifications/NotificationsScreen.kt
          support/SupportScreen.kt
          profile/ProfileScreen.kt
          security/SecurityScreen.kt
          settings/SettingsScreen.kt
          components/
        domain/
        data/
        ads/Ads.kt
      src/test/
  backend/
    src/modules/
    test/
  business-dashboard/
    app/
    components/
    lib/
  admin-console/
    app/
    components/
  docs/
    architecture/
    api/
    security/
    operations/
  infra/
    docker/
  .github/
    workflows/
      android-release.yml
      ci.yml
  README.md
  PROMPT.md
  .gitignore
```

Actual package and framework structure project ke mutabiq adjust ho
sakti hai, lekin screen-per-file aur `Ads.kt` rule lazmi hai.

------------------------------------------------------------------------

# 17. Keystore and Android signing --- mandatory

## 17.1 Keystore create karna

-   Ek release keystore generate karein,
    e.g. `bandwidthhub-release.keystore`.
-   Store password exactly: `khanioo`.
-   Alias ko stable naam dein, e.g. `bandwidthhub`; create hone ke baad
    bina owner approval change na karein.
-   Key password ko stable rakhein aur documented karein. Agar tooling
    same password allow karti ho to `khanioo` use karein; warna owner ko
    exact chosen value aur reason batayein, aur usay kabhi change na
    karein.
-   Keystore ko repository ke bahar secure location par backup karein.
-   `.gitignore` mein `*.keystore`, `*.jks`, `keystore.properties`,
    local secrets aur signing files add karein.
-   Keystore file ko GitHub par upload/commit na karein.

## 17.2 GitHub Actions Secrets

GitHub repository → Settings → Secrets and variables → Actions mein ye
secrets configure karne ke liye README mein Roman Urdu instructions
dein:

-   `KEYSTORE_BASE64` --- keystore file ka Base64 content.
-   `KEYSTORE_PASSWORD` --- `khanioo`.
-   `KEY_ALIAS` --- generated alias.
-   `KEY_PASSWORD` --- actual configured key password.

Workflow: 1. Secrets validate kare. 2. `KEYSTORE_BASE64` decode karke
runner ke temporary secure path par keystore restore kare. 3. Signing
config environment se load kare. 4. Release APK/AAB build kare (APK
required; AAB optional). 5. Fingerprints diagnostic step mein print
karein, magar password/secret kabhi print na ho. 6. Temporary keystore
file cleanup kare. 7. Build failure par release publish na kare.

Agar secret missing ho to workflow clear error de; unsigned release APK
ko signed production APK keh kar upload na kare.

## 17.3 SHA fingerprints

Task completion par actual keystore se SHA-1 aur SHA-256 generate karein
aur final report mein dein. Agar build environment mein key
generate/inspect nahi ho saka to clearly `NOT GENERATED` likhein; fake
fingerprint kabhi na dein.

------------------------------------------------------------------------

# 18. GitHub Actions --- APK release workflow

Create `.github/workflows/android-release.yml`.

Requirements:

1.  Trigger on push to configured main/release branch and version tags
    such as `v*`.
2.  Build only after lint, tests and required checks pass.
3.  Use pinned/stable actions and least-privilege `permissions`.
4.  Set up required JDK/Android SDK/Gradle.
5.  Restore signing keystore from GitHub Secrets.
6.  Build signed release APK.
7.  APK filename version include kare, e.g. `BandwidthHub-v1.0.0.apk`.
8.  Version name/code Gradle project se read hon; version tag and app
    version mismatch ho to fail ya documented rule apply ho.
9.  Create/update GitHub Release with version tag and release notes.
10. Upload APK asset.
11. Release creation ke baad GitHub API se releases enumerate karein,
    correct repository/app release family verify karein, newest 2 ko
    preserve karein aur sirf older releases plus their assets delete
    karein.
12. Draft/prerelease handling explicitly define karein. Recommended:
    latest 2 published stable releases preserve hon; drafts/prereleases
    ko stable release count mein include na karein, jab tak owner policy
    kuch aur na kahe.
13. Deletion step idempotent ho aur GitHub token ko sirf required
    permissions dein.
14. Failed build par existing releases delete na hon.
15. Workflow logs mein secrets, keystore bytes, API tokens ya passwords
    kabhi expose na hon.
16. README mein push/tag/release process explain karein.

**Retention target: exactly latest 2 published stable releases.** Is ka
matlab latest do versioned releases aur un ke APK assets available
rahenge; teesri nayi stable release publish hone par sab se purani
stable release delete ho jayegi.

------------------------------------------------------------------------

# 19. Testing strategy

## Android

-   Unit tests for ViewModels and domain use cases.
-   Consent default OFF test.
-   Pause/stop immediately disables forwarding test.
-   Data cap enforcement test.
-   Offline and retry tests.
-   Authentication/session expiry tests.
-   UI tests for key flows.
-   Accessibility checks.
-   Ads no-op/test mode checks.

## Backend

-   Unit tests for policy engine, scheduler, metering and ledger.
-   Integration tests with PostgreSQL.
-   Idempotency and duplicate event tests.
-   RBAC authorization tests.
-   API key scope and revocation tests.
-   Rate limit tests.
-   Abuse policy tests.
-   Payout state machine tests.
-   Audit logging tests.

## Web

-   Component tests.
-   API integration tests.
-   Role permission tests.
-   Form validation tests.
-   Responsive smoke tests.

## End-to-end acceptance tests

1.  Provider account create karta hai.
2.  Consent default OFF rehti hai.
3.  Provider explicit consent ke baad sharing enable karta hai.
4.  Provider cap set karta hai.
5.  Business account verification ke baghair live request block hoti
    hai.
6.  Verified business approved job submit karta hai.
7.  Policy engine request approve/block karta hai.
8.  Eligible node select hota hai.
9.  Metering verified usage event record karta hai.
10. Ledger customer debit aur provider reward credit karta hai.
11. Provider app updated usage/reward show karti hai.
12. Provider sharing stop karta hai aur forwarding band hoti hai.
13. Withdrawal request pending/review/paid states correctly handle karti
    hai.
14. Admin action audit log mein record hota hai.
15. GitHub workflow signed APK release karta hai aur latest 2 releases
    retention verify hoti hai.

------------------------------------------------------------------------

# 20. Observability and operations

-   Structured logs with correlation/request IDs.
-   Metrics: API latency, error rate, active nodes, node disconnects,
    queued jobs, metering lag, ledger settlement lag, payout failures.
-   Health/readiness endpoints.
-   Alerts for unusual traffic, fraud signals, sudden usage spikes and
    system failures.
-   Backups with restore tests.
-   Database migration and rollback plan.
-   Incident response runbook.
-   Key rotation runbook.
-   Provider/customer suspension and emergency network shutdown runbook.
-   Retention and deletion jobs.
-   Status page only if operationally supported.

------------------------------------------------------------------------

# 21. Development phases and deliverables

Agent phases ko order mein complete kare. Har phase ke end par
tests/build results aur known limitations report kare.

## Phase 0 --- Repository audit and technical plan

-   Existing repository inspect.
-   Stack and dependency audit.
-   Architecture diagram.
-   Data flow diagram.
-   Security threat model.
-   Screen inventory.
-   API inventory.
-   Risk/blocker list.
-   Cost assumptions and free-tier limitations.

## Phase 1 --- UI prototype and design system

-   Android screens with realistic mock data.
-   Business dashboard screens.
-   Admin console shell.
-   Shared components and theme.
-   Navigation and form validation.
-   Mock data clearly marked.
-   No fake live network or payout claims.

## Phase 2 --- Authentication and account roles

-   Provider auth.
-   Business auth.
-   Admin RBAC.
-   Email verification.
-   Session management.
-   Secure token handling.

## Phase 3 --- Provider consent and device management

-   Consent flow.
-   Sharing OFF by default.
-   Device registration.
-   Node heartbeat prototype.
-   Pause/stop and caps.
-   Device revocation.

## Phase 4 --- Business dashboard and API

-   Organization management.
-   Verification workflow.
-   API key management.
-   Job creation and controls.
-   OpenAPI documentation.
-   Sandbox mode.

## Phase 5 --- Metering, wallet and ledger

-   Trusted metering prototype.
-   Usage events.
-   Idempotent ledger.
-   Credits and cash balances.
-   Customer billing calculations.
-   Reconciliation.

## Phase 6 --- Controlled network gateway prototype

-   Build only for authorized test devices/networks.
-   Use explicit allowlisted test destinations.
-   No unrestricted relay.
-   Secure outbound node connection.
-   Rate/concurrency/data caps.
-   End-to-end usage verification.
-   Emergency stop.
-   Mark production gaps clearly.

## Phase 7 --- Payout and notifications

-   Payout state machine.
-   Payment-provider sandbox integration if configured.
-   Notifications.
-   Support tickets.
-   Failed transaction handling.

## Phase 8 --- Security and compliance hardening

-   Threat model review.
-   Abuse simulation.
-   Privacy review.
-   RBAC audit.
-   Pen-test checklist.
-   Legal/ISP approval checklist.
-   Launch blockers.

## Phase 9 --- CI/CD and release

-   GitHub Actions.
-   Keystore generation and safe handling.
-   Signed APK.
-   SHA-1/SHA-256.
-   Release notes.
-   Latest-two-release cleanup.
-   Reproducible build notes.

## Phase 10 --- Final verification and handover

-   Clean build.
-   Full test report.
-   APK output.
-   Version details.
-   SHA fingerprints.
-   Keystore alias/password handling instructions.
-   GitHub Secrets setup guide in Roman Urdu.
-   Architecture and deployment docs.
-   Known limitations.
-   Manual steps owner must perform.
-   Production readiness assessment.

------------------------------------------------------------------------

# 22. Acceptance criteria --- project complete kab samjha jayega

Project ko complete tabhi mark karein jab:

-   [ ] VPN product ka koi feature ya UI maujood na ho.
-   [ ] Android app ke tamam required screens separate named files mein
    hon.
-   [ ] Ads integration `Ads.kt` mein isolated ho.
-   [ ] Provider sharing default OFF ho.
-   [ ] Explicit consent ke baghair koi provider traffic forward na ho.
-   [ ] Pause/stop/revoke reliably forwarding stop kare.
-   [ ] Data/bandwidth/time caps enforce hon.
-   [ ] Business verification aur acceptable-use checks hon.
-   [ ] Unrestricted anonymous relay available na ho.
-   [ ] Customer job lifecycle implemented ho.
-   [ ] Trusted metering and idempotent ledger tested hon.
-   [ ] Credits aur cash balances separate hon.
-   [ ] Payout workflow real integration ya clearly marked
    sandbox/manual mode mein ho.
-   [ ] Business dashboard and developer API functional hon.
-   [ ] Admin RBAC and audit logs hon.
-   [ ] Abuse report, suspension and incident response workflows hon.
-   [ ] Privacy, retention and deletion documentation ho.
-   [ ] Android tests/build pass hon.
-   [ ] Backend tests pass hon.
-   [ ] Web tests/build pass hon.
-   [ ] Signed APK actual keystore se build ho.
-   [ ] Keystore repository mein commit na hua ho.
-   [ ] GitHub Actions workflow signed APK Release mein upload kare.
-   [ ] Latest 2 stable releases retention test pass ho.
-   [ ] SHA-1 and SHA-256 actual keystore se report hon.
-   [ ] README and Roman Urdu setup instructions complete hon.
-   [ ] Production limitations and legal/ISP approval blockers clearly
    documented hon.

------------------------------------------------------------------------

# 23. Final handover report --- user ko kya dena hai

Task complete hone par Roman Urdu mein concise magar complete report
dein:

1.  Kya kya complete hua.
2.  Android APK ka exact path/artifact/release link.
3.  App package/application ID.
4.  Version name aur version code.
5.  Build variant aur build date.
6.  SHA-1 fingerprint.
7.  SHA-256 fingerprint.
8.  Keystore filename aur alias.
9.  Confirm karein ke password `khanioo` set hai --- password ko logs ya
    public docs mein expose na karein.
10. GitHub Secrets mein keystore safely save karne ka step-by-step
    tareeqa.
11. GitHub Actions workflow ka path aur kaise trigger hota hai.
12. Confirm karein ke latest 2 stable releases retention test pass hua.
13. Backend/dashboard/API ka run/deploy method.
14. Test results.
15. Known bugs/limitations.
16. Production launch se pehle legal, ISP, payment aur security
    approvals ki checklist.
17. Jo kaam complete nahi hua usay clearly incomplete likhein. Koi
    fabricated success, fake URL, fake fingerprint, fake payment ya fake
    production readiness claim na karein.

------------------------------------------------------------------------

# 24. Agent ka execution discipline

-   Pehle repository inspect karein; existing user code delete ya
    overwrite na karein.
-   Har major phase se pehle short plan dein.
-   Changes small, modular aur reviewable rakhein.
-   Har screen ka code us screen ke naam wali file mein rakhein.
-   Har API endpoint ke liye validation, authorization aur tests hon.
-   Secrets ko source code mein kabhi na likhein.
-   Mock data ko live data ke taur par present na karein.
-   External service credentials unavailable hon to integration
    interface + sandbox/mock implementation banayein aur missing setup
    clearly document karein.
-   User se approval ke baghair paid service ya real payout enable na
    karein.
-   Build/test fail ho to failure chhupayein nahi; root cause aur fix
    report karein.
-   Production network launch tab tak na karein jab tak provider ISP
    permissions, applicable legal requirements, customer verification,
    abuse controls aur operational security review complete na ho.
-   Final task tabhi complete declare karein jab acceptance checklist ka
    har item `PASS`, `NOT APPLICABLE` with reason, ya `BLOCKED` with
    explanation ho.

**Final product ka core principle:** Provider ki informed consent,
business customer ki verification, restricted legitimate traffic,
accurate metering, transparent rewards, strong abuse prevention aur
auditable accounting. VPN product nahi banana.
