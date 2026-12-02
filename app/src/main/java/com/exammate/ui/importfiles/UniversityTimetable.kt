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

    fun download(context: Context): Pair<Uri,String> {
        val html = fetch(URL(portal)) { it.inputStream.bufferedReader(Charsets.UTF_8).use { r -> r.readText() } }
        val anchors = Regex("""(?is)<a\b[^>]*\bhref\s*=\s*["']([^"']+)["'][^>]*>(.*?)</a>""")
        val link = anchors.findAll(html).map { match ->
            Html.fromHtml(match.groupValues[1],0).toString() to Html.fromHtml(match.groupValues[2],0).toString().trim()
        }.firstOrNull { (href,title) -> href.substringBefore('?').endsWith(".pdf",true) &&
            "نصف الفصل" in title && "امتحان" in title && "البكال" in title }
            ?: error("لا يوجد حالياً رابط PDF لجدول الميد في إعلانات بوابة الطالب")
        val file = File.createTempFile("university-", ".pdf",context.cacheDir)
        try {
            fetch(URL(URL(portal),link.first.replace(" ","%20")).let { URL(android.net.Uri.encode(it.toString(),":/?=&%+#")) }) { connection ->
                connection.inputStream.use { input -> file.outputStream().use { input.copyTo(it) } }
            }
            val uri = Uri.fromFile(file)
            require(PdfPageRenderer.getPageCount(context,uri).getOrThrow()>0)
            return uri to link.second
        } catch (e: Exception) { file.delete(); throw e }
    }
}
