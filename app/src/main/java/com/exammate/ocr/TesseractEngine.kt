package com.exammate.ocr

import android.content.Context
import android.graphics.Bitmap
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File

data class OcrWord(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val centerX: Int get() = (left + right) / 2
    val centerY: Int get() = (top + bottom) / 2
    val height: Int get() = (bottom - top).coerceAtLeast(1)
}

data class OcrPageResult(
    val fullText: String,
    val words: List<OcrWord>,
    val imageWidth: Int,
    val imageHeight: Int,
    val separatorYs: List<Int> = emptyList()
)

/**
 * Local offline Tesseract OCR engine supporting Arabic (ara) and English (eng).
 */
class TesseractEngine(private val context: Context) {

    data class OcrAvailability(
        val hasArabic: Boolean,
        val hasEnglish: Boolean,
        val dataPath: String
    ) {
        val isReady: Boolean get() = hasArabic || hasEnglish
        val languageString: String
            get() = listOfNotNull(
                if (hasArabic) "ara" else null,
                if (hasEnglish) "eng" else null
            ).joinToString("+")
    }

    fun checkAvailability(): OcrAvailability {
        val baseDir = File(context.filesDir, "tesseract")
        val tessDir = File(baseDir, "tessdata")
        if (!tessDir.exists()) tessDir.mkdirs()

        copyAssetIfExists("tessdata/ara.traineddata", File(tessDir, "ara.traineddata"))
        copyAssetIfExists("tessdata/eng.traineddata", File(tessDir, "eng.traineddata"))

        val hasAra = File(tessDir, "ara.traineddata").exists()
        val hasEng = File(tessDir, "eng.traineddata").exists()

        return OcrAvailability(
            hasArabic = hasAra,
            hasEnglish = hasEng,
            dataPath = baseDir.absolutePath
        )
    }

    fun recognizeText(bitmap: Bitmap): Result<String> {
        return recognizeWithBoxes(bitmap).map { it.fullText }
    }

    fun recognizeWithBoxes(bitmap: Bitmap, detectSeparators: Boolean = false): Result<OcrPageResult> {
        val availability = checkAvailability()
        if (!availability.isReady) {
            return Result.failure(
                IllegalStateException(
                    "حزمة اللغة المحلية (ara.traineddata / eng.traineddata) غير مثبتة. " +
                        "يمكنك إضافة المواد أو تعديلها يدويًا في شاشة المراجعة."
                )
            )
        }

        val tess = TessBaseAPI()
        return try {
            val initialized = tess.init(availability.dataPath, availability.languageString)
            if (!initialized) {
                return Result.failure(IllegalStateException("فشل تهيئة محرك Tesseract المحلي"))
            }
            tess.pageSegMode = TessBaseAPI.PageSegMode.PSM_AUTO

            val separators = if (detectSeparators) {
                ImagePreprocessor.detectHorizontalSeparators(bitmap)
            } else emptyList()

            val processed = ImagePreprocessor.preprocessForOcr(bitmap)
            try {
                tess.setImage(processed)
                val fullText = tess.utF8Text ?: ""
                val words = mutableListOf<OcrWord>()

                val iterator = tess.resultIterator
                if (iterator != null) {
                    try {
                        iterator.begin()
                        val level = TessBaseAPI.PageIteratorLevel.RIL_WORD
                        do {
                            val wordText = iterator.getUTF8Text(level)?.trim()
                            val box = iterator.getBoundingBox(level)
                            if (!wordText.isNullOrBlank() && box != null && box.size == 4) {
                                words.add(
                                    OcrWord(
                                        text = wordText,
                                        left = box[0],
                                        top = box[1],
                                        right = box[2],
                                        bottom = box[3]
                                    )
                                )
                            }
                        } while (iterator.next(level))
                    } finally {
                        iterator.delete()
                    }
                }

                Result.success(
                    OcrPageResult(
                        fullText = fullText,
                        words = words,
                        imageWidth = bitmap.width,
                        imageHeight = bitmap.height,
                        separatorYs = separators
                    )
                )
            } finally {
                if (processed !== bitmap && !processed.isRecycled) {
                    processed.recycle()
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { tess.recycle() }
        }
    }

    private fun copyAssetIfExists(assetPath: String, destFile: File) {
        if (destFile.exists()) return
        try {
            context.assets.open(assetPath).use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
        } catch (_: Exception) {
        }
    }
}
