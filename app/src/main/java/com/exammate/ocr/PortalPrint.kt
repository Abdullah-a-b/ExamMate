package com.exammate.ocr

import android.graphics.Rect
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Compare tiny printed labels at the portal's reference font size. Scores are normalised
 * correlations; competing labels need a clear margin.
 */
internal class PortalPrint(private val pixel: (Int, Int) -> Int, private val scale: Double) {
    private data class Glyph(val word: String, val width: Int, val values: List<Int>)

    private val samples =
        listOf(
            Glyph("d0", 5, "04400a4280800809109070180953801331000000".map { it.digitToInt(16) }),
            Glyph("d4", 5, "002000371117100290e0540b2246e30013010001".map { it.digitToInt(16) }),
            Glyph("d8", 5, "28c40c2291a11b078881d00a1965a303000".map { it.digitToInt(16) }),
            Glyph("d0", 5, "08b70442306404491035540441867000000".map { it.digitToInt(16) }),
            Glyph("d5", 5, "8dc7072100c55103229000182466600000010000".map { it.digitToInt(16) }),
            Glyph("d1", 5, "00100097510112010040102402022001010".map { it.digitToInt(16) }),
            Glyph(
                "س ن",
                19,
                "0000000000000000000001201000000000010000010600000010100300200091001015033070052109001401704408009000b10220071340600a110900321072231201563353018028110000024542001164300000000011000001001010000000000000000100000"
                    .map { it.digitToInt(16) },
            ),
            Glyph(
                "ح ث",
                15,
                "00103010000000000032100000110011012081026a620060200e02101160082000f000000a0146030c110001a0013434400385430010000100450100000000000267510000000000001000"
                    .map { it.digitToInt(16) },
            ),
            Glyph(
                "س",
                13,
                "0000000000000000000000000000000000305000000205170800009003106080000a11032727000080026453400009105200000100279110000000000110010100"
                    .map { it.digitToInt(16) },
            ),
            Glyph(
                "ن",
                8,
                "000000000001101000013040000021600040007000a2007000d0008002b103600048c5400000110000100000"
                    .map { it.digitToInt(16) },
            ),
            Glyph(
                "ث",
                10,
                "00000001000002410000001461200000001060001221008100012100810003542382110010002000000000000000000000000000000000"
                    .map { it.digitToInt(16) },
            ),
            Glyph(
                "مدمج",
                19,
                "20201010100201011100201210010000201001038803a750880677310102435209007180300102388765934c48474111b111001010011000011911200102101012110"
                    .map { it.digitToInt(16) },
            ),
            Glyph(
                "وجاهي",
                24,
                "1101000001101620100110011011101146501d101101100103000201114a0e267436a4001002112169553d022772311112b0001274960d3137536200209021822001010100004001006ebe7100100010213da300020132102202300001110002"
                    .map { it.digitToInt(16) },
            ),
            Glyph(
                "3",
                6,
                "0101000277302122a000138003ac500010701332d0011302".map { it.digitToInt(16) },
            ),
            Glyph(
                "0",
                6,
                "0132401465600b0080090070092070074370032230000000".map { it.digitToInt(16) },
            ),
            Glyph("d0", 5, "0101017771442428203572034552330a950".map { it.digitToInt(16) }),
            Glyph("d8", 5, "0300048980f11a072491b43c1d20a15ba71".map { it.digitToInt(16) }),
            Glyph(
                "d1",
                6,
                "000000012101047510036511003300004410003401001200".map { it.digitToInt(16) },
            ),
            Glyph("d5", 5, "0001048840a130092300653a0010703258112110".map { it.digitToInt(16) }),
            Glyph("d2", 6, "133301025711200a00014800118010091002263313".map { it.digitToInt(16) }),
            Glyph("d4", 5, "040001a1000811153050d88b11355100000".map { it.digitToInt(16) }),
            Glyph("d9", 5, "0110065360f02b0a1192041c01277027301".map { it.digitToInt(16) }),
        )

    fun label(rect: Rect, allowed: Set<String>, threshold: Double, margin: Double): String {
        val scores =
            samples
                .filter { it.word in allowed }
                .map { g ->
                    val h = g.values.size / g.width
                    val mean = g.values.average()
                    val norm = g.values.sumOf { (it - mean) * (it - mean) }
                    var best = 0.0
                    val step = scale.roundToInt().coerceAtLeast(1)
                    for (y in rect.top until rect.bottom - (h * scale).toInt() step step) for (x in
                        rect.left until rect.right - (g.width * scale).toInt() step step) {
                        var sum = 0.0
                        var sum2 = 0.0
                        var product = 0.0
                        for (i in g.values.indices) {
                            val ink =
                                (255 -
                                        pixel(
                                            x + (i % g.width * scale).roundToInt(),
                                            y + (i / g.width * scale).roundToInt(),
                                        ))
                                    .coerceAtMost(180)
                            sum += ink
                            sum2 += ink * ink
                            product += (g.values[i] - mean) * ink
                        }
                        val variance = sum2 - sum * sum / g.values.size
                        if (variance > 1) best = maxOf(best, product / sqrt(variance * norm))
                    }
                    g.word to best
                }
                .groupBy { it.first }
                .map { (_, v) -> v.maxBy { it.second } }
                .sortedByDescending { it.second }
        val first = scores.firstOrNull() ?: return ""
        return if (
            first.second >= threshold &&
                first.second - (scores.getOrNull(1)?.second ?: 0.0) >= margin
        )
            first.first
        else ""
    }
}
