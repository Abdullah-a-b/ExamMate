package com.exammate.ocr

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint

/**
 * Lightweight local bitmap preprocessing and table-separator detection.
 */
object ImagePreprocessor {

    fun preprocessForOcr(source: Bitmap): Bitmap {
        val width = source.width
        val height = source.height
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        val contrast = 1.35f
        val brightness = -20f
        val colorMatrix = ColorMatrix().apply {
            setSaturation(0f)
            val contrastMatrix = ColorMatrix(
                floatArrayOf(
                    contrast, 0f, 0f, 0f, brightness,
                    0f, contrast, 0f, 0f, brightness,
                    0f, 0f, contrast, 0f, brightness,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            postConcat(contrastMatrix)
        }

        val paint = Paint().apply {
            colorFilter = ColorMatrixColorFilter(colorMatrix)
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return output
    }

    /**
     * Detects thick gray horizontal separator bands in scanned university exam tables.
     * Returns Y-center coordinates of each separator band.
     */
    fun detectHorizontalSeparators(bitmap: Bitmap): List<Int> {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 100 || h < 100) return emptyList()

        val xStart = (w * 0.15f).toInt()
        val xEnd = (w * 0.85f).toInt()
        val sampleCount = 40
        val xStep = ((xEnd - xStart) / sampleCount).coerceAtLeast(1)

        val grayRows = mutableListOf<Int>()
        for (y in 0 until h step 4) {
            var grayHits = 0
            var total = 0
            var x = xStart
            while (x < xEnd) {
                val pixel = bitmap.getPixel(x, y)
                val lum = (Color.red(pixel) * 299 + Color.green(pixel) * 587 + Color.blue(pixel) * 114) / 1000
                if (lum in 120..215) {
                    grayHits++
                }
                total++
                x += xStep
            }
            if (total > 0 && grayHits * 100 / total >= 70) {
                grayRows.add(y)
            }
        }

        if (grayRows.isEmpty()) return emptyList()

        val separators = mutableListOf<Int>()
        var bandStart = grayRows[0]
        var bandEnd = grayRows[0]
        for (i in 1 until grayRows.size) {
            if (grayRows[i] - bandEnd <= 8) {
                bandEnd = grayRows[i]
            } else {
                if (bandEnd - bandStart >= 12) {
                    separators.add((bandStart + bandEnd) / 2)
                }
                bandStart = grayRows[i]
                bandEnd = grayRows[i]
            }
        }
        if (bandEnd - bandStart >= 12) {
            separators.add((bandStart + bandEnd) / 2)
        }
        return separators
    }
}
