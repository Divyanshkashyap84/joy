# Device Performance Report — Hotel AI OS SmartScan Check-in

**Date:** 2026-12-23  
**Environment Constraint:** No Android device, Emulator, or ADB profiler is available in this container. **No hardware latency, memory, battery, or thermal metrics have been fabricated.**

## 1. Performance-Conscious Architecture (Implemented)
| Area | Optimization Implemented | Expected Benefit (To Be Measured on Device) |
|---|---|---|
| CameraX Backpressure | `ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST` on a single-thread `analysisExecutor` shut down in `DisposableEffect`. | Prevents preview frame queue buildup and UI jank. |
| Frame Quality Sampling | `evaluateLuminanceGrid` samples every `step = 4` pixels (1/16th pixel area) on Y-plane only. | Low CPU cost per preview frame. |
| Parallel Pass 1 Execution | `SmartScanOcrEngine` runs Latin OCR, Devanagari OCR, and Barcode/QR scan concurrently via `coroutineScope` + `async`. | Reduces wall-clock Pass 1 wait time vs. sequential execution. |
| Adaptive Pass 2 Gating | High-confidence MRZ/Verhoeff reads return `PROCEED` and **skip** Pass 2 contrast enhancement & OCR. | Cuts latency and battery drain on clean captures. |
| Bitmap Lifecycle Hygiene | All derived bitmaps (`rotated`, `cropped`, `enhanced`) and the source `bitmap` are explicitly `.recycle()`d in `finally` blocks immediately after extraction. Gallery imports downsample via `inSampleSize` (`maxEdgePx = 1600`). | Prevents OOM crashes and reduces GC pressure on 4 GB RAM devices. |
| APK Size Discipline | Optional Gemma 3 270M weights, Gujarati Tesseract `.traineddata`, and PaddleOCR mobile models are **not bundled** inside the APK. | Keeps base install lean until real-device benchmarks warrant additions. |

## 2. Metrics Pending Real-Device Profiling
| Metric | Target Budget | Measured Value | Status |
|---|---|---|---|
| Cold-start camera bind time | `< 800 ms` | Not measured | Pending physical device |
| Pass 1 OCR + QR latency (mid-range) | `< 900 ms` | Not measured | Pending physical device |
| Dual-pass OCR + QR latency (fallback) | `< 1800 ms` | Not measured | Pending physical device |
| Peak heap delta during capture | `< 45 MB` | Not measured | Pending physical device |
| Sustained thermal rise (20 scans / 5 min) | No throttling | Not measured | Pending physical device |
| Debug/Release JVM compilation | Pass, 0 errors | **Pass (0 errors, 0 warnings, 67/67 unit tests)** | **Verified** |
