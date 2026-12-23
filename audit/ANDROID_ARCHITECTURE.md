# Android Architecture Audit — Hotel AI OS

## 1. Project Identity & Build Toolchain
- **Application ID:** `com.aistudio.aihotelos.hjqkzv`
- **Namespace:** `com.aistudio.aihotelos`
- **SDK Levels (`app/build.gradle.kts:10–17`):**
  - `compileSdk = 36`
  - `targetSdk = 36`
  - `minSdk = 26` (Android 8.0 Oreo)
  - `versionCode = 1`, `versionName = "1.0.0"`
- **Permissions (`app/src/main/AndroidManifest.xml:4–5`):**
  - `android.permission.INTERNET` (install-time)
  - `android.permission.ACCESS_NETWORK_STATE` (install-time)
  - Zero dangerous runtime permissions requested (compliant with least privilege; confirms voice/camera features are absent).
- **Backup Policy:** `android:allowBackup="false"` (`AndroidManifest.xml:9`, remediated during audit).
- **Release Build Config (`app/build.gradle.kts:36`):**
  - `isMinifyEnabled = false` (P1 gap for release hardening; ProGuard rules prepared in `app/proguard-rules.pro`).
  - No release `signingConfig` defined.
  - `firebase-appcheck-debug` is declared as `implementation` (`app/build.gradle.kts:83`) instead of `debugImplementation` (P1 release defect).

## 2. Source Code Structure & Modularity (Verified `wc -l`)

Total: **15,042 Kotlin lines** across **33 files**.

| Layer | File | Lines | Audit Assessment |
|---|---|---:|---|
| Application | `HotelOsApp.kt` | 26 | Clean entry point |
| Activity | `MainActivity.kt` | 409 | Single-activity Compose shell |
| Data / AI | `data/AiService.kt` | 704 | Large; mixes prompt building, response parsing, and `Firebase.ai` calls |
| Data / Security | `data/AppCheckHelper.kt` | 72 | ReCAPTCHA provider + debug fallback |
| Data / DB | `data/AppDatabase.kt` | 226 | Room v1, 15 entities, 12 DAOs, seeding |
| Data / OTA | `data/ChannelManagerController.kt` | 420 | Pure functional transition engine (`ChannelManagerEngine`) — easily unit-testable |
| Data / OTA | `data/ChannelManagerModels.kt` | 599 | Models + JSON codec + 18-connector sandbox seed |
| Data / DB | `data/Daos.kt` | 224 | Clean Room DAOs; `AuditDao` fixed to `IGNORE` |
| Data / DB | `data/Entities.kt` | 241 | 15 Room entities + `StaffRole` enum |
| Data / Repo | `data/HotelRepository.kt` | 964 | Monolithic repository; should be split by domain (Reservation, Billing, Room, Concierge) |
| Data / Market | `data/MarketIntelModels.kt` | 339 | Seeded market intel structures |
| Data / Prefs | `data/PreferencesRepository.kt` | 69 | DataStore preferences + serialized channel state |
| UI / State | `ui/HotelViewModel.kt` | 950 | Large ViewModel holding all app domains + `channelStateMutex` + `guardWrite` RBAC |
| Util | `util/Formatters.kt` | 167 | Exact `BigDecimal` GST, ISO dates, INR locale, loyalty tiers |
| UI / Components | `ui/components/HotelComponents.kt` | 508 | Reusable M3 components, chips, preview QR hash |
| UI / Screens | `DashboardScreen.kt` | 676 | Good structure; real invoice aggregation chart |
| UI / Screens | `AiManagerScreen.kt` | 518 | Dual manager/concierge chat UI |
| UI / Screens | `ChannelManagerScreen.kt` | 959 | Oversized screen file (>500 LOC guideline) |
| UI / Screens | `ChannelManagerTabs.kt` | 635 | Oversized tab container |
| UI / Screens | `ChannelReadinessTab.kt` | 215 | Honest sandbox readiness matrix |
| UI / Screens | `DeskScreen.kt` | 753 | Front-desk & reservations |
| UI / Screens | `DeskSheets.kt` | 719 | Modal bottom sheets for desk |
| UI / Screens | `MarketIntelCharts.kt` | 483 | Custom Compose Canvas charts |
| UI / Screens | `MarketIntelScreen.kt` | 1,235 | Largest file — prime candidate for decomposition |
| UI / Screens | `RoomsOpsScreen.kt` | 536 | Rooms, housekeeping, maintenance |
| UI / Screens | `RoomsSheets.kt` | 398 | Room detail/QR/Wi-Fi sheets |
| UI / Screens | `SuiteMoreScreen.kt` | 419 | More / settings / staff role switcher |
| UI / Screens | `SuiteSubViews.kt` | 857 | Finance, guests, dining, market, audit subviews |
| Theme | `Color.kt` / `Theme.kt` / `Type.kt` | 50 / 86 / 112 | Centralized M3 theme tokens |
| Tests | `ChannelManagerEngineTest.kt` | 225 | 10 pure-JVM tests |
| Tests | `HotelAuditVerificationTest.kt` | 248 | 13 pure-JVM audit verification tests |

