package com.aistudio.aihotelos.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Log
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.Closeable
import kotlin.coroutines.resume

private const val OCR_TAG = "SmartScanOcrEngine"

/**
 * Output of the multi-stage adaptive OCR + QR pass pipeline.
 * Raw bitmaps are never stored here; only extracted text, masked fields, and metrics.
 */
data class AdaptiveScanOutcome(
    val draft: ScannedGuestDraft,
    val frontText: String,
    val secondaryFrontText: String,
    val backText: String,
    val qrPayload: String,
    val dualPassRan: Boolean,
    val latencyMs: Long
)

/**
 * Bundled, 100% offline on-device Document Intelligence OCR & Barcode/QR Engine:
 * - ML Kit Text Recognition Latin (16.0.1) — English, numbers, ICAO 9303 MRZ
 * - ML Kit Text Recognition Devanagari (16.0.1) — Hindi printed text
 * - ML Kit Barcode Scanning (17.3.0) — QR / PDF417 / Aztec cross-validation
 *
 * Sensitive guest ID images remain strictly in RAM and are never sent to cloud APIs or logged.
 *
 * NOTE: Gujarati Tesseract `.traineddata` and PaddleOCR mobile weights are intentionally NOT
 * bundled in this APK to avoid bloat until real-device accuracy/latency benchmarks are performed.
 */
