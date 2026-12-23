# OTA Connectivity & Channel Manager Audit — Hotel AI OS

## 1. Executive Classification
**Commercial Live Connectivity Status: `Simulated / Blocked`**

All **18** channel connectors defined in `ChannelManagerModels.kt:496–513` operate exclusively in an **on-device sandbox engine** (`ChannelManagerController.kt`). There is **no** remote OTA API integration, **no** partner XML/JSON webhook receiver, **no** credential vault, **no** `WorkManager` background sync, and **no** server-side distribution daemon. When the Android app is closed, offline, or uninstalled, **zero** inventory updates propagate to external booking channels.

## 2. Complete Connector Inventory (18 Sandbox Connectors)

| Channel ID | Display Name | Type | Initial Sandbox State | Live Partner API |
|---|---|---|---|---|
| `booking` | Booking.com | OTA | Synchronized (fixture) | **Blocked** (no creds/cert) |
| `expedia` | Expedia | OTA | Synchronized (fixture) | **Blocked** |
| `agoda` | Agoda | OTA | Auto-Retry (HTTP 429 fixture) | **Blocked** |
| `airbnb` | Airbnb | Vacation Rental | Synchronized (fixture) | **Blocked** |
| `mmt` | MakeMyTrip | OTA | Mapping Conflict (fixture) | **Blocked** |
| `goibibo` | Goibibo | OTA | Synchronized (fixture) | **Blocked** |
| `tripcom` | Trip.com | OTA | Synchronized (fixture) | **Blocked** |
| `traveloka` | Traveloka | OTA | Synchronized (fixture) | **Blocked** |
| `cleartrip` | Cleartrip | OTA | Rate Limited (fixture) | **Blocked** |
| `easemytrip` | EaseMyTrip | OTA | Synchronized (fixture) | **Blocked** |
| `hotelbeds` | Hotelbeds | Wholesaler | Synchronized (fixture) | **Blocked** |
| `webbeds` | WebBeds | Wholesaler | Paused (fixture) | **Blocked** |
| `vrbo` | Vrbo | Vacation Rental | Synchronized (fixture) | **Blocked** |
| `google_hotels` | Google Hotels | Metasearch | Synchronized (fixture) | **Blocked** |
| `tripadvisor` | Tripadvisor | Metasearch | Auth Expired (fixture) | **Blocked** |
| `sabre` | Sabre | GDS | Synchronized (fixture) | **Blocked** |
| `amadeus` | Amadeus | GDS | Synchronized (fixture) | **Blocked** |
| `travelport` | Travelport | GDS | Synchronized (fixture) | **Blocked** |

## 3. Verified Local Engine Capabilities (`ChannelManagerController.kt`)

The pure-Kotlin transition engine (`ChannelManagerEngine`) is well-structured and passes **23/23** JVM unit tests across `ChannelManagerEngineTest` and `HotelAuditVerificationTest`:

1. **Idempotency & Monotonic Version Guard (`ingestIdempotentEvent`):** Rejects blank keys, duplicate `idempotencyKey` replays, and stale versions (`event.version < latestForChannel`). High-throughput JVM test processed 500 events (250 new + 250 replays) with **0 duplicates** in `25ms`.
2. **Collision-Free Key Generation (Remediated):** Replaced modulo timestamp keys with UUID-based suffixes (`idem-${channelId.take(4)}-${UUID...take(12)}`). Verified across 200 sequential single-channel syncs and 100 bulk updates with **0 collisions**.
3. **Overbooking Risk Protection (`calculateSellableInventory`):** Calculates `max(0, totalPhysical - occupied - outOfService - safetyBuffer)`, returning `0` when `emergencyStopSell == true`. Never goes negative even when `safetyBufferRooms > totalPhysical`.
4. **Self-Healing vs. Escalation (`runSelfHealingCycle`):** Auto-recovers transient `AUTO_RETRY` / `RATE_LIMITED` items while leaving `AUTH_EXPIRED` and `MAPPING_CONFLICT` escalated in `Dead Letter` until human resolution.
5. **Rate Calendar Bulk Updates & Undo:** Records prior cell snapshots (capped at 12 history entries), clamps rates to a `₹1,000` floor, supports exact rollback, and returns `null` safely when history is empty.
6. **Discount Stacking Risk Detector (`detectStackingRiskChannels`):** Flags channels running ≥2 concurrent active stackable promotions.
7. **Commercial Bounds Clamping:** `commissionPct` clamped `[0, 35]`, `markupPct` `[-15, 40]`, `promoDiscountPct` `[0, 40]`.
8. **Zero Fake Transition Latency (Remediated):** All state transitions (`syncAllChannels`, `syncSingleChannel`, `runSelfHealingCycle`, `toggleChannelPause`, `refreshChannelAuth`) now set `latencyMs = 0` honestly instead of synthetic random/hardcoded numbers.

## 4. Remaining OTA Gaps & Risks

1. **P0 — No Server-Side Distribution Engine:** Cannot satisfy 24/7 ARI sync or inbound reservation webhooks from an Android client alone.
2. **P1 — Bounded In-Memory Idempotency Window:** `syncQueue` is capped at **60 items** on `newEvent(...)` paths (`ChannelManagerController.kt:64,90,133,161,195,248,259`) and **80 items** on `ingestIdempotentEvent(...)` (`ChannelManagerController.kt:393`). Older idempotency keys drop off the ring buffer; production requires a durable server-side deduplication table with TTL retention.
3. **P2 — Residual Seed Fixture Latencies:** `ChannelManagerModels.kt:496–513` still seeds initial display latencies (e.g., `420`, `610`, `1480` ms) and JSON deserialization fallback `optInt("latencyMs", 420)` at line 324. Zero these out and label `"Sandbox seed"` in a follow-up cleanup.
4. **P2 — Channel State Persisted Inside DataStore:** `ChannelManagerState` is serialized as JSON in `PreferencesRepository` rather than normalized Room tables or a cloud ledger. Concurrent access inside the ViewModel is now guarded by `channelStateMutex`, but DataStore JSON blobs do not scale to multi-year reservation/rate-calendar histories.
5. **Blocked — Partner Certifications:** Booking.com Connectivity Partner, Expedia EQC, Agoda YCS, MakeMyTrip/Goibibo Extranet API, Airbnb PMS API, GDS (Sabre/Amadeus/Travelport), and PCI-compliant payment tokenization all require external legal/commercial approvals.

## 5. Production Readiness Checklist Before Marking Any Channel "Live"
- [ ] Dedicated backend connector microservice per OTA protocol (XML/JSON/REST)
- [ ] Encrypted secret vault (KMS / Secret Manager) per property credential
- [ ] Durable transactional outbox + exponential backoff worker with DLQ alerting
- [ ] Permanent idempotency key store (minimum 30-day TTL)
- [ ] Inbound webhook signature verification & replay defense
- [ ] Contract & sandbox certification test suite signed off by the OTA partner
- [ ] UI displays `"Live Certified"` only after backend health-check verification succeeds
