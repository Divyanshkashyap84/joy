# AI Hotel OS (Android)

Native Kotlin & Jetpack Compose rewrite of **AI Hotel OS** (`DSCYBERS/hoteljoy-ai`), preserving the luxury forest-emerald, warm ivory, and antique gold editorial design along with core PMS, SmartScan Check-in, guest concierge, operations, revenue intelligence, and Gemini AI workflows.

## 📲 Download Android APK (One-Click)

[![Download APK](https://img.shields.io/badge/Download_APK-v1.1.0_(67_MB)-1F6E57?style=for-the-badge&logo=android&logoColor=white)](./releases/AI-Hotel-OS-v1.1.0-arm64.apk)

**[⬇️ Direct Download: `AI-Hotel-OS-v1.1.0-arm64.apk`](./releases/AI-Hotel-OS-v1.1.0-arm64.apk)**

| Field | Details |
| --- | --- |
| **Version** | `v1.1.0` (`versionCode 2`) |
| **File** | [`releases/AI-Hotel-OS-v1.1.0-arm64.apk`](./releases/AI-Hotel-OS-v1.1.0-arm64.apk) |
| **Architecture** | `arm64-v8a` (standard 64-bit Android phones, 16 KB page-aligned) |
| **Size** | `67 MB` (debug-signed, under GitHub's 100 MB limit — included directly in repo) |
| **Android Requirement** | Android 8.0+ (`minSdk 26`, `targetSdk 36`) |
| **SHA-256** | `b5205dd0229a15e03825cd7e541fdf8e99432b8ddd28e7b67b498d0578a841dd` |

### Install on Android in 3 Steps
1. Tap the **Download APK** button or link above (on GitHub, tap **View raw / Download** on the opened file page).
2. Open `AI-Hotel-OS-v1.1.0-arm64.apk` from your notifications or **Files / Downloads** app.
3. If prompted, allow **Install unknown apps** for your browser/file manager, then tap **Install**.

> **Need 32-bit ARM or x86 Emulator APKs?** The full multi-ABI universal APK (~151 MB) is too large for normal Git commits, so run **Actions → Release Android APK** (`.github/workflows/release-apk.yml`) on GitHub to build and publish universal APKs to **GitHub Releases**. See [`releases/README.md`](./releases/README.md) for checksum and details.

## Key Features

- **SmartScan Guest Check-in**: One-tap document scanner with ISO ID-1 framing crop, parallel ML Kit Latin + Devanagari OCR and Barcode/QR scanning, adaptive high-contrast Pass 2 fallback, cross-validation strip, field-level confidence pills, inline review checkboxes, postal PIN fallback, and check-in gating.
- **Executive Dashboard & Today's Flow**: Pull-to-refresh dashboard with a guided 4-step **Daily Flow** stepper (`Check-in → Rooms & Ops → Desk & Bill → Sync & Grow`), `Today's Flow` / `Full Pulse` toggle, interactive 5-step **How to Use** App Guide (`?`), live occupancy %, collected vs. open folio revenue, 14-day revenue trend curve, Gemini-powered daily insights, city demand events, and recent audit activity.
- **AI Manager & Guest Concierge (Firebase AI Logic)**: Streaming multi-turn Gemini chat grounded in live local property data, switchable between staff **AI Manager** and **Guest Concierge** modes, with automatic failover and persisted Room chat history.
- **Front Desk & Billing**: Reservations list with check-in / check-out / cancel flows, availability-driven **Booking Desk** bottom sheet with automatic Indian hospitality GST slab calculation (0% ≤ ₹1,000, 12% ₹1,001–₹7,500, 18% > ₹7,500), Guest 360 CRM directory with VIP/Corporate/Loyalty badges, plus Invoices ledger with UPI/Card settlement and interactive GST calculator.
- **Rooms, Smart QR & Operations**: Floor-filtered room board with **Room QR Digital Pass** sheet (deterministic Canvas QR code, stay-verified Wi-Fi password reveal, share sheet, quick room state changes), Housekeeping turnover task board with checklist progress, and Maintenance ticket queue.
- **Enterprise Suite Hub** (grouped into `01 · Guests`, `02 · Growth`, `03 · Setup`):
  - **In-Room Dining & KDS**: Curated dining menu, quick room-charge ordering, and Kitchen Display Queue (`New` → `Preparing` → `Ready` → `Served`).
  - **Market Intel & Revenue**: Tracked city demand events, AI pricing recommendations (Approve applies new nightly BAR across matching rooms), and interactive Event-to-Revenue simulator.
  - **Property & Wi-Fi Settings**: Editable hotel identity, guest Wi-Fi SSID/password, timings, GSTIN, and curated nearby attractions.
  - **8-Role Access Control & Appearance**: Local PBKDF2-HMAC-SHA256 **Direct Login** across all 8 staff roles (`super_admin` to `maintenance`) with first-run password setup, lockout protection, admin password reset, session locking, Audit Trail, View-Only Demo Mode, and Light / Dark / System themes.

## Architecture & Tech Stack

- **UI**: Kotlin, Jetpack Compose, Material 3 (adaptive `NavigationBar` on phones / `NavigationRail` on tablets, 90Hz/120Hz highest-refresh-rate selection), Playfair Display + Plus Jakarta Sans bundled locally
- **Scanning & OCR**: CameraX, ML Kit Text Recognition (Latin & Devanagari), ML Kit Barcode/QR Scanning
- **Persistence**: Room (SQLite + KSP) for offline-first property data, DataStore Preferences for role/auth/guide/theme settings
- **AI**: Firebase AI Logic (`Firebase.ai`) + Firebase App Check (no API keys required)
- **Min SDK / Target SDK**: 26 / 36

## Limitations & Omitted Integrations

- External cloud backend connectors (Supabase, Neon PostgreSQL, Cloudflare R2/Turnstile, live OTA XML connectors for Booking.com/Expedia/Agoda, real payment gateways, Clerk cloud auth, and multi-tenant SaaS provisioning) are replaced with local Room/DataStore persistence and pre-seeded Horizon Grand Heritage Hotel data.
- Role-based Direct Login is verified locally on-device using salted `PBKDF2WithHmacSHA256` (no hardcoded passwords and no external auth server required); the Clerk Sign In tab displays local status guidance.
