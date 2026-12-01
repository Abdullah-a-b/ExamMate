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
    val separatorYs: List<Int> = emptyList(),
    val tableRows: List<Map<String, String>> = emptyList()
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

    fun recognizeRegistration(bitmap: Bitmap): Result<OcrPageResult> {
        val availability = checkAvailability()
        val reader = TessBaseAPI()
        val rows = try {
            val best = File(availability.dataPath, "tessdata/ara_best.traineddata")
            copyAssetIfExists("tessdata/ara_best.traineddata", best)
            if (reader.init(availability.dataPath, if (best.exists()) "ara_best" else "ara"))
                RegistrationGrid.read(bitmap, reader).ifEmpty {
                    val width = 1280
                    val height = (bitmap.height.toLong()*width/bitmap.width).toInt()
                    if (bitmap.width == width || height !in 100..4096) emptyList() else {
                        val scaled = Bitmap.createScaledBitmap(bitmap,width,height,true)
                        try { RegistrationGrid.read(scaled,reader) } finally { scaled.recycle() }
                    }
                } else emptyList()
        } catch (_: RuntimeException) { emptyList() } finally { reader.recycle() }
        return if (rows.isEmpty()) recognizeWithBoxes(bitmap)
            else Result.success(OcrPageResult("", emptyList(), bitmap.width, bitmap.height, tableRows=rows))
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
                if (detectSeparators) {
                    val arabic = TessBaseAPI()
                    val english = TessBaseAPI()
                    val sourceReader = TessBaseAPI()
                    val tableRows = try {
                        val best = File(availability.dataPath, "tessdata/ara_best.traineddata")
                        copyAssetIfExists("tessdata/ara_best.traineddata", best)
                        check(arabic.init(availability.dataPath, if (availability.hasArabic) "ara" else "eng"))
                        check(sourceReader.init(availability.dataPath, if (best.exists()) "ara_best" else availability.languageString))
                        sourceReader.pageSegMode = TessBaseAPI.PageSegMode.PSM_SINGLE_BLOCK
                        sourceReader.setImage(bitmap)
                        check(english.init(availability.dataPath, if (availability.hasEnglish) "eng" else "ara"))
                        arabic.pageSegMode = TessBaseAPI.PageSegMode.PSM_RAW_LINE
                        english.pageSegMode = TessBaseAPI.PageSegMode.PSM_SINGLE_LINE
                        RuledTables.extract(bitmap, { bounds ->
                            val stripHeight = minOf(bounds.height(), maxOf(42,bounds.width()/4))
                            sourceReader.setRectangle(bounds.left+3,bounds.centerY()-stripHeight/2,
                                (bounds.width()-6).coerceAtLeast(1),stripHeight)
                            sourceReader.utF8Text.orEmpty()
                        }) { cell, numeric ->
                            val reader = if (numeric) english else arabic
                            reader.pageSegMode = if (numeric) TessBaseAPI.PageSegMode.PSM_SINGLE_LINE else TessBaseAPI.PageSegMode.PSM_RAW_LINE
                            reader.setImage(cell)
                            reader.utF8Text.orEmpty()
                        }
                    } finally {
                        arabic.recycle()
                        english.recycle()
                        sourceReader.recycle()
                    }
                    if (tableRows.isNotEmpty()) return Result.success(
                        OcrPageResult("", emptyList(), bitmap.width, bitmap.height, tableRows = tableRows)
                    )
                    tess.setVariable("tessedit_char_whitelist", "")
                    tess.pageSegMode = TessBaseAPI.PageSegMode.PSM_AUTO
                }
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
        synchronized(assetLock) {
            if (destFile.isFile && destFile.length() > 0) return
            val temp = File.createTempFile("language-", ".tmp", destFile.parentFile)
            try {
                context.assets.open(assetPath).use { input ->
                    temp.outputStream().use { output -> input.copyTo(output) }
                }
                check(temp.length() > 0 && temp.renameTo(destFile)) { "تعذر تثبيت ملف اللغة $assetPath" }
            } catch (_: java.io.FileNotFoundException) {
                // A build may include only one recognition language.
            } finally {
                temp.delete()
            }
        }
    }

    private companion object { val assetLock = Any() }
}
