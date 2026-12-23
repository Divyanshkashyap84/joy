# Database Integrity & Persistence Audit — Hotel AI OS

## 1. Storage Architecture
- **Local Relational Store:** Room (`AppDatabase`, SQLite `ai_hotel_os.db`, `version = 1`)
- **Key-Value / Blob Store:** Jetpack DataStore (`hotel_os_prefs`, stores preferences + JSON-serialized `ChannelManagerState`)
- **Cloud Database / Sync:** **Missing** (no Firestore, PostgreSQL backend, or REST sync layer)

## 2. Room Schema Inventory (`AppDatabase.kt`)
**15 Entities / 12 DAOs:**
1. `RoomEntity` (`roomDao()`)
2. `GuestEntity` (`guestDao()`)
3. `ReservationEntity` (`reservationDao()`)
4. `InvoiceEntity` (`invoiceDao()`)
5. `HousekeepingTaskEntity` (`housekeepingDao()`)
6. `MaintenanceTicketEntity` (`maintenanceDao()`)
7. `MenuItemEntity` (`diningDao()`)
8. `DiningOrderEntity` (`diningDao()`)
9. `CityEventEntity` (`marketDao()`)
10. `RevenueRecommendationEntity` (`marketDao()`)
11. `AiInsightEntity` (`insightDao()`)
12. `ChatMessageEntity` (`chatDao()`)
13. `PropertyConfigEntity` (`propertyDao()`)
14. `NearbyAttractionEntity` (`propertyDao()`)
15. `AuditLogEntity` (`auditDao()`)

## 3. Transactional Integrity & Constraints Remediated

| Control | Before Audit | After Audit Remediation | File |
|---|---|---|---|
| Multi-table atomicity | Sequential DAO calls (partial-write risk on crash/error) | Wrapped `resetDemoData`, `createReservation`, `updateReservationStatus`, `reassignReservationRoom`, `markInvoicePaid`, `refundInvoice`, `placeDiningOrder` in `db.withTransaction { ... }` | `HotelRepository.kt` |
| Overbooking prevention | No room date-overlap query | Added `ReservationDao.getOverlappingForRoom(roomId, checkIn, checkOut)` and enforced inside transaction | `Daos.kt`, `HotelRepository.kt` |
| Reservation state machine | Unchecked status overwrites; loyalty farming risk | Enforced strict transitions (`pending -> confirmed/cancelled/no_show`, `confirmed -> checked_in/cancelled/no_show`, `checked_in -> checked_out/cancelled`); blocks occupied/maintenance check-in; prevents repeated point awarding | `HotelRepository.kt` |
| Financial reconciliation on cancel/reassign | Orphaned open invoices after cancel or room change | Voids open linked invoices on `cancelled`/`no_show`; updates tariff/GST/description on room reassignment | `HotelRepository.kt` |
| Payment state guards | Arbitrary status flips allowed | `markInvoicePaid` requires `status == "open"`; `refundInvoice` requires `status == "paid"` | `HotelRepository.kt` |
| Monetary rounding | Floating-point arithmetic | `BigDecimal` + `RoundingMode.HALF_UP` in `Formatters.kt`, `createManualInvoice`, and `placeDiningOrder` | `Formatters.kt`, `HotelRepository.kt` |
| Append-only audit log | `OnConflictStrategy.REPLACE` allowed overwriting audit rows | Switched `AuditDao.insert` & `insertAll` to `OnConflictStrategy.IGNORE` | `Daos.kt` |
| Reference / Invoice / QR uniqueness | Weak 4-digit `.random()` collisions | Upgraded to `generateUniqueCode(prefix)` (8-char uppercase UUID suffix) | `HotelRepository.kt` |
| Room cache freshness | Stale `rooms.value` snapshot reused after mutations | Added `repo.getAllRoomsSnapshot()` used in `HotelViewModel` post-transaction | `HotelRepository.kt`, `HotelViewModel.kt` |

## 4. Remaining Schema & Migration Risks (Open Debt)

1. **P1 — `fallbackToDestructiveMigration(true)` (`AppDatabase.kt:55`):** Any future schema bump without explicit `Migration` scripts will **wipe all hotel data** on upgrade. Must be replaced with explicit Room `Migration` objects + automated migration tests before shipping to any real hotel.
2. **P1 — `exportSchema = false` (`AppDatabase.kt:29`):** Room JSON schema history is not exported for automated migration validation. Enable `exportSchema = true` and commit schema snapshots to source control.
3. **P1 — Missing `@ForeignKey`, `@Index`, and Unique Constraints:** `ReservationEntity.guestId`, `ReservationEntity.roomId`, `InvoiceEntity.reservationId`, `RoomEntity.number`, `ReservationEntity.reference`, and `InvoiceEntity.invoiceNumber` lack database-level foreign keys and unique indices. Integrity currently relies on application-layer repository checks inside transactions.
4. **P2 — `Double` Monetary Columns:** Room entities store prices/taxes/totals as `Double` rather than integer minor units (`Long` paise). Computation now uses `BigDecimal` with `HALF_UP` rounding, eliminating rounding drift during math, but full schema migration to `Long` paise is recommended for v2 alongside cloud persistence.
5. **P2 — Unencrypted SQLite at Rest:** `ai_hotel_os.db` stores guest names, emails, phones, ID document strings, and allergies in plaintext inside app-private storage. Protected from backup extraction by `allowBackup="false"`, but lacks SQLCipher or server-side encrypted vault storage.
6. **P2 — Single-Property Data Model:** `PropertyConfigEntity` supports one local property; multi-property enterprise tenancy requires server-side `propertyId` / `tenantId` scoping.

## 5. Verification Status
- **Compilation & KSP Room codegen:** **Verified** (`AppDatabase_Impl.kt` + 12 DAO impls compiled cleanly).
- **GST rounding & utility math:** **Verified** via `HotelAuditVerificationTest` (13/13 passed).
- **SQLite DAO transaction tests (Robolectric / instrumented):** **Missing / Recommended Next Step** — not yet implemented in `src/test/`.
