package com.exammate.ocr

import android.graphics.Bitmap
import android.graphics.Rect
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/**
 * Uses the Latin model packaged in the APK for printed Western digits. Called on the OCR worker.
 */
internal class PrintedNumbers(photo: Bitmap) {
    private val words =
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).use { reader ->
            Tasks.await(reader.process(InputImage.fromBitmap(photo, 0)))
                .textBlocks
                .flatMap { it.lines }
                .flatMap { it.elements }
                .mapNotNull { e -> e.boundingBox?.let { it to e.text } }
        }

    fun positions(): List<Pair<Rect,String>> = words

    fun inside(bounds: Rect): String =
        words
            .filter { (box, _) -> bounds.contains(box.centerX(), box.centerY()) }
            .sortedBy { it.first.centerX() }
            .joinToString(" ") { it.second }
}
