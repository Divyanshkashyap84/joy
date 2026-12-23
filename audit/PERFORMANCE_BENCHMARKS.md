# Performance Benchmarks & Build Footprint — Hotel AI OS

## 1. Environment Transparency
> **Hard Constraint:** No Android Emulator, physical device, ADB, Perfetto, or Macrobenchmark runner is available in this container. All device-level metrics (cold/warm startup time, frame rendering / 60 FPS jank %, heap/PSS memory, battery drain, network RTT) are honestly marked **Blocked** and are **never estimated or fabricated**.

## 2. Verified Measurements (Actually Executed)

| Metric | Measured Value | Source / Command |
|---|---:|---|
| Debug APK Size | **25,057,807 bytes** (~23.9 MiB) | `.build-outputs/app-debug.apk` & `app/build/outputs/apk/debug/app-debug.apk` |
| Gradle Compile + Unit Test Build Time | `28s` (incremental) | `./gradlew :app:testDebugUnitTest` |
| `compile_applet` Build Time | `~16s` | `compile_applet` tool output (`Build succeeded`) |
| ChannelManagerEngineTest Suite (10 tests) | **0.352s** total | `TEST-com.aistudio.aihotelos.ChannelManagerEngineTest.xml` |
| HotelAuditVerificationTest Suite (13 tests) | **0.089s** total | `TEST-com.aistudio.aihotelos.HotelAuditVerificationTest.xml` |
| High-Throughput Idempotency Replay (500 events: 250 new + 250 replays) | **0.025s** (`25ms`) | `ChannelManagerEngineTest` JVM test (threshold `<500ms`) |
| 200 UUID Single-Channel Syncs | **0.025s** (`25ms`) | `HotelAuditVerificationTest` JVM test |
| 100 Bulk Rate Updates (with history cap = 12) | **0.013s** (`13ms`) | `HotelAuditVerificationTest` JVM test |
| Release APK Size (R8 minified) | **Blocked** | `isMinifyEnabled = false` and no release keystore |

## 3. Device Runtime Benchmarks — Status

| Metric | Target | Status | Reason |
|---|---|---|---|
| Cold Start TTID | `< 1,500 ms` | **Blocked** | No physical device / Macrobenchmark / ADB |
| Warm Start | `< 500 ms` | **Blocked** | No physical device / Macrobenchmark / ADB |
| Frame Render Time (P95 / P99) | `< 16.6 ms` (60 FPS) | **Blocked** | No Perfetto / FrameMetrics / GPU profiler |
| Jank Frames (%) | `< 1%` | **Blocked** | No emulator or device tracing |
| Java/Kotlin Heap & Native PSS | `< 150 MB` steady | **Blocked** | No `dumpsys meminfo` / Android Profiler |
| ANR Rate | `0` | **Blocked** | No runtime soak test |
| Battery Drain (1 hr active) | `< 5%` | **Blocked** | No Battery Historian / hardware test |
| Real OTA HTTP ACK Latency | `< 1,000 ms` | **Blocked** | No live partner APIs or backend server |

## 4. Code-Level Performance Observations
1. **Debug APK Weight (`25.1 MB`):** Includes unminified Compose Material 3 icons, Firebase AI Logic, App Check Debug, Room, DataStore, and bundled resources. Enabling R8 (`isMinifyEnabled = true`) + resource shrinking (`isShrinkResources = true`) and moving `firebase-appcheck-debug` to `debugImplementation` will substantially reduce release AAB download size.
2. **Large Composable State Files:** `MarketIntelScreen.kt` (1,235 LOC) and `ChannelManagerScreen.kt` (959 LOC) may trigger wider recompositions when hoisted `HotelViewModel` state changes frequently; split into smaller `@Composable` leaves with stable parameters and verify via Layout Inspector recomposition counts once on device.
3. **JSON Blob Persistence in DataStore:** `ChannelManagerState` serializes the entire channel list, rate calendar, sync queue, and history on each mutation. Acceptable for sandbox prototyping (<100 events), but will degrade I/O latency as calendar horizons and history grow — migrate to normalized Room tables + backend API.
4. **Concurrency Protection:** `channelStateMutex` in `HotelViewModel.kt` serializes OTA state updates off the main thread without race conditions.

## 5. Required Profiling Plan (Once Hardware/CI Emulator Is Available)
1. Configure Jetpack Macrobenchmark for `ColdStart`, `WarmStart`, and `LazyColumn` scroll jank across Dashboard, Desk, Channel Manager, and Market Intel screens.
2. Capture 10-minute Perfetto trace covering check-in, reservation creation, bulk rate push, and AI chat streaming.
3. Add Baseline Profiles to optimize cold startup AOT compilation on release builds.
4. Verify memory leak freedom with LeakCanary in debug builds.