class SmartScanOcrEngine : Closeable {
    private val latinRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }
    private val devanagariRecognizer by lazy {
        TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
    }
    private val barcodeScanner by lazy {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_QR_CODE,
                Barcode.FORMAT_PDF417,
                Barcode.FORMAT_AZTEC
            )
            .build()
        BarcodeScanning.getClient(options)
    }

    suspend fun recognizeTextFromBitmap(bitmap: Bitmap, rotationDegrees: Int = 0): String =
        withContext(Dispatchers.Default) {
            val image = InputImage.fromBitmap(bitmap, rotationDegrees)
            coroutineScope {
                val latinDeferred = async { runRecognizer(latinRecognizer, image) }
                val devaDeferred = async { runRecognizer(devanagariRecognizer, image) }
                mergeLatinAndDevanagari(latinDeferred.await(), devaDeferred.await())
            }
        }

    suspend fun scanQrPayloadFromBitmap(bitmap: Bitmap, rotationDegrees: Int = 0): String =
        withContext(Dispatchers.Default) {
            val image = InputImage.fromBitmap(bitmap, rotationDegrees)
            runBarcodeScanner(image)
        }

    /**
     * Multi-stage adaptive scan pipeline:
     * 1. Rotates image (if needed) and crops central ISO ID-1 framing zone for OCR.
     * 2. Runs Pass 1 (ML Kit Latin + Devanagari) in parallel with Barcode/QR scan (full rotated frame).
     * 3. Routes via [SmartScanAccuracyEngine.decideNextRoute]:
     *    - `PROCEED`: High-confidence MRZ/Verhoeff pass — skips Pass 2 to save latency & battery.
     *    - `RUN_SECONDARY_OCR`: Runs Pass 2 on high-contrast grayscale enhanced bitmap strictly in RAM.
     *    - `REQUEST_RECAPTURE`: Skips wasted compute on completely unreadable frames.
     * 4. Evaluates cross-validation checks & calibrated 95% per-field confidence via [SmartScanAccuracyEngine].
     *
     * Caller owns recycling [rawBitmap]; all derived intermediate bitmaps are recycled here.
     */
    suspend fun scanWithAdaptivePipeline(
        rawBitmap: Bitmap,
        rotationDegrees: Int,
        isBack: Boolean,
        todayIso: String,
        existingFrontText: String = "",
        existingSecondaryFrontText: String = "",
        existingBackText: String = "",
        existingQrPayload: String = ""
    ): AdaptiveScanOutcome = withContext(Dispatchers.Default) {
        val started = System.currentTimeMillis()
        val rotated = rotateBitmapIfNeeded(rawBitmap, rotationDegrees)
        val cropped = SmartScanImageProcessor.cropToCardRegion(rotated)
        var enhanced: Bitmap? = null

        try {
            val (pass1Text, scannedQr) = coroutineScope {
                val ocrDeferred = async { recognizeTextFromBitmap(cropped, 0) }
                val qrDeferred = async { scanQrPayloadFromBitmap(rotated, 0) }
                ocrDeferred.await() to qrDeferred.await()
            }

            val mergedQr = scannedQr.ifBlank { existingQrPayload }
            var frontText = if (isBack) existingFrontText else pass1Text
            var secondaryFrontText = if (isBack) existingSecondaryFrontText else ""
            var backText = if (isBack) pass1Text else existingBackText
            var dualPassRan = secondaryFrontText.isNotBlank()

            val primaryDraft = SmartScanIdParser.parseDocument(
                frontText = frontText,
                backText = backText,
                todayIso = todayIso,
                extractionLatencyMs = System.currentTimeMillis() - started
            )
            val route = SmartScanAccuracyEngine.decideNextRoute(
                primaryDraft = primaryDraft,
                hasBackText = backText.isNotBlank()
            )

            val shouldRunPass2 = if (isBack) {
                pass1Text.length < 30
            } else {
                route == AdaptiveRouteDecision.RUN_SECONDARY_OCR
            }

            if (shouldRunPass2) {
                enhanced = SmartScanImageProcessor.createEnhancedContrastCopy(cropped)
                val pass2Text = recognizeTextFromBitmap(enhanced, 0)
                if (pass2Text.isNotBlank()) {
                    dualPassRan = true
                    if (isBack) {
                        val existingLines = backText.lines().map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                        val extra = pass2Text.lines().map { it.trim() }.filter { it.isNotEmpty() && it !in existingLines }
                        backText = if (extra.isEmpty()) backText else (backText + "\n" + extra.joinToString("\n")).trim()
                    } else {
                        secondaryFrontText = pass2Text
                    }
                }
            }

            val elapsed = (System.currentTimeMillis() - started).coerceAtLeast(1L)
            val evaluatedDraft = SmartScanAccuracyEngine.evaluateMultiPass(
                primaryFrontText = frontText,
                secondaryFrontText = secondaryFrontText,
                backText = backText,
                qrPayload = mergedQr,
                todayIso = todayIso,
                extractionLatencyMs = elapsed
            )

            AdaptiveScanOutcome(
                draft = evaluatedDraft,
                frontText = frontText,
                secondaryFrontText = secondaryFrontText,
                backText = backText,
                qrPayload = mergedQr,
                dualPassRan = dualPassRan,
                latencyMs = elapsed
            )
        } finally {
            if (enhanced != null && enhanced !== cropped && !enhanced.isRecycled) enhanced.recycle()
            if (cropped !== rotated && cropped !== rawBitmap && !cropped.isRecycled) cropped.recycle()
            if (rotated !== rawBitmap && !rotated.isRecycled) rotated.recycle()
        }
    }

    suspend fun decodeScaledBitmapFromUri(context: Context, uri: Uri, maxEdgePx: Int = 1600): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                var sampleSize = 1
                while (bounds.outWidth / sampleSize > maxEdgePx || bounds.outHeight / sampleSize > maxEdgePx) {
                    sampleSize *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
            }.getOrNull()
        }

    fun rotateBitmapIfNeeded(source: Bitmap, rotationDegrees: Int): Bitmap {
        if (rotationDegrees % 360 == 0) return source
        val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    private fun mergeLatinAndDevanagari(latinText: String, devaText: String): String {
        val latinLines = latinText.lines().map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        val extraDeva = devaText.lines().map { it.trim() }.filter { line ->
            line.isNotEmpty() && line !in latinLines && line.any { it in '\u0900'..'\u097F' }
        }
        return if (extraDeva.isEmpty()) latinText else (latinText + "\n" + extraDeva.joinToString("\n")).trim()
    }

    private suspend fun runRecognizer(
        recognizer: TextRecognizer,
        image: InputImage
    ): String = suspendCancellableCoroutine { cont ->
        recognizer.process(image)
            .addOnSuccessListener { result ->
                if (cont.isActive) cont.resume(result.text)
            }
            .addOnFailureListener { err ->
                // Never log raw OCR text / guest PII
                Log.w(OCR_TAG, "On-device OCR pass failed: ${err.javaClass.simpleName}")
                if (cont.isActive) cont.resume("")
            }
    }

    private suspend fun runBarcodeScanner(image: InputImage): String =
        suspendCancellableCoroutine { cont ->
            barcodeScanner.process(image)
                .addOnSuccessListener { barcodes ->
                    val payload = barcodes.firstNotNullOfOrNull { it.rawValue?.takeIf { v -> v.isNotBlank() } }.orEmpty()
                    if (cont.isActive) cont.resume(payload)
                }
                .addOnFailureListener { err ->
                    // Never log barcode payloads (may contain guest demographics)
                    Log.w(OCR_TAG, "On-device barcode scan failed: ${err.javaClass.simpleName}")
                    if (cont.isActive) cont.resume("")
                }
        }

    override fun close() {
        runCatching { latinRecognizer.close() }
        runCatching { devanagariRecognizer.close() }
        runCatching { barcodeScanner.close() }
    }
}
