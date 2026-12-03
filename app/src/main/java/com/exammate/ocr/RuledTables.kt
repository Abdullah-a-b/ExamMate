package com.exammate.ocr

import android.graphics.*
import com.exammate.domain.parser.ScheduleGrid
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Find enclosed paper regions using local thresholding, including cells spanning many rows. */
internal object RuledTables {
    private data class Cell(
        val x: Int,
        val y: Int,
        val w: Int,
        val h: Int,
        val slope: Double,
        val corners: FloatArray,
    ) {
        val cx
            get() = x + w / 2

        val cy
            get() = y + h / 2

        fun at(column: Int) = cy + slope * (column - cx)
    }

    private fun detectCells(bitmap: Bitmap, step: Int, w: Int, h: Int): List<Cell> {
        val pixels = IntArray(w * h)
        val integral = IntArray((w + 1) * (h + 1))
        val src = IntArray(bitmap.width)
        for (y in 0 until h) {
            bitmap.getPixels(src, 0, src.size, 0, y * step, src.size, 1)
            var sum = 0
            for (x in 0 until w) {
                val p = src[x * step]
                val gray = ((p shr 16 and 255) + 2 * (p shr 8 and 255) + (p and 255)) / 4
                pixels[y * w + x] = gray
                sum += gray
                integral[(y + 1) * (w + 1) + x + 1] = integral[y * (w + 1) + x + 1] + sum
            }
        }
        val radius = max(5, w / 70)
        for (y in 0 until h) for (x in 0 until w) {
            val l = max(0, x - radius)
            val r = min(w, x + radius + 1)
            val t = max(0, y - radius)
            val b = min(h, y + radius + 1)
            val sum =
                integral[b * (w + 1) + r] - integral[b * (w + 1) + l] - integral[t * (w + 1) + r] +
                    integral[t * (w + 1) + l]
            val i = y * w + x
            pixels[i] = if (pixels[i] + 13 >= sum / ((r - l) * (b - t))) 1 else 0
        }
        // Close a missing outside rule where a photograph cuts through the edge of a table.
        val leftEdges = mutableListOf<Int>()
        val rightEdges = mutableListOf<Int>()
        for (y in h / 8 until h * 7 / 8 step 8) {
            bitmap.getPixels(src, 0, src.size, 0, y * step, src.size, 1)
            (0 until w).firstOrNull { (src[it * step] and 255) < 225 }?.let(leftEdges::add)
            (w - 1 downTo 0).firstOrNull { (src[it * step] and 255) < 225 }?.let(rightEdges::add)
        }
        if (leftEdges.isNotEmpty() && rightEdges.isNotEmpty()) {
            val left = (leftEdges.sorted()[leftEdges.size / 2] + w / 25).coerceIn(0, w - 1)
            val right = (rightEdges.sorted()[rightEdges.size / 2] - w / 50).coerceIn(0, w - 1)
            for (y in 0 until h) {
                pixels[y * w + left] = 0
                pixels[y * w + right] = 0
            }
        }
        val queue = IntArray(w * h)
        val cells = mutableListOf<Cell>()
        for (seed in pixels.indices) {
            if (pixels[seed] == 0) continue
            var head = 0
            var tail = 1
            queue[0] = seed
            pixels[seed] = 0
            var l = w
            var r = 0
            var t = h
            var b = 0
            var tl = Int.MAX_VALUE
            var tr = Int.MAX_VALUE
            var bl = Int.MAX_VALUE
            var br = Int.MIN_VALUE
            val corners = FloatArray(8)
            var leftY = 0
            var rightY = 0
            fun visit(i: Int) {
                if (pixels[i] != 0) {
                    pixels[i] = 0
                    queue[tail++] = i
                }
            }
            while (head < tail) {
                val i = queue[head++]
                val x = i % w
                val y = i / w
                l = min(l, x)
                r = max(r, x)
                t = min(t, y)
                b = max(b, y)
                if (x + y < tl) {
                    tl = x + y
                    leftY = y
                    corners[0] = (x * step).toFloat()
                    corners[1] = (y * step).toFloat()
                }
                if (x - y < bl) {
                    bl = x - y
                    corners[6] = (x * step).toFloat()
                    corners[7] = (y * step).toFloat()
                }
                if (x + y > br) {
                    br = x + y
                    corners[4] = (x * step).toFloat()
                    corners[5] = (y * step).toFloat()
                }
                if (y - x < tr) {
                    tr = y - x
                    rightY = y
                    corners[2] = (x * step).toFloat()
                    corners[3] = (y * step).toFloat()
                }
                if (x > 0) visit(i - 1)
                if (x + 1 < w) visit(i + 1)
                if (y > 0) visit(i - w)
                if (y + 1 < h) visit(i + w)
            }
            val width = r - l + 1
            val height = b - t + 1
            if (
                l == 0 ||
                    t == 0 ||
                    r == w - 1 ||
                    b == h - 1 ||
                    width < max(12, w / 25) ||
                    height < 8 ||
                    width > w * 0.8 ||
                    tail < width * height * 0.43
            )
                continue
            cells += Cell(l, t, width, height, (rightY - leftY).toDouble() / width, corners)
        }

        return cells
    }