## 3. Architecture Strengths
- **Unidirectional State Flow:** `ViewModel` + `StateFlow` + Compose `collectAsStateWithLifecycle`.
- **Concurrency Safety:** `channelStateMutex` prevents lost updates on concurrent OTA state mutations; Room `db.withTransaction { ... }` wraps all multi-table mutations.
- **Testability of Pure Core Logic:** `ChannelManagerEngine` and `Formatters.kt` are pure Kotlin with zero Android dependencies, running 23 JVM tests in under 0.5 seconds.
- **Zero Cleartext Network URLs:** Verified via grep (`NO_HTTP` in `app/src/main/java/`).

## 4. Architectural Debt & Compiler Warnings (Observed in Gradle Output)
1. **Missing Domain Modularization:** `MarketIntelScreen.kt` (1,235 LOC), `HotelRepository.kt` (964 LOC), `ChannelManagerScreen.kt` (959 LOC), and `HotelViewModel.kt` (950 LOC) exceed the recommended 500-line modularity threshold.
2. **Missing DI Container:** Manual constructor wiring via ViewModel factory works at current scope but complicates scaling into multi-module feature packages or injecting fake repositories for Robolectric tests.
3. **No Background Scheduler:** Zero `WorkManager` dependency or sync workers.
4. **No Network / Remote Data Layer:** Zero `Retrofit`/`Ktor`/`FirebaseFirestore`/`FirebaseAuth`.
5. **Active Compiler Warnings (Non-Fatal, Observed during `testDebugUnitTest`):**
   - `HotelRepository.kt:647`, `ChannelReadinessTab.kt:62,66`, `DeskScreen.kt:484`: Unnecessary safe calls (`?.`) on non-null `PropertyConfigEntity`.
   - `DashboardScreen.kt:366`, `MarketIntelScreen.kt:608,683`: Deprecated `Icons.Rounded.TrendingUp` (migrate to `Icons.AutoMirrored.Rounded.TrendingUp`).
   - `DeskSheets.kt:126,169`, `RoomsSheets.kt:271,347`: Deprecated `Modifier.menuAnchor()` overload (migrate to `MenuAnchorType` overload).

## 5. Recommended Refactoring Sequence
1. Extract domain repositories (`ReservationRepository`, `BillingRepository`, `OperationsRepository`, `ConciergeContextBuilder`).
2. Split `MarketIntelScreen.kt` and `ChannelManagerScreen.kt` into focused state-hoisted section files (<400 LOC each).
3. Introduce remote API interface + offline outbox repository backed by `WorkManager` once cloud backend exists.
4. Resolve all non-fatal compiler warnings (especially deprecated `menuAnchor()` and `TrendingUp` icon calls).
