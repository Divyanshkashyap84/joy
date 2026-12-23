# Release Notes — Hotel AI OS v1.0.0-audit-beta

- **Package:** `com.aistudio.aihotelos.hjqkzv`
- **Version:** `1.0.0` (`versionCode = 1`)
- **Build Artifact:** `.build-outputs/app-debug.apk` (`25,057,807 bytes`, Debug / Sandbox Build)
- **Date:** 2026-12-23
- **Distribution Status:** **Internal Audit / Sandbox Preview Only — Do Not Deploy to Live Hotels**

---

## Highlights & Improvements in This Audit Build

### Security & Privacy Hardening
- **AI Concierge Privacy Isolation:** Guest concierge chats are now scoped strictly to public property details, dining menu, nearby attractions, and the selected room's own guest/Wi-Fi details—removing access to other guests' records, revenue, GSTIN, maintenance tickets, KOTs, arrivals, and departures.
- **Backup Protection:** Disabled Android cloud/ADB backup (`android:allowBackup="false"`) to protect local guest records from backup extraction.
- **Role-Based Access Enforcement:** Every mutating operation and AI ops-preview confirmation now checks the active staff role permissions (`HotelViewModel.guardWrite`).
- **Append-Only Audit Log:** Audit records now ignore conflicting overwrites rather than replacing existing entries.
- **Removed Default Wi-Fi Password Fallback:** Room detail sheets now display `"Not configured"` instead of a hardcoded sample password.

### Operational & Financial Reliability
- **Overbooking & Transaction Protection:** Reservation creation, status updates, room reassignment, invoice settlement/refunds, and dining orders now execute inside atomic database transactions with room date-overlap rejection and strict reservation status transition validation.
- **Automatic Folio Reconciliation:** Cancelling or marking a reservation as no-show now voids linked open invoices; reassigning a room recalculates linked open invoice tariff, GST slab, and description.
- **Exact Indian GST Calculation:** Upgraded room (`0% / 12% / 18%`) and dining (`5%`) GST calculations to exact decimal arithmetic with `HALF_UP` rounding so CGST + SGST always equals total tax down to the paisa.
- **Unique Codes & Idempotency:** Upgraded booking references, invoice numbers, QR tokens, and OTA queue idempotency keys to UUID-based identifiers.

### Honest Diagnostics & UI Clarity
- **Real Revenue Trend Chart:** Dashboard revenue chart now aggregates actual invoice dates instead of a simulated multiplier curve, showing an honest notice when fewer than two billing dates exist.
- **Transparent Sandbox OTA Engine:** Removed synthetic random and hardcoded transition latencies across channel sync, self-healing, pause/resume, and auth refresh flows.
- **Preview QR Label:** Room QR display is now explicitly labeled as a preview pattern (not ISO scannable).
- **Accessibility:** Enforced `48.dp` minimum height on dashboard quick-action chips.

### Automated Verification
- **23 / 23 JVM unit tests passing** (`ChannelManagerEngineTest`: 10/10, `HotelAuditVerificationTest`: 13/13).
- **Clean compilation:** Debug APK builds cleanly with zero errors.

---

## Known Limitations (Not Ready for Production)
- **No Cloud Backend / No Always-On Sync:** Data lives locally in Room + DataStore (except live `Firebase.ai` Gemini calls); multi-device sync and 24/7 OTA distribution are not implemented.
- **All 18 OTA Connectors Are Sandbox Only:** No live Booking.com, Expedia, Agoda, MakeMyTrip, Airbnb, or GDS partner connections exist yet.
- **Client-Side Role Switcher Only:** Real staff login, SSO, MFA, and server-side tenant isolation are not yet implemented.
- **Missing Commercial Features:** No payment gateway, PDF invoice export, ISO-scannable QR generator, voice commands, subscriptions, or release signing/minification.
- **Device QA Pending:** Emulator/physical device rendering, TalkBack, font scaling, startup, FPS, and memory benchmarks could not be executed in this container.
