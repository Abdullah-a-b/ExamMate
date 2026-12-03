package com.exammate.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor

/**
 * Renders PDF pages to Bitmap one page at a time to prevent OutOfMemoryError.
 */
object PdfPageRenderer {

    fun getPageCount(context: Context, uri: Uri): Result<Int> {
        return try {
            val fd = context.contentResolver.openFileDescriptor(uri, "r")
                ?: return Result.failure(IllegalStateException("لا يمكن فتح ملف PDF"))
            fd.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    Result.success(renderer.pageCount)
                }
            }
        } catch (e: SecurityException) {
            Result.failure(IllegalStateException("الملف محمي بكلمة مرور. يرجى استخدام نسخة غير محمية.", e))
        } catch (e: Exception) {
            Result.failure(IllegalStateException("تعذر قراءة ملف PDF. تأكد من أنه غير تالف.", e))
        }
    }

    suspend fun renderPagesSequentially(
        context: Context,
        uri: Uri,
        scale: Int = 2,
        onPageRendered: suspend (pageNumber: Int, totalPages: Int, bitmap: Bitmap) -> Unit
    ): Result<Int> {
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        return try {
            pfd = context.contentResolver.openFileDescriptor(uri, "r")
                ?: return Result.failure(IllegalStateException("لا يمكن فتح ملف PDF"))
            renderer = PdfRenderer(pfd)
            val total = renderer.pageCount

            for (i in 0 until total) {
                val page = renderer.openPage(i)
                val factor = maxOf(scale.toDouble(), 1550.0 / page.width)
                    .coerceAtMost(kotlin.math.sqrt(7_000_000.0 / page.width / page.height))
                val width = (page.width * factor).toInt().coerceAtLeast(1)
                val height = (page.height * factor).toInt().coerceAtLeast(1)
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(Color.WHITE)
                try {
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                } finally {
                    page.close()
                }

                try {
                    onPageRendered(i + 1, total, bitmap)
                } finally {
                    if (!bitmap.isRecycled) {
                        bitmap.recycle()
                    }
                }
            }
            Result.success(total)
        } catch (e: SecurityException) {
            Result.failure(IllegalStateException("الملف محمي بكلمة مرور. يرجى استخدام نسخة غير محمية.", e))
        } catch (e: Exception) {
            Result.failure(IllegalStateException("تعذر قراءة ملف PDF: ${e.localizedMessage}", e))
        } finally {
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
        }
    }
}