    fun extract(
        bitmap: Bitmap,
        arabicText: (Rect) -> String,
        read: (Bitmap, Boolean) -> String,
    ): List<Map<String, String>> {
        val step = max(1, (max(bitmap.width, bitmap.height) + 1999) / 2000)
        val w = bitmap.width / step
        val h = bitmap.height / step
        if (w < 40 || h < 40) return emptyList()
        val cells = detectCells(bitmap, step, w, h)
        fun bounds(c: Cell) = Rect(c.x * step, c.y * step, (c.x + c.w) * step, (c.y + c.h) * step)
        val sourceText = mutableMapOf<Rect, String>()
        fun readSource(rect: Rect) = sourceText.getOrPut(rect) { arabicText(rect).trim() }
        fun dayReadings(cell: Cell): List<String> {
            val box = bounds(cell)
            val values = mutableListOf(readSource(box))
            for (offset in listOf(0, -box.height() / 15, box.height() / 15)) {
                val halfWidth = box.width() / 3
                val halfHeight = maxOf(16, box.width() / 14)
                val y = box.centerY() + offset
                values +=
                    readSource(
                        Rect(
                            box.centerX() - halfWidth,
                            y - halfHeight,
                            box.centerX() + halfWidth,
                            y + halfHeight,
                        )
                    )
            }
            return values
        }
        val cache = mutableMapOf<Triple<Cell, Boolean, Boolean>, String>()
        fun recognize(c: Cell, numeric: Boolean, original: Boolean = false): String =
            cache.getOrPut(Triple(c, numeric, original)) {
                val width = c.w * step
                val height = max(10, (c.h - abs(c.slope * c.w)).toInt() * step)
                val target =
                    floatArrayOf(
                        0f,
                        0f,
                        width.toFloat(),
                        0f,
                        width.toFloat(),
                        height.toFloat(),
                        0f,
                        height.toFloat(),
                    )
                val matrix = Matrix()
                if (!matrix.setPolyToPoly(c.corners, 0, target, 0, 4)) return@getOrPut ""
                val cell = Bitmap.createBitmap(width + 8, height + 8, Bitmap.Config.ARGB_8888)
                try {
                    val canvas = Canvas(cell)
                    canvas.drawColor(Color.WHITE)
                    canvas.translate(4f, 4f)
                    canvas.clipRect(0, 0, width, height)
                    canvas.drawBitmap(bitmap, matrix, Paint(Paint.FILTER_BITMAP_FLAG))
                    val cropHeight = min(height - height / 3, max(32, width / 5))
                    val line =
                        if (original)
                            Bitmap.createBitmap(
                                cell,
                                max(1, width / 25),
                                (height - cropHeight) / 2 + 4,
                                width - width / 12,
                                cropHeight,
                            )
                        else prepareLine(cell)
                    try {
                        read(line, numeric).trim()
                    } finally {
                        if (line !== cell) line.recycle()
                    }
                } finally {
                    cell.recycle()
                }
            }

        val numbers = runCatching { PrintedNumbers(bitmap) }.getOrNull()
        fun printed(cell: Cell): String =
            numbers
                ?.inside(
                    Rect(
                        cell.x * step,
                        cell.y * step,
                        (cell.x + cell.w) * step,
                        (cell.y + cell.h) * step,
                    )
                )
                .orEmpty()
        fun numeric(cell: Cell, role: String): String {
            val text =
                printed(cell).replace(Regex("""\s*:\s*"""), ":").replace(Regex("""\s*/\s*"""), "/")
            val valid =
                when (role) {
                    "date" -> Regex("""\d{1,4}/\d{1,2}/\d{2,4}""").containsMatchIn(text)
                    "section" -> text.matches(Regex("""\d{1,3}"""))
                    "code" -> text.matches(Regex("""\d{6,10}"""))
                    else -> Regex("""\d{1,2}:\d{2}""").findAll(text).count() == 2
                }
            if (valid) return text
            if (role == "section") {
                val plain = recognize(cell, true, true)
                if (plain.matches(Regex("""\d{1,3}"""))) return plain
            }
            return recognize(cell, true)
        }
        fun slopeAt(anchor: Cell): Double {
            val nearby =
                cells
                    .filter {
                        it.h <= anchor.h * 1.5 && it.w > w / 12 && abs(it.cy - anchor.cy) < h / 12
                    }
                    .map { it.slope }
                    .sorted()
            return nearby.getOrNull(nearby.size / 2) ?: anchor.slope
        }
        val rows = mutableListOf<Map<String, String>>()
        var lastHeader = -1
        val headers = mutableListOf<Pair<Cell, Map<String, Cell>>>()
        for (candidate in cells.sortedBy { it.cy }) {
            if (candidate.cy <= lastHeader || candidate.h > h / 9) continue
            val rowSlope = slopeAt(candidate)
            val peers =
                cells.filter {
                    abs(it.cy - candidate.cy - rowSlope * (it.cx - candidate.cx)) <
                        max(6.0, candidate.h * 0.65) && it.h <= candidate.h * 2
                }
            if (peers.size < 3) continue
            if (
                headers.isNotEmpty() &&
                    peers.any { c ->
                        Regex("""\d{1,2}:\d{2}|\d{6,10}""").containsMatchIn(printed(c))
                    }
            )
                continue
            val columns =
                peers
                    .mapNotNull { c ->
                        (ScheduleGrid.role(recognize(c, false))
                                ?: ScheduleGrid.role(recognize(c, false, true))
                                ?: ScheduleGrid.role(readSource(bounds(c))))
                            ?.let { it to c }
                    }
                    .toMap()
                    .toMutableMap()

            if (headers.isNotEmpty() && columns.size < 2) continue
            val unknown = peers.filter { it !in columns.values }
            for (c in unknown) {
                val samples =
                    cells
                        .filter {
                            c.cx in it.x until it.x + it.w && it.cy > c.cy && it.w < c.w * 1.5
                        }
                        .sortedBy { it.cy }
                        .take(4)
                        .map { printed(it) }
                val inferred =
                    when {
                        samples.any { Regex("""\d{1,4}/\d{1,2}/\d{2,4}""").containsMatchIn(it) } ->
                            "date"
                        samples.count { it.matches(Regex("""\d{7,10}""")) } >= 2 -> "code"
                        samples.count { it.matches(Regex("""\d{1,2}""")) } >= 2 -> "section"
                        samples.count { ":" in it } >= 2 &&
                            "lecture" in columns &&
                            "exam" !in columns -> "exam"
                        samples.count { ":" in it } >= 2 &&
                            ("code" in columns || "section" in columns) -> "exam"
                        else -> null
                    }
                if (inferred != null && inferred !in columns) columns[inferred] = c
            }
            val remaining = peers.filter { it !in columns.values }
            if (
                "date" in columns &&
                    ("section" in columns || "code" in columns) &&
                    "exam" !in columns
            ) {
                val times =
                    remaining.filter { c ->
                        cells.count {
                            it.cx in c.x until c.x + c.w && it.cy > c.cy && ":" in printed(it)
                        } >= 3
                    }
                times.singleOrNull()?.let { columns["exam"] = it }
            }
            if ("section" in columns && "name" !in columns) {
                val names =
                    remaining.filter { c ->
                        cells
                            .filter { c.cx in it.x until it.x + it.w && it.y > c.cy }
                            .take(4)
                            .any { it.h > c.h * 3 && recognize(it, false, true).contains(" ") }
                    }
                if (names.size == 1) columns["name"] = names.first()
            }
            if (
                "date" in columns && "code" !in columns && "section" !in columns && peers.size == 4
            ) {
                val times =
                    peers.map { c ->
                        c to
                            cells
                                .filter {
                                    c.cx in it.x until it.x + it.w &&
                                        it.y > c.cy &&
                                        it.w < c.w * 1.5
                                }
                                .take(10)
                                .mapNotNull { ScheduleGrid.duration(printed(it)) }
                    }
                val lecture =
                    times.singleOrNull { (_, lengths) -> 50 in lengths && 75 in lengths }?.first
                val exam =
                    times
                        .singleOrNull { (_, lengths) ->
                            lengths.size >= 3 && lengths.all { it == 60 }
                        }
                        ?.first
                if (lecture != null && exam != null) {
                    columns.putIfAbsent("lecture", lecture)
                    columns.putIfAbsent("exam", exam)
                    peers.singleOrNull { it !in columns.values }?.let { columns["days"] = it }
                }
            }
            if (
                "date" !in columns ||
                    "exam" !in columns ||
                    !("code" in columns || "section" in columns || "lecture" in columns)
            )
                continue
            val header = columns.getValue("exam")
            headers += header to columns
            lastHeader = peers.maxOf { it.y + it.h }
        }
        for ((i, pair) in headers.withIndex()) {
            val (header, columns) = pair
            val limit = headers.getOrNull(i + 1)?.first?.y ?: h
            val body = cells.filter { it.cy > header.at(it.cx) + header.h / 2 && it.cy < limit }
            val anchors =
                body.filter { header.cx in it.x until it.x + it.w && it.w < 1.6 * header.w }
            check(anchors.isNotEmpty()) { "تعذرت قراءة صفوف الجدول" }
            for (anchor in anchors.sortedBy { it.cy }) {
                val slope = slopeAt(anchor)
                val fields =
                    columns.mapValues { (role, col) ->
                        val y = anchor.cy + slope * (col.cx - anchor.cx)
                        val options =
                            body.filter {
                                col.cx in it.x until it.x + it.w &&
                                    it.w < col.w * 1.6 &&
                                    it.w > col.w * 0.5 &&
                                    y >= it.y - anchor.h * 0.25 &&
                                    y <= it.y + it.h + anchor.h * 0.25
                            }
                        val cell =
                            options.minByOrNull {
                                max(0.0, abs(it.cy - y) - it.h / 2.0) * 100 + abs(it.cy - y) / it.h
                            }
                        when {
                            cell == null -> ""
                            role in setOf("exam", "lecture", "code", "section", "date") ->
                                numeric(cell, role)
                            role == "days" ->
                                (dayReadings(cell) +
                                        listOf(
                                            recognize(cell, false),
                                            recognize(cell, false, true),
                                        ))
                                    .maxByOrNull {
                                        com.exammate.util.NormalizationUtils.parseDayGroup(it).size
                                    }
                                    .orEmpty()
                            else -> {
                                sequenceOf(
                                        { recognize(cell, false) },
                                        { recognize(cell, false, true) },
                                        { readSource(bounds(cell)) },
                                    )
                                    .map { it().trim { ch -> !ch.isLetterOrDigit() } }
                                    .firstOrNull { it.count { c -> c in 'ا'..'ي' } >= 4 }
                                    .orEmpty()
                            }
                        }
                    }
                rows += fields
            }
        }
        return rows
    }

