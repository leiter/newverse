package com.together.newverse.ui.theme.spec

import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * One brand colour turned into the primary family, for the seller's brand editor.
 *
 * The seller picks the colour that fills buttons and bars; it is kept exactly as
 * `primary.t40`, the tone the light scheme fills with. The other tones the
 * semantic mapping uses (t10, t20, t80, t90) are made from it in CIELAB: same hue,
 * lightness L* = the tone's number, chroma reduced only as far as sRGB requires.
 * Nothing guarantees the result is readable; [ThemeSpec.withBrandColour] callers
 * check it with [resolveTheme], as every theme is checked.
 */
object BrandColour {

    /** The tones the primary family carries, as the semantic mapping reads them. */
    val PRIMARY_TONES = listOf(10, 20, 40, 80, 90)

    /**
     * Brand colours offered as a start in the editor, each dark enough for white
     * text: the bundled green first, then blue, soil, aubergine, red, teal.
     */
    val SUGGESTIONS = listOf("#0A6308", "#0B4F8A", "#5A3E2B", "#5B2A5E", "#8C1D18", "#00695C")

    /** The tone the picked colour is kept at. */
    const val SEED_TONE = 40

    /** The family for [seedHex], or null when it is not `#RRGGBB`. */
    fun family(seedHex: String): Map<String, String>? {
        val seed = parseRgb(seedHex) ?: return null
        val lab = toLab(seed)
        val chroma = sqrt(lab[1] * lab[1] + lab[2] * lab[2])
        val hue = atan2(lab[2], lab[1])
        return PRIMARY_TONES.associate { tone ->
            "t$tone" to if (tone == SEED_TONE) toHex(seed) else toHex(inGamut(tone.toDouble(), chroma, hue))
        }
    }

    /** `#RRGGBB` in capitals, or null when [hex] is not a colour. */
    fun normalise(hex: String): String? = parseRgb(hex)?.let(::toHex)

    // --- colour maths (sRGB D65 ↔ CIELAB) ----------------------------------

    private fun parseRgb(hex: String): DoubleArray? {
        val h = hex.trim().removePrefix("#")
        if (h.length != 6 || h.any { it.lowercaseChar() !in "0123456789abcdef" }) return null
        val v = h.toLong(16)
        return doubleArrayOf(((v shr 16) and 0xFF) / 255.0, ((v shr 8) and 0xFF) / 255.0, (v and 0xFF) / 255.0)
    }

    private fun toHex(rgb: DoubleArray): String = "#" + rgb.joinToString("") {
        (it.coerceIn(0.0, 1.0) * 255).roundToInt().toString(16).padStart(2, '0').uppercase()
    }

    /** The colour at lightness [l] with the most of [chroma] that sRGB can show. */
    private fun inGamut(l: Double, chroma: Double, hue: Double): DoubleArray {
        fun at(c: Double) = fromLab(l, c * cos(hue), c * sin(hue))
        var low = 0.0
        var high = chroma
        if (at(high).isInGamut()) return at(high)
        repeat(24) {
            val mid = (low + high) / 2
            if (at(mid).isInGamut()) low = mid else high = mid
        }
        return at(low)
    }

    private fun DoubleArray.isInGamut() = all { it in -0.0005..1.0005 }

    private fun linear(c: Double) = if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    private fun gamma(c: Double) = if (c <= 0.0031308) 12.92 * c else 1.055 * c.pow(1 / 2.4) - 0.055

    private const val XN = 0.95047
    private const val YN = 1.0
    private const val ZN = 1.08883

    private fun toLab(rgb: DoubleArray): DoubleArray {
        val (r, g, b) = rgb.map(::linear)
        val x = (0.4124 * r + 0.3576 * g + 0.1805 * b) / XN
        val y = (0.2126 * r + 0.7152 * g + 0.0722 * b) / YN
        val z = (0.0193 * r + 0.1192 * g + 0.9505 * b) / ZN
        fun f(t: Double) = if (t > 216.0 / 24389) cbrt(t) else (24389.0 / 27 * t + 16) / 116
        return doubleArrayOf(116 * f(y) - 16, 500 * (f(x) - f(y)), 200 * (f(y) - f(z)))
    }

    private fun fromLab(l: Double, a: Double, b: Double): DoubleArray {
        val fy = (l + 16) / 116
        val fx = fy + a / 500
        val fz = fy - b / 200
        fun inv(t: Double) = if (t * t * t > 216.0 / 24389) t * t * t else (116 * t - 16) / (24389.0 / 27)
        val x = inv(fx) * XN
        val y = inv(fy) * YN
        val z = inv(fz) * ZN
        return doubleArrayOf(
            gamma(3.2406 * x - 1.5372 * y - 0.4986 * z),
            gamma(-0.9689 * x + 1.8758 * y + 0.0415 * z),
            gamma(0.0557 * x - 0.2040 * y + 1.0570 * z),
        )
    }
}

/** The colour the brand fills with: `primary.t40`. */
val ThemeSpec.brandColour: String? get() = palette[ColorFamily.Primary.key]?.get("t${BrandColour.SEED_TONE}")

/**
 * This theme with its primary family made from [hex] ([BrandColour.family]);
 * unchanged when [hex] is not a colour. Everything else stays: the brand colour is
 * the one thing a seller sets here.
 */
fun ThemeSpec.withBrandColour(hex: String): ThemeSpec {
    val family = BrandColour.family(hex) ?: return this
    return copy(palette = palette + (ColorFamily.Primary.key to family))
}

/** Why [spec] cannot be used, in light and dark; empty when it can. */
fun themeProblems(spec: ThemeSpec): List<String> = listOf(false, true).flatMap { dark ->
    (resolveTheme(spec, dark) as? ThemeResolution.Invalid)?.problems.orEmpty()
}
