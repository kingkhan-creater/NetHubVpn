# BandwidthHub — Opt-In Residential Bandwidth Marketplace

BandwidthHub ek **consent-first residential bandwidth marketplace** hai (ye koi VPN app nahi hai — is mein `VpnService` ya consumer VPN UI bilkul shamil nahi hai).

## Project Components

1. **Android Provider App (`/app`)** — Kotlin + Jetpack Compose + Material 3 + Firebase (`nethubvip`) + Room + DataStore + Credential Manager Google Sign-In.
   - Har screen alag Kotlin file mein hai (`DashboardScreen.kt`, `SharingConsentScreen.kt`, `WithdrawScreen.kt`, waghera).
   - Ads code sirf `app/src/main/java/com/example/ads/Ads.kt` mein isolated hai (debug builds mein Google test banner ID chalta hai).
2. **Backend Control Plane (`/backend`)** — Node.js modular services (`PolicyEngine`, `Scheduler`, `MeteringLedgerService`, `PayoutStateMachine`, `RBAC`) + PostgreSQL migration (`backend/migrations/001_initial_schema.sql`) + OpenAPI spec (`backend/openapi.yaml`).
3. **Business Web Dashboard (`/business-dashboard`)** — Next.js + TypeScript dashboard (Landing, Overview, Network Access, Create Job, Jobs, Usage, Billing, API Keys, Developers, Team Settings, Support).
4. **Admin & Operations Console (`/admin-console`)** — Separate permissioned Next.js console (Providers, Businesses, Abuse Cases, Payouts, Ledger, Pricing, Health, Audit Logs, Support, Policy Config) with RBAC + Two-Person Approval.

---

## Roman Urdu Setup & Operations Guide

### 1. Android Upload Keystore ka Backup Aur Safety Rules
- Release keystore `.signing/bandwidthhub-release.keystore` par generate kiya gaya hai (alias: `upload`).
- `.gitignore` mein `*.keystore`, `*.jks`, `.signing/` aur secret files block kiye gaye hain. **Is keystore ko kabhi GitHub par commit/push na karein.**
- Keystore file ka ek offline encrypted backup (USB / password manager vault) zaroor rakh lein aur apna set kiya hua store/key password mehfooz jagah save karein.

### 2. GitHub Secrets Kaise Add Karein (Release Workflow Ke Liye)
1. Apni `.signing/bandwidthhub-release.keystore` file ko Base64 mein convert karein:
   ```bash
   base64 -w 0 .signing/bandwidthhub-release.keystore > keystore.b64.txt
   ```
2. GitHub par apni repository kholein: **Settings → Secrets and variables → Actions → New repository secret**.
3. Ye 4 secrets exact naamon se add karein:
   - `KEYSTORE_BASE64`: `keystore.b64.txt` ka poora content paste karein (aur baad mein local `keystore.b64.txt` delete kar dein).
   - `KEYSTORE_PASSWORD`: apna configure kiya hua keystore password.
   - `KEY_ALIAS`: `upload`
   - `KEY_PASSWORD`: apna configure kiya hua key password.
4. *(Optional)* Production Ads ke liye secret add karein:
   - `BANDWIDTHHUB_PROD_BANNER_AD_ID`: apna live AdMob Banner Unit ID (debug builds mein automatically test ad ID use hota hai).

### 3. Push, Tag Aur Automatic APK Release (Latest 2 Releases Retention)
- **Important (GitHub Push Fix):** AI Studio GitHub App ko `workflows` permission na hone ki wajah se dono workflow files (`android-release.yml` aur `ci.yml`) `github-workflows-templates/` folder mein rakhi gayi hain taa-ke repo cleanly push ho jaye. Push karne ke baad GitHub par inhein activate karne ke liye `github-workflows-templates/*.yml` ko `.github/workflows/` mein move kar dein:
  - **GitHub Website par:** **Add file → Create new file** → naam `.github/workflows/android-release.yml` (aur `ci.yml`) rakh kar `github-workflows-templates/` wali files ka content paste aur commit karein.
  - **Ya local terminal par:**
    ```bash
    mkdir -p .github/workflows && mv github-workflows-templates/*.yml .github/workflows/
    git add .github/workflows && git commit -m "Enable GitHub Actions workflows" && git push
    ```
- Active workflow path: `.github/workflows/android-release.yml`
- Jab aap tag push karte hain (maslan `v1.0.0`) jo `app/build.gradle.kts` ke `versionName` se match kare:
  ```bash
  git tag v1.0.0
  git push origin v1.0.0
  ```
- GitHub Actions pehle tests verify karta hai, phir `KEYSTORE_BASE64` decode karke signed APK (`BandwidthHub-v1.0.0.apk`) build karta hai, aur GitHub Release publish karta hai.
- Release publish hone ke baad workflow **sirf latest 2 published stable releases** rakhta hai; teesri nayi release publish hone par sab se purani stable release aur us ke APK assets automatically delete ho jate hain (drafts/prereleases ko touch nahi kiya jata).

### 4. Local Backend, Dashboards Aur Android Build Chalana
- **Android Debug / Tests:**
  ```bash
  ./gradlew :app:testDebugUnitTest
  ```
- **Android Signed Release APK (local build):**
  ```bash
  KEYSTORE_PATH="$PWD/.signing/bandwidthhub-release.keystore" \
  STORE_PASSWORD="<YOUR_PASSWORD>" \
  KEY_PASSWORD="<YOUR_PASSWORD>" \
  ./gradlew :app:assembleRelease
  ```
- **Backend + PostgreSQL + Redis (Docker Compose):**
  ```bash
  docker compose -f infra/docker/docker-compose.yml up --build
  ```
- **Business Dashboard (Port 3000) & Admin Console (Port 3001):**
  ```bash
  cd business-dashboard && npm install && npm run dev
  cd admin-console && npm install && npm run dev
  ```
- **Unit Tests (Backend / Web / Firestore Rules):**
  ```bash
  node --test backend/test/core.test.js
  node --test business-dashboard/test/dashboard.test.js
  node --test admin-console/test/admin.test.js
  ```

### 5. Firebase (`nethubvip`) Console Checklist
- Android Google Sign-In (`CredentialManager`) ke liye Firebase Console → Project **`nethubvip`** → Project Settings → Your Apps mein debug aur release **SHA-1 / SHA-256** fingerprints verified rakhain aur Google Sign-In provider enabled rakhein.
