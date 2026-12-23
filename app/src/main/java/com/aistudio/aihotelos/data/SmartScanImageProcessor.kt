package com.aistudio.aihotelos.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import kotlin.math.roundToInt

/**
 * Lightweight, zero-bloat Android image restoration helpers for the dual-pass SmartScan pipeline.
 * Runs strictly in RAM — never writes unmasked guest ID frames to disk.
 *
 * Pass 1 uses the original camera capture; Pass 2 (adaptive fallback) uses the enhanced
 * high-contrast grayscale copy to recover faint text, shadows, or low-contrast MRZ lines.
 */
object SmartScanImageProcessor {

    /**
     * Crops to the central ISO ID-1 framing zone (matching the camera overlay rectangle)
     * so background clutter does not confuse OCR line grouping or classification.
     */
    fun cropToCardRegion(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        if (w < 200 || h < 200) return source
        val cropW = (w * 0.90f).roundToInt().coerceAtLeast(1)
        val cropH = (cropW * 0.68f).roundToInt().coerceAtMost((h * 0.72f).roundToInt()).coerceAtLeast(1)
        val left = ((w - cropW) / 2).coerceAtLeast(0)
        val top = ((h - cropH) / 2).coerceAtLeast(0)
        return runCatching {
            Bitmap.createBitmap(source, left, top, cropW, cropH)
        }.getOrDefault(source)
    }

    /**
     * Produces a high-contrast grayscale bitmap (adaptive gain + black-point shift) for Pass 2 OCR
     * when Pass 1 leaves uncertain or missing identity fields.
     */
    fun createEnhancedContrastCopy(source: Bitmap, contrast: Float = 1.45f, brightnessShift: Float = -24f): Bitmap {
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val saturation = ColorMatrix().apply { setSaturation(0f) }
        val contrastMatrix = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, brightnessShift,
                0f, contrast, 0f, 0f, brightnessShift,
                0f, 0f, contrast, 0f, brightnessShift,
                0f, 0f, 0f, 1f, 0f
            )
        )
        saturation.postConcat(contrastMatrix)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(saturation)
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return out
    }
}
