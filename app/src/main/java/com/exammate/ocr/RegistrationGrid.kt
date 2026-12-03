package com.exammate.ocr

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import com.exammate.util.NormalizationUtils
import com.googlecode.tesseract.android.TessBaseAPI

/** Detect persistent column rules and read registration cells at their native positions. */
internal object RegistrationGrid {
    // Binary shapes of isolated Arabic weekday initials in the printed portal font.
    // Compare each glyph separately and reject unfamiliar shapes rather than inferring a day pair.
    private val glyphs =
        mapOf(
                "ن" to
                    "00001110000/00000000010/00000000011/00000000011/00000000011/01000000011/11100000011/11100000011/11100000011/11000000011/11000000011/11100000111/11100000111/01111111110/00111111100",
                "س" to
                    "000000000000001100011/000000000110001100011/000000000110001100011/011000000110001100011/011000000110001100011/111000000110001100011/111000000110011100111/111000000111111111111/111000000111111111111/111000000110000000000/011000001110000000000/011111111100000000000/000111111100000000000",
                "ث" to
                    "0000001000000/0000011000000/0000111100000/0000111100000/0000000000011/0000000000111/1100000000111/1100000000111/1100000000011/1100000000111/1100000000111/1111000111111/0011111111111",
                "ح" to
                    "0011111000/0011111110/0000001110/0000000111/0000000111/0000000011/0000000011/0000000111/0000001111/0011111111/0111000000/1110000000/1110000000/0110000000/0111111100/0011111000",
            )
            .mapValues { it.value.split("/") }

    /**
     * Find header-coloured bands in a full portal screenshot. The actual grid reader validates
     * column headings and numeric anchors before accepting a band.
     */
    fun screenshotTable(photo: Bitmap): Bitmap? {
        val w = photo.width
        val h = photo.height
        val runs = mutableListOf<IntRange>()
        for (y in 0 until h step 2) {
            var blue = 0
            var total = 0
            for (x in 0 until w step maxOf(1, w / 100)) {
                val c = photo.getPixel(x, y)
                if (Color.blue(c) > Color.red(c) + 45 && Color.green(c) < 115) blue++
                total++
            }
            if (blue * 3 < total * 2) continue
            if (runs.isEmpty() || y - runs.last().last > 4) runs.add(y..y)
            else runs[runs.lastIndex] = runs.last().first..y
        }
        val candidates = runs.filter { it.first > h / 8 && it.count() in w / 40..w / 6 }
        val band = candidates.maxByOrNull { band ->
            val ys = band.first + 2 until band.last - 1 step 2
            val delta = maxOf(2, w / 320)
            // Column dividers persist through the header, unlike letters in a banner or footer.
            (delta until w - delta).count { x ->
                ys.count { y ->
                    val center = Color.green(photo.getPixel(x, y))
                    center > maxOf(Color.green(photo.getPixel(x-delta, y)), Color.green(photo.getPixel(x+delta, y))) + 3
                } > ys.count() / 2
            }
        } ?: return null
        val top = maxOf(0, band.first - w / 80)
        val bottom = runs.firstOrNull { it.first > band.last }?.first ?: h
        return Bitmap.createBitmap(photo, 0, top, w, bottom - top)
    }

