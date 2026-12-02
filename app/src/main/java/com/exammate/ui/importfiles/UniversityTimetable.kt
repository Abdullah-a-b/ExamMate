package com.exammate.ui.importfiles

import android.content.Context
import android.net.Uri
import android.text.Html
import com.exammate.ocr.PdfPageRenderer
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

internal object UniversityTimetable {
    private const val portal = "https://portals.philadelphia.edu.jo/student_portal/"

    private fun open(url: URL): HttpURLConnection {
        require(url.protocol == "https" && (url.host == "philadelphia.edu.jo" || url.host.endsWith(".philadelphia.edu.jo")))
        return (url.openConnection() as HttpURLConnection).apply {
            useCaches = false
            setRequestProperty("Cache-Control", "no-cache")
            instanceFollowRedirects = false
            connectTimeout = 15000
            readTimeout = 30000
        }
    }

    private fun <T> fetch(url: URL, read: (HttpURLConnection) -> T): T {
        var target = url
        repeat(5) {
            val connection = open(target)
            try {
                when (connection.responseCode) {
                    in 200..299 -> return read(connection)
                    in 300..399 -> target = URL(target, connection.getHeaderField("Location") ?: error("تحويل غير صالح"))
                    else -> error("تعذّر الاتصال بموقع الجامعة (${connection.responseCode})")
                }
            } finally { connection.disconnect() }
        }
        error("تعذر فتح رابط الجامعة")
    }

    enum class Kind(val label: String) { MID("النصفي"), FINAL("النهائي") }
    data class Notice(val href: String, val title: String, val kind: Kind)

    fun announcements(): List<Notice> = fetch(URL(portal)) { connection ->
        connection.inputStream.bufferedReader(Charsets.UTF_8).use { notices(it.readText(), connection.url) }
    }

    internal fun notices(html: String, base: URL = URL(portal)): List<Notice> {
        val anchors = Regex("""(?is)<a\b[^>]*\bhref\s*=\s*["']([^"']+)["'][^>]*>(.*?)</a>""")
        return anchors.findAll(html).mapNotNull { match ->
            val href = Html.fromHtml(match.groupValues[1], 0).toString().trim()
            val url = runCatching { URL(base, href) }.getOrNull() ?: return@mapNotNull null
            if (url.protocol != "https" || !(url.host == "philadelphia.edu.jo" || url.host.endsWith(".philadelphia.edu.jo")) ||
                !url.path.endsWith(".pdf", true)) return@mapNotNull null
            val title = Html.fromHtml(match.groupValues[2], 0).toString().trim()
            val normalized = title.replace(Regex("[أإآ]"), "ا").replace(Regex("[ـً-ْ]"), "")
                .replace(Regex("""\s+"""), " ")
            if ("جدول" !in normalized && "جداول" !in normalized && "برنامج" !in normalized) return@mapNotNull null
            if ("امتحان" !in normalized && "اختبار" !in normalized) return@mapNotNull null
            val kind = when {
                "نهائي" in normalized || "نهاية الفصل" in normalized -> Kind.FINAL
                "نصف" in normalized || "منتصف" in normalized -> Kind.MID
                else -> return@mapNotNull null
            }
            Notice(url.toExternalForm(), title, kind)
        }.distinctBy { it.href to it.kind }.toList()
    }

    fun download(context: Context, notice: Notice): Pair<Uri,String> {
        val file = File.createTempFile("university-", ".pdf",context.cacheDir)
        try {
            fetch(URL(notice.href.replace(" ","%20")).let { URL(android.net.Uri.encode(it.toString(),":/?=&%+#")) }) { connection ->
                connection.inputStream.use { input -> file.outputStream().use { input.copyTo(it) } }
            }
            val uri = Uri.fromFile(file)
            require(PdfPageRenderer.getPageCount(context,uri).getOrThrow()>0)
            return uri to notice.title
        } catch (e: Exception) { file.delete(); throw e }
    }
}
