# Security, Privacy & OWASP MASVS Audit — Hotel AI OS

## 1. Executive Summary
This assessment evaluates **Hotel AI OS** against **OWASP MASVS** domains (`STORAGE`, `CRYPTO`, `AUTH`, `NETWORK`, `PLATFORM`, `CODE`, `RESILIENCE`, `PRIVACY`). Critical on-device privacy and backup exposures were remediated during this audit, but the app **cannot** pass commercial multi-user security approval without server-side authentication, tenant isolation, encrypted PII storage, and release-build hardening.

## 2. Remediated Findings (Fixed in Code)

| Severity | Finding | Remediation Applied | Status |
|---|---|---|---|
| **P0** | **Guest AI Concierge PII Leakage:** Concierge chat previously shared property-wide operational context (other guests' names/allergies, revenue, GSTIN, maintenance, KOTs, arrivals/departures). | Added `buildConciergeContextSnapshot(conciergeRoomNumber)` in `HotelRepository.kt` to pass strictly public property info, menu, attractions, and only the active room's own guest/Wi-Fi data, plus explicit prompt privacy guard. | **Remediated** (code-audited) |
| **P0** | **Android Backup Extraction Risk:** `android:allowBackup="true"` permitted ADB/cloud backup extraction of plaintext Room DB and DataStore guest PII. | Set `android:allowBackup="false"` in `AndroidManifest.xml:9`. | **Verified** (manifest) |
| **P1** | **Unenforced Role-Based Access Control:** Role selector existed in UI without guarding ViewModel mutation endpoints or AI ops-preview executions. | Added `guardWrite(allowedRoles, ...)` across all mutating `HotelViewModel` methods and `confirmAndExecuteOpsPreview()` with strict `StaffRole` sets (owner-only demo reset, management-only rates/config/mapping/promos, finance-only refunds/settlements). | **Remediated** (code-audited + hierarchy unit-tested) |
| **P1** | **Mutable Audit Log Rows:** `AuditDao` used `OnConflictStrategy.REPLACE`, allowing silent overwriting of audit entries. | Changed to `OnConflictStrategy.IGNORE` in `Daos.kt`. | **Remediated** (code-audited) |
| **P1** | **Hardcoded Wi-Fi Password Fallback:** `RoomsSheets.kt` fell back to `"HGH-Stay-2026!"` when config lacked a password. | Replaced with `"Not configured"`. | **Remediated** (code-audited) |
| **P1** | **Weak Non-Unique Reference/Idempotency Codes:** 4-digit `.random()` and modulo timestamp suffixes risked collisions and guessability. | Upgraded to UUID-based suffixes in `HotelRepository.kt` and `ChannelManagerController.kt`. | **Verified** (collision test: 300/300 unique) |

## 3. OWASP MASVS Domain Scorecard

| MASVS Domain | Status | Evidence & Notes |
|---|---|---|
| **MASVS-STORAGE** | **Partial** | `allowBackup="false"` applied; `ai_hotel_os.db` and `hotel_os_prefs` remain unencrypted on disk (needs SQLCipher / Tink AEAD for ID documents & PII). |
| **MASVS-CRYPTO** | **Partial** | Uses standard `java.util.UUID` for codes/idempotency keys; no custom weak crypto found; no local DB encryption key management yet. |
| **MASVS-AUTH** | **Missing** | Client-side `StaffRole` switcher only — **zero** real login, password/passkey, MFA, Google Sign-In, Firebase Auth session, or server-side authorization. Any user with physical access can switch roles in settings! |
| **MASVS-NETWORK** | **Partial** | Zero cleartext `http://` URLs in `app/src/main/java/`; only HTTPS Google/Firebase endpoints (`Firebase.ai` + App Check). No certificate pinning needed yet until custom backend APIs exist. |
| **MASVS-PLATFORM** | **Partial** | Minimal permissions (`INTERNET`, `ACCESS_NETWORK_STATE` only); zero `WebView` instances; exported activity hygiene follows single-activity Compose standard. |
| **MASVS-CODE** | **Partial** | Room/ProGuard rules added; **defect:** `firebase-appcheck-debug` is declared with `implementation` (`app/build.gradle.kts:83`) instead of `debugImplementation`; `isMinifyEnabled = false` (`app/build.gradle.kts:36`); no release signing config. |
| **MASVS-RESILIENCE** | **Partial** | App Check reCAPTCHA site key is configured in `app/src/main/res/values/firebase_applet_config.xml:3`. Debug provider must be stripped from release builds before Play Store publication. |
| **MASVS-PRIVACY** | **Partial** | Concierge PII leak fixed; zero ad/tracking SDKs; still missing user consent/privacy policy screen, data-retention auto-purge for guest ID documents, and server-side deletion/GDPR/DPDP export flow. |

## 4. Additional Configuration Findings (Do Not Ignore)
1. **Shared Firebase Project Client Entry:** `app/google-services.json` includes a sibling app client entry (`com.aistudio.agencypilot.xqmkva`) alongside `com.aistudio.aihotelos.hjqkzv` under project `gen-lang-client-0321173910`. Do not ship shared multi-product Firebase projects to production; isolate **Hotel AI OS** into a dedicated production Firebase project before launch.
2. **Release Build Hardening Defect (`app/build.gradle.kts:83`):** Change `implementation(libs.firebase.appcheck.debug)` → `debugImplementation(libs.firebase.appcheck.debug)` so debug attestation tokens are never packaged into release APKs/AABs.
3. **Hardcoded API Keys Scan:** Confirmed no `GEMINI_API_KEY` or hardcoded private service secrets in Kotlin source; Gemini access uses `Firebase.ai` + App Check.
4. **No Dangerous Permissions:** Verified `AndroidManifest.xml` declares only `INTERNET` and `ACCESS_NETWORK_STATE` — compliant with Google Play least-privilege & photo/storage policies.

## 5. Mandatory Pre-Launch Security Actions
1. Implement real authentication (OIDC / Firebase Auth / Google Sign-In) with server-verified role claims and tenant isolation (`propertyId` + `orgId`).
2. Remove the client-side free role switcher from production builds (retain behind a debug/demo flag only).
3. Encrypt guest PII & ID document fields at rest (or store solely on an encrypted cloud vault with short-lived access tokens).
4. Move `firebase-appcheck-debug` to `debugImplementation`, enable R8 (`isMinifyEnabled = true`), sign with Play App Signing, and isolate the Firebase project.
5. Add a Privacy Policy, DPDP/GDPR data retention schedule, and audited data-deletion workflow.