    fun read(
        photo: Bitmap,
        reader: TessBaseAPI,
        portal: Boolean = false,
        numbers: TessBaseAPI? = null,
    ): List<Map<String, String>> {
        val w = photo.width
        val h = photo.height
        if (w < 160 || h < 100) return emptyList()
        val pixels = IntArray(w * h)
        photo.getPixels(pixels, 0, w, 0, 0, w, h)
        fun gray(x: Int, y: Int) = Color.green(pixels[y * w + x])
        val delta = (w / 320).coerceIn(2, 8)
        val sample = (h / 180).coerceAtLeast(1)
        val ys = h / 7 until h - h / 40 step sample
        val rules = mutableListOf<Int>()
        for (x in delta until w - delta) {
            val hits =
                ys.count { y -> gray(x, y) + 2 < minOf(gray(x - delta, y), gray(x + delta, y)) }
            if (hits > ys.count() * 0.55) {
                if (rules.isEmpty() || x - rules.last() > delta) rules.add(x)
                else rules[rules.lastIndex] = x
            }
        }
        val headerBand = (0 until minOf(h, w / 4)).filter { y -> gray(w / 2, y) < 115 }
        fun read(
            rect: Rect,
            inverse: Boolean = false,
            cutoff: Int = 180,
            mask: Rect? = null,
            line: Boolean = false,
            engine: TessBaseAPI = reader,
        ): String {
            val cropped = Bitmap.createBitmap(rect.width(), rect.height(), Bitmap.Config.ARGB_8888)
            val data =
                IntArray(rect.width() * rect.height()) { i ->
                    val g = gray(rect.left + i % rect.width(), rect.top + i / rect.width())
                    if (cutoff == 0) {
                        val v =
                            if (
                                mask?.contains(
                                    rect.left + i % rect.width(),
                                    rect.top + i / rect.width(),
                                ) == true
                            )
                                255
                            else g
                        return@IntArray Color.rgb(v, v, v)
                    }
                    if (
                        mask?.contains(rect.left + i % rect.width(), rect.top + i / rect.width()) !=
                            true && (if (inverse) g > cutoff else g < cutoff)
                    )
                        Color.BLACK
                    else Color.WHITE
                }
            cropped.setPixels(data, 0, rect.width(), 0, 0, rect.width(), rect.height())
            val scaled =
                Bitmap.createScaledBitmap(cropped, cropped.width * 3, cropped.height * 3, true)
            try {
                engine.pageSegMode =
                    if (line) TessBaseAPI.PageSegMode.PSM_SINGLE_LINE
                    else TessBaseAPI.PageSegMode.PSM_SINGLE_BLOCK
                engine.setImage(scaled)
                return engine.utF8Text.orEmpty().trim()
            } finally {
                scaled.recycle()
                cropped.recycle()
            }
        }
        fun readDays(d: Rect): String {
            val xs =
                (d.left until d.right).filter { x ->
                    (d.top until d.bottom).any { gray(x, it) < 210 }
                }
            val runs = mutableListOf<IntRange>()
            for (x in xs) if (runs.isEmpty() || x > runs.last().last + 1) runs.add(x..x)
            else runs[runs.lastIndex] = runs.last().first..x
            val initials =
                runs.asReversed().map { run ->
                    val ink = (d.top until d.bottom).filter { yy -> run.any { gray(it, yy) < 210 } }
                    val height = ink.last() - ink.first() + 1
                    val scores =
                        glyphs
                            .mapValues { (_, shape) ->
                                var difference = 0
                                for (iy in 0 until 20) for (ix in 0 until 20) {
                                    val sample =
                                        gray(
                                            run.first + ix * run.count() / 20,
                                            ink.first() + iy * height / 20,
                                        ) < 210
                                    if (
                                        sample !=
                                            (shape[iy * shape.size / 20][
                                                ix * shape[0].length / 20] == '1')
                                    )
                                        difference++
                                }
                                difference / 400.0 +
                                    kotlin.math.abs(
                                        run.count().toDouble() / height -
                                            shape[0].length.toDouble() / shape.size
                                    ) * 0.18
                            }
                            .entries
                            .sortedBy { it.value }
                    scores
                        .first()
                        .takeIf { it.value < 0.32 && scores[1].value - it.value > 0.04 }
                        ?.key
                }
            return if (initials.isNotEmpty() && initials.none { it == null })
                    initials.joinToString(" ")
                else NormalizationUtils.parseDayGroup(read(d, cutoff = 195)).joinToString(" ")
        }
        // The editable registration table has a subsection selector and eight header cells.
        if (headerBand.size > 10 && numbers != null) {
            val y = headerBand[headerBand.size / 5]
            val edges = mutableListOf<Int>()
            for (x in delta until w - delta) {
                if (headerBand.count { yy -> gray(x, yy) > maxOf(gray(x-delta, yy), gray(x+delta, yy)) + 4 } > headerBand.size / 2) {
                    if (edges.isEmpty() || x - edges.last() > delta) edges.add(x) else edges[edges.lastIndex] = x
                }
            }
            val dark = (0 until w).filter { gray(it,y) < 120 }
            if (dark.isNotEmpty()) {
                val dividers = listOf(dark.first()) + edges.filter { it in dark.first()+w/32..dark.last()-w/32 } + dark.last()
                if (dividers.size == 9) {
                    val bottom = headerBand.first().let { top ->
                        (top until h).firstOrNull { (dark.first()..dark.last() step delta).count { x -> gray(x,it) < 120 } < (dark.last()-dark.first()) / (2*delta) } ?: h
                    }
                    val lines = mutableListOf(bottom)
                    for (yy in bottom+4 until h) {
                        val xs = 0 until w step maxOf(1,w/100)
                        if (xs.count { gray(it,yy) < 245 } > xs.count() * .8 && yy-lines.last() > 4) lines.add(yy)
                    }
                    if (h-lines.last() > w/40) lines.add(h)
                    val rows = lines.zipWithNext().mapNotNull { (top,end) ->
                        if (end-top < 12) return@mapNotNull null
                        fun box(i:Int) = Rect(dividers[i]+2,top+3,dividers[i+1]-1,end-2)
                        val codeBox = box(7)
                        val icon = (codeBox.left until codeBox.right).firstOrNull { x ->
                            (codeBox.top until codeBox.bottom).any { yy -> Color.red(pixels[yy*w+x]) > gray(x,yy)+50 }
                        }
                        if (icon != null && icon > codeBox.centerX()) codeBox.right = icon
                        val code = read(codeBox, cutoff=0,line=true,engine=numbers).filter(Char::isDigit)
                        if (code.length !in 8..9) return@mapNotNull null
                        fun readLines(rect: Rect, engine: TessBaseAPI): List<String> {
                            val bands = mutableListOf<IntRange>()
                            for (yy in rect.top until rect.bottom) {
                                if ((rect.left until rect.right).count { gray(it, yy) < 150 } < 2) continue
                                if (bands.isEmpty() || yy - bands.last().last > maxOf(4, rect.height()/10)) bands.add(yy..yy)
                                else bands[bands.lastIndex] = bands.last().first..yy
                            }
                            return bands.map { band ->
                                read(Rect(rect.left, maxOf(rect.top,band.first-3), rect.right, minOf(rect.bottom,band.last+4)), cutoff=0, line=true, engine=engine)
                            }
                        }
                        val name = readLines(box(6),reader).joinToString(" ")
                        val times = Regex("""[0-2]?\d:[0-5]\d""").findAll(readLines(box(3),numbers).joinToString(" ")).map { it.value }.toList()
                        fun minutes(t:String) = t.substringBefore(':').toInt()*60+t.substringAfter(':').toInt()
                        val mode = if (times.size == 2) when(minutes(times[1])-minutes(times[0])) {
                            50 -> "مدمج"
                            75 -> "وجاهي"
                            else -> ""
                        } else ""
                        mapOf("courseCode" to code, "courseName" to name.substringBefore('/').trim(),
                            "days" to readDays(box(2)), "lectureStart" to times.firstOrNull().orEmpty(),
                            "deliveryMode" to mode.ifEmpty { name.substringAfter('/', "") })
                    }
                    if (rows.isNotEmpty()) return rows
                }
            }
        }
        val portalCols =
            if (portal && headerBand.size > 5) {
                val yy = headerBand[headerBand.size / 4]
                val dark = (0 until w).filter { gray(it, yy) < 125 }
                if (dark.isEmpty()) emptyList()
                else {
                    val left = dark.first()
                    val span = dark.last() - left
                    // The portal's nine-column timetable has a shared header template. Refine
                    // its approximate dividers against the contrast along the actual header.
                    listOf(0.0, .15, .28, .36, .43, .51, .595, .665, .9, 1.0)
                        .map { fraction ->
                            val middle = left + (span * fraction).toInt()
                            val radius = maxOf(2, span / 38)
                            if (fraction == 0.0 || fraction == 1.0) middle
                            else
                                (middle - radius..middle + radius)
                                    .filter { it in delta until w - delta }
                                    .maxBy { x ->
                                        headerBand.count { y ->
                                            gray(x, y) >
                                                (gray(x - delta, y) + gray(x + delta, y)) / 2 + 3
                                        } - kotlin.math.abs(x - middle).toDouble() / radius
                                    }
                        }
                        .zipWithNext()
                }
            } else emptyList()
        val cols = portalCols.ifEmpty { rules.zipWithNext() }.filter { (a, b) -> b - a > w / 32 }
        if (cols.size < 5) return emptyList()
        val printed = PrintedNumbers(photo)
        val codeRegex = Regex("""\d{6,10}""")
        val anchors = printed.positions().filter { codeRegex.matches(it.second) }
        val codeCol =
            cols.maxByOrNull { (a, b) -> anchors.count { it.first.centerX() in a..b } }
                ?: return emptyList()
        val codes =
            anchors
                .filter { it.first.centerX() in codeCol.first..codeCol.second }
                .sortedBy { it.first.centerY() }
        val allCodes = codes.toMutableList()
        if (portal && numbers != null && codeCol == cols.last() && headerBand.isNotEmpty()) {
            val start = headerBand.first()
            val xs = w/12 until w*11/12 step maxOf(2,w/120)
            val base = (start until h).firstOrNull { yy -> xs.count { gray(it,yy)<120 } < xs.count()/2 } ?: h
            var previous = base
            for (yy in base+5 until h-2) {
                if (yy-previous < w/25 || xs.count { x ->
                    gray(x,yy) < 249 && gray(x,yy)+1 < maxOf(gray(x,yy-2),gray(x,yy+2))
                } < xs.count()*.6) continue
                if (yy-previous > w/5) break
                if (allCodes.none { it.first.centerY() in previous..yy }) {
                    val rect = Rect(codeCol.first+2,previous+3,codeCol.second-1,yy-2)
                    val value = read(rect,cutoff=0,line=true,engine=numbers).trim()
                    if (value.matches(Regex("""\d{8,9}"""))) allCodes.add(rect to value)
                }
                previous = yy
            }
        }
        if (portal && numbers != null && cols.size == 9 && codeCol == cols.last()) {
            val clockCol = cols[4]
            val clocks = printed.positions().filter { (r,text) ->
                r.centerX() in clockCol.first..clockCol.second && Regex("""\d{1,2}:\d{2}""").matches(text)
            }
            for ((clock, _) in clocks) {
                val y = clock.centerY()
                val radius = maxOf(clock.height(), w/60)
                if (allCodes.any { kotlin.math.abs(it.first.centerY()-y) < radius }) continue
                val rect = Rect(codeCol.first+1,maxOf(0,y-radius),codeCol.second,minOf(h,y+radius))
                val code = sequenceOf(0,180,210).map { read(rect,cutoff=it,line=true,engine=numbers).trim() }
                    .firstOrNull { Regex("""\d{8,9}""").matches(it) } ?: continue
                allCodes.add(rect to code)
            }
        }
        val rowCodes = allCodes.sortedBy { it.first.centerY() }
        if (rowCodes.isEmpty()) return emptyList()

        val probe = codeCol.first + delta * 2
        val dark = (0 until rowCodes.first().first.top).filter { gray(probe, it) < 110 }
        if (dark.size < 8) return emptyList()
        val headerTop =
            dark.last().let { last ->
                (last downTo 1).firstOrNull { gray(probe, it - 1) >= 110 } ?: 0
            }
        val headerBottom = dark.last() + 1
        val headers =
            cols.associateWith { (a, b) ->
                NormalizationUtils.normalizeCourseName(
                    read(Rect(a + delta, headerTop + 2, b - delta, headerBottom - 2), true, 125)
                )
            }
        val credits =
            headers.keys.singleOrNull { "ساع" in headers.getValue(it) }
                ?: cols.getOrNull(5)?.takeIf { portal && cols.size == 9 }
        val nameCol =
            headers.keys.singleOrNull { headers.getValue(it).contains("اسم") }
                ?: cols.getOrNull(7)?.takeIf { portal && cols.size == 9 && codeCol == cols.last() }
                ?: return emptyList()
        val daysCol =
            headers.keys.singleOrNull { Regex("يام|يوم").containsMatchIn(headers.getValue(it)) }
                ?: cols.getOrNull(3)?.takeIf { portal && cols.size == 9 && codeCol == cols.last() }
                ?: return emptyList()
        val timeCol =
            cols.singleOrNull { (a, b) ->
                printed.positions().any {
                    it.first.centerY() > headerBottom &&
                        it.first.centerX() in a..b &&
                        Regex("""\d{1,2}:\d{2}""").matches(it.second)
                }
            } ?: return emptyList()
        val unit = (cols.last().second - cols.first().first) / 518.0
        val tiny = PortalPrint(::gray, unit)
        return rowCodes.mapIndexed { i, (box, code) ->
            val y = box.centerY()
            val top = if (i == 0) headerBottom else (rowCodes[i - 1].first.centerY() + y) / 2
            val bottom =
                if (i == rowCodes.lastIndex) minOf(h, y + (y - top))
                else (rowCodes[i + 1].first.centerY() + y) / 2
            fun cell(col: Pair<Int, Int>) =
                Rect(col.first + delta, top + 2, col.second - delta, bottom - 2)
            val nameCell = cell(nameCol)
            // Delivery badges have a tinted background distinct from the white name cell.
            fun tinted(x: Int, y: Int): Boolean {
                val c = pixels[y * w + x]
                return Color.red(c) in 227..249 && Color.blue(c) - Color.red(c) >= 5
            }
            val window = (box.height() * 0.85).toInt().coerceAtLeast(6)
            val points = mutableListOf<Pair<Int, Int>>()
            for (by in
                nameCell.top + window / 2 until nameCell.bottom - window / 2 step 2) for (bx in
                nameCell.left + window / 2 until nameCell.right - window / 2 step 2) {
                var count = 0
                var samples = 0
                for (yy in by - window / 2..by + window / 2 step 2) for (xx in
                    bx - window / 2..bx + window / 2 step 2) {
                    samples++
                    if (tinted(xx, yy)) count++
                }
                if (count > samples * 0.82) points.add(bx to by)
            }
            val badge =
                if (points.size < 5) null
                else
                    Rect(
                            points.minOf { it.first } - window / 2,
                            points.minOf { it.second } - window / 2,
                            points.maxOf { it.first } + window / 2 + 1,
                            points.maxOf { it.second } + window / 2 + 1,
                        )
                        .apply { intersect(nameCell) }
            val mode =
                badge
                    ?.let { rect ->
                        sequenceOf(196, 0, 175)
                            .map { read(rect, cutoff = it, line = true) }
                            .firstOrNull { NormalizationUtils.detectDeliveryMode(it) != "UNKNOWN" }
                    }
                    .orEmpty()
            val lines = mutableListOf<IntRange>()
            for (yy in nameCell.top until nameCell.bottom) {
                val ink =
                    (nameCell.left until nameCell.right).count { xx ->
                        badge?.contains(xx, yy) != true && gray(xx, yy) < 135
                    }
                if (ink < 2) continue
                if (lines.isEmpty() || yy - lines.last().last > 4) lines.add(yy..yy)
                else lines[lines.lastIndex] = lines.last().first..yy
            }
            val maskedName =
                lines
                    .filter { it.count() > 2 }
                    .joinToString(" ") { ink ->
                        val rect =
                            Rect(
                                nameCell.left,
                                maxOf(nameCell.top, ink.first - 3),
                                nameCell.right,
                                minOf(nameCell.bottom, ink.last + 4),
                            )
                        read(rect, cutoff = 0, mask = badge, line = true).ifBlank {
                            read(rect, cutoff = 160, mask = badge, line = true)
                        }
                    }
                    .replace(Regex("""\s+"""), " ")
                    .trim()
            // A badge mask can cover part of a wrapped title when JPEG colour bleeds
            // into the neighbouring line. Read the unmasked cell independently.
            val name =
                if (maskedName.trim().split(Regex("""\s+""")).size <= 1) {
                    val words = read(nameCell, cutoff = 0).split(Regex("""\s+"""))
                    val candidate =
                        words
                            .filter { NormalizationUtils.detectDeliveryMode(it) == "UNKNOWN" }
                            .joinToString(" ")
                            .trim()
                    val suffix =
                        com.exammate.domain.parser.CourseParser.cleanPrintedName(maskedName)
                    val full = com.exammate.domain.parser.CourseParser.cleanPrintedName(candidate)
                    if (suffix.isNotBlank() && full.endsWith(" $suffix")) full
                    else {
                        // A wrapped line above the badge belongs to the same registration cell.
                        val lastLine = lines.lastOrNull { it.count() > 2 }
                        val upperBottom = lastLine?.first?.minus(3) ?: nameCell.top
                        val upperInk =
                            (nameCell.top until upperBottom).filter { yy ->
                                (nameCell.left until nameCell.right).count { gray(it, yy) < 110 } >=
                                    3
                            }
                        if (suffix.isEmpty() || upperInk.size < 5) maskedName
                        else {
                            val upper =
                                Rect(
                                    nameCell.left,
                                    maxOf(nameCell.top, upperInk.first() - 3),
                                    nameCell.right,
                                    minOf(upperBottom, upperInk.last() + 4),
                                )
                            val prefix = read(upper, cutoff = 0, line = true).trim()
                            if (
                                prefix.count(Char::isLetter) >= 4 &&
                                    prefix !in maskedName &&
                                    NormalizationUtils.detectDeliveryMode(prefix) == "UNKNOWN"
                            )
                                "$prefix $maskedName"
                            else maskedName
                        }
                    }
                } else maskedName
            val day = readDays(cell(daysCol))
            fun stripe(col: Pair<Int, Int>) =
                cell(col).apply {
                    this.top = maxOf(this.top, y - (unit * 10).toInt())
                    this.bottom = minOf(this.bottom, y + (unit * 10).toInt())
                }
            fun printedLabel(col: Pair<Int, Int>, choices: Set<String>) =
                if (portal) tiny.label(stripe(col), choices, 0.58, 0.03) else ""
            val dayGroup = printedLabel(daysCol, setOf("س ن", "ح ث")).ifEmpty { day }
            val actualMode =
                if (portal && mode.isBlank())
                    sequenceOf(1.0, .93, 1.08, .85).map { factor ->
                        PortalPrint(::gray,unit*factor).label(nameCell, setOf("مدمج", "وجاهي"), 0.52, 0.035)
                    }.firstOrNull { it.isNotBlank() }.orEmpty()
                else mode
            val hours =
                credits
                    ?.let { col ->
                        printed.inside(cell(col)).trim().ifEmpty {
                            printedLabel(col, setOf("0", "3"))
                        }
                    }
                    .orEmpty()
            val latin = printed.inside(cell(timeCol))
            val clock = Regex("""(?:[01]?\d|2[0-3]):[0-5]\d""")
            val readings =
                numbers
                    ?.let { eng ->
                        listOf(0, 190, 215).map {
                            read(stripe(timeCol), cutoff = it, line = true, engine = eng)
                                .replace(" ", "")
                        }
                    }
                    .orEmpty()
            val voted =
                readings
                    .map {
                        if (it.matches(Regex("""\d{4}"""))) it.take(2) + ":" + it.takeLast(2)
                        else it
                    }
                    .filter(clock::matches)
                    .groupingBy { it }
                    .eachCount()
                    .maxByOrNull { it.value }
            val rawTime =
                if (
                    voted != null &&
                        (voted.value >= 2 ||
                            (latin.matches(Regex("""\d{4}""")) &&
                                voted.key.replace(":", "") == latin))
                )
                    voted.key
                else latin
            val time =
                when {
                    rawTime.matches(Regex("""\d{1,2}:\d{2}""")) -> rawTime
                    rawTime.matches(Regex("""\d{4}""")) ->
                        rawTime.take(2) + ":" + rawTime.takeLast(2)
                    portal -> {
                        val center = (timeCol.first + timeCol.second) / 2
                        val digits =
                            listOf(-8.0, -3.5, 4.0, 9.0).map { offset ->
                                val xx = center + (offset * unit).toInt()
                                val region =
                                    Rect(
                                        xx - (5 * unit).toInt(),
                                        y - (8 * unit).toInt(),
                                        xx + (5 * unit).toInt(),
                                        y + (8 * unit).toInt(),
                                    )
                                tiny
                                    .label(
                                        region,
                                        setOf("d0", "d1", "d2", "d4", "d5", "d8", "d9"),
                                        0.57,
                                        0.015,
                                    )
                                    .removePrefix("d")
                            }
                        val minute =
                            Regex("""[:.](\d{2})$""").find(rawTime)?.groupValues?.get(1)
                                ?: digits.drop(2).joinToString("")
                        val hour =
                            digits.take(2).joinToString("").takeIf { it.length == 2 }
                                ?: voted?.key?.substringBefore(":").orEmpty()
                        if (
                            hour.length == 2 &&
                                minute.length == 2 &&
                                hour.toInt() in 0..23 &&
                                minute.toInt() in 0..59
                        )
                            "$hour:$minute"
                        else ""
                    }
                    else -> rawTime
                }
            mapOf(
                "courseCode" to code,
                "creditHours" to hours,
                "courseName" to name,
                "days" to dayGroup,
                "lectureStart" to time,
                "deliveryMode" to actualMode,
            )
        }
    }
}