    private fun prepareLine(cell: Bitmap): Bitmap {
        val w = cell.width
        val h = cell.height
        val pixels = IntArray(w * h)
        cell.getPixels(pixels, 0, w, 0, 0, w, h)
        val inset = max(8, w / 24)
        val top = max(8, h / 5)
        if (w <= inset * 2 || h <= top * 2) return cell
        val histogram = IntArray(256)
        for (y in top until h - top) for (x in inset until w - inset) {
            val p = pixels[y * w + x]
            val gray = ((p shr 16 and 255) + 2 * (p shr 8 and 255) + (p and 255)) / 4
            histogram[gray]++
            pixels[y * w + x] = gray
        }
        val count = histogram.sum()
        val total = histogram.indices.sumOf { it.toDouble() * histogram[it] }
        var lower = 0
        var sum = 0.0
        var best = 0.0
        var threshold = 0
        for (i in 0 until 255) {
            lower += histogram[i]
            sum += i.toDouble() * histogram[i]
            if (lower == 0 || lower == count) continue
            val diff = sum / lower - (total - sum) / (count - lower)
            val variance = lower.toDouble() * (count - lower) * diff * diff
            if (variance > best) {
                threshold = i
                best = variance
            }
        }
        var l = w
        var r = 0
        var t = h
        var b = 0
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val ink = x in inset until w - inset && y in top until h - top && pixels[i] <= threshold
            pixels[i] = if (ink) Color.BLACK else Color.WHITE
            if (ink) {
                l = min(l, x)
                r = max(r, x)
                t = min(t, y)
                b = max(b, y)
            }
        }
        cell.setPixels(pixels, 0, w, 0, 0, w, h)
        if (l >= r || t >= b) return cell
        val factor = (36.0 / (b - t + 1)).coerceIn(1.0, 3.0)
        val width = ((r - l + 1) * factor).toInt()
        val height = ((b - t + 1) * factor).toInt()
        return Bitmap.createBitmap(width + 16, height + 16, Bitmap.Config.ARGB_8888).also { line ->
            val canvas = Canvas(line)
            canvas.drawColor(Color.WHITE)
            canvas.drawBitmap(
                cell,
                Rect(l, t, r + 1, b + 1),
                Rect(8, 8, width + 8, height + 8),
                Paint(Paint.FILTER_BITMAP_FLAG),
            )
        }
    }
}
