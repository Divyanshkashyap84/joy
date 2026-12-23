# AI Hotel OS (Android)

Native Kotlin & Jetpack Compose rewrite of **AI Hotel OS** (`DSCYBERS/hoteljoy-ai`), preserving the luxury forest-emerald, warm ivory, and antique gold editorial design along with core PMS, guest concierge, operations, revenue intelligence, and Gemini AI workflows.

## Key Features

- **Executive Dashboard**: Live occupancy %, collected vs. open folio revenue, 14-day revenue trend curve, Gemini-powered daily executive insights (`Generate / Refresh`), city demand events widget, today's arrivals & departures, and recent audit activity.
- **AI Manager & Guest Concierge (Firebase AI Logic)**: Streaming multi-turn Gemini chat grounded in live local property data, switchable between staff **AI Manager** and **Guest Concierge** modes, with automatic failover from `gemini-4-hydrogen` to `gemini-3.5-flash-lite` and persisted Room chat history.
- **Front Desk & Billing**: Reservations list with check-in / check-out / cancel flows, availability-driven **Booking Desk** bottom sheet with automatic Indian hospitality GST slab calculation (0% ≤ ₹1,000, 12% ₹1,001–₹7,500, 18% > ₹7,500), Guest 360 CRM directory with VIP/Corporate/Loyalty badges and add/edit form, plus Invoices ledger with UPI/Card settlement and interactive GST calculator.
- **Rooms, Smart QR & Operations**: Floor-filtered room board with **Room QR Digital Pass** sheet (deterministic Canvas QR code, stay-verified Wi-Fi password reveal, share sheet, quick room state changes), Housekeeping turnover task board with checklist progress, and Maintenance ticket queue.
- **Enterprise Suite Hub**:
  - **In-Room Dining & KDS**: Curated dining menu, quick room-charge ordering, and Kitchen Display Queue (`New` → `Preparing` → `Ready` → `Served`).
  - **Market Intel & Revenue**: Tracked city demand events, AI pricing recommendations (Approve applies new nightly BAR across matching rooms), and interactive Event-to-Revenue simulator.
  - **Property & Wi-Fi Settings**: Editable hotel identity, guest Wi-Fi SSID/password, timings, GSTIN, and curated nearby attractions.
  - **Audit Trail & Role/Appearance Switcher**: Immutable operations log, RBAC role switcher with View-Only Demo Mode toggle, and Light / Dark / System theme support.

## Architecture & Tech Stack

- **UI**: Kotlin, Jetpack Compose, Material 3 (adaptive `NavigationBar` on phones / `NavigationRail` on tablets), Playfair Display + Plus Jakarta Sans bundled locally
- **Persistence**: Room (SQLite + KSP) for offline-first property data, DataStore Preferences for role/demo/theme settings
- **AI**: Firebase AI Logic (`Firebase.ai`) + Firebase App Check (no API keys required)
- **Min SDK / Target SDK**: 26 / 36

## Limitations & Omitted Integrations

- External cloud backend connectors (Supabase, Neon PostgreSQL, Cloudflare R2/Turnstile, live OTA XML connectors for Booking.com/Expedia/Agoda, real payment gateways, and multi-tenant SaaS provisioning) are replaced with local Room persistence and pre-seeded Horizon Grand Heritage Hotel data.
- Role switching simulates staff workspace views locally without external server authentication.
