package com.together.newverse.ui.theme.spec

import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.together.newverse.ui.theme.BarColors
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** A [ThemeSpec] turned into Compose values, for one mode. */
@Immutable
data class ResolvedTheme(
    val id: String,
    val dark: Boolean,
    val colors: Map<ColorRole, Color>,
    val colorScheme: ColorScheme,
    val bar: BarColors,
    val typography: Typography,
    val shapes: Shapes,
    val dimens: AppDimens,
)

@Immutable
data class AppDimens(
    val spacing: Spacing,
    val radius: Radius,
    val elevation: Elevation,
    val stroke: Stroke,
) {
    @Immutable data class Spacing(
        val xxs: Dp, val xs: Dp, val s: Dp, val m: Dp, val l: Dp,
        val xl: Dp, val xxl: Dp, val x3l: Dp, val x4l: Dp, val x5l: Dp,
    )
    @Immutable data class Radius(
        val xs: Dp, val s: Dp, val m: Dp, val l: Dp, val xl: Dp, val xxl: Dp, val x3l: Dp,
    )
    @Immutable data class Elevation(val none: Dp, val low: Dp, val mid: Dp, val high: Dp, val top: Dp)
    @Immutable data class Stroke(val thin: Dp, val medium: Dp)
}

/** Either a usable theme or the reasons it is not. */
sealed interface ThemeResolution {
    data class Valid(val theme: ResolvedTheme) : ThemeResolution
    data class Invalid(val problems: List<String>) : ThemeResolution
}

/** WCAG AA for normal text. */
const val MIN_CONTRAST = 4.5

/**
 * Resolves [spec] for one mode through [SemanticMapping] and the spec's overrides,
 * and validates it: every reference must exist, every hex must parse, every text
 * role must be there, every number must be one Compose accepts, and every
 * [SemanticMapping.contrastPairs] pair must reach [MIN_CONTRAST]. A theme with any
 * problem is [ThemeResolution.Invalid]; callers fall back to the bundled one.
 */
fun resolveTheme(spec: ThemeSpec, dark: Boolean): ThemeResolution {
    val problems = mutableListOf<String>()
    val mode = if (dark) "dark" else "light"
    if (spec.schema > ThemeSpec.SCHEMA) {
        return ThemeResolution.Invalid(listOf("schema ${spec.schema} is newer than this app (${ThemeSpec.SCHEMA})"))
    }

    val mapping = (if (dark) SemanticMapping.dark else SemanticMapping.light).toMutableMap()
    val overrides = if (dark) spec.overrides.dark else spec.overrides.light
    overrides.forEach { (roleKey, refText) ->
        val role = ColorRole.of(roleKey)
        val ref = ToneRef.parse(refText)
        when {
            role == null -> problems += "$mode override: unknown role '$roleKey'"
            ref == null -> problems += "$mode override $roleKey: '$refText' is not family.tone"
            else -> mapping[role] = ref
        }
    }

    val colors = mutableMapOf<ColorRole, Color>()
    ColorRole.entries.forEach { role ->
        val ref = mapping[role]
        val hex = ref?.let { spec.palette[it.family]?.get(it.tone) }
        val color = hex?.let(::parseHex)
        when {
            ref == null -> problems += "$mode: no mapping for ${role.key}"
            hex == null -> problems += "$mode ${role.key}: palette has no $ref"
            color == null -> problems += "$mode ${role.key}: '$hex' is not #RRGGBB"
            else -> colors[role] = color
        }
    }

    SemanticMapping.contrastPairs.forEach { (fg, bg) ->
        val a = colors[fg]
        val b = colors[bg]
        if (a != null && b != null) {
            val ratio = contrast(a, b)
            if (ratio < MIN_CONTRAST) {
                problems += "$mode: ${fg.key} on ${bg.key} is ${(ratio * 100).toInt() / 100.0}:1, below $MIN_CONTRAST:1"
            }
        }
    }

    val styles = TextRole.entries.associateWith { role ->
        spec.typography.roles[role.key].also {
            if (it == null) problems += "typography: missing ${role.key}"
        }
    }

    problems += numberProblems(spec)

    if (problems.isNotEmpty()) return ThemeResolution.Invalid(problems)

    fun c(role: ColorRole) = colors.getValue(role)
    val font = fontFamily(spec.typography.font)
    fun t(role: TextRole) = styles.getValue(role)!!.let {
        TextStyle(
            fontFamily = font,
            fontWeight = FontWeight(it.weight),
            fontSize = it.size.sp,
            lineHeight = it.lineHeight.sp,
            letterSpacing = it.letterSpacing.sp,
            // A long German word that does not fit breaks at a syllable, with a
            // hyphen, rather than wherever the line ends ("Bestellun / g").
            hyphens = Hyphens.Auto,
            lineBreak = LineBreak.Paragraph,
        )
    }

    val scheme = if (dark) {
        darkColorScheme(
            primary = c(ColorRole.Primary), onPrimary = c(ColorRole.OnPrimary),
            primaryContainer = c(ColorRole.PrimaryContainer), onPrimaryContainer = c(ColorRole.OnPrimaryContainer),
            secondary = c(ColorRole.Secondary), onSecondary = c(ColorRole.OnSecondary),
            secondaryContainer = c(ColorRole.SecondaryContainer), onSecondaryContainer = c(ColorRole.OnSecondaryContainer),
            tertiary = c(ColorRole.Tertiary), onTertiary = c(ColorRole.OnTertiary),
            tertiaryContainer = c(ColorRole.TertiaryContainer), onTertiaryContainer = c(ColorRole.OnTertiaryContainer),
            error = c(ColorRole.Error), onError = c(ColorRole.OnError),
            errorContainer = c(ColorRole.ErrorContainer), onErrorContainer = c(ColorRole.OnErrorContainer),
            background = c(ColorRole.Background), onBackground = c(ColorRole.OnBackground),
            surface = c(ColorRole.Surface), onSurface = c(ColorRole.OnSurface),
            surfaceVariant = c(ColorRole.SurfaceVariant), onSurfaceVariant = c(ColorRole.OnSurfaceVariant),
            surfaceTint = c(ColorRole.Primary),
            surfaceContainerLowest = c(ColorRole.SurfaceContainerLowest),
            surfaceContainerLow = c(ColorRole.SurfaceContainerLow),
            surfaceContainer = c(ColorRole.SurfaceContainer),
            surfaceContainerHigh = c(ColorRole.SurfaceContainerHigh),
            surfaceContainerHighest = c(ColorRole.SurfaceContainerHighest),
            // In the dark the brightest container is the highest one.
            surfaceBright = c(ColorRole.SurfaceContainerHighest),
            surfaceDim = c(ColorRole.SurfaceContainerLowest),
            outline = c(ColorRole.Outline), outlineVariant = c(ColorRole.OutlineVariant),
            inverseSurface = c(ColorRole.InverseSurface), inverseOnSurface = c(ColorRole.InverseOnSurface),
            inversePrimary = c(ColorRole.InversePrimary),
        )
    } else {
        lightColorScheme(
            primary = c(ColorRole.Primary), onPrimary = c(ColorRole.OnPrimary),
            primaryContainer = c(ColorRole.PrimaryContainer), onPrimaryContainer = c(ColorRole.OnPrimaryContainer),
            secondary = c(ColorRole.Secondary), onSecondary = c(ColorRole.OnSecondary),
            secondaryContainer = c(ColorRole.SecondaryContainer), onSecondaryContainer = c(ColorRole.OnSecondaryContainer),
            tertiary = c(ColorRole.Tertiary), onTertiary = c(ColorRole.OnTertiary),
            tertiaryContainer = c(ColorRole.TertiaryContainer), onTertiaryContainer = c(ColorRole.OnTertiaryContainer),
            error = c(ColorRole.Error), onError = c(ColorRole.OnError),
            errorContainer = c(ColorRole.ErrorContainer), onErrorContainer = c(ColorRole.OnErrorContainer),
            background = c(ColorRole.Background), onBackground = c(ColorRole.OnBackground),
            surface = c(ColorRole.Surface), onSurface = c(ColorRole.OnSurface),
            surfaceVariant = c(ColorRole.SurfaceVariant), onSurfaceVariant = c(ColorRole.OnSurfaceVariant),
            surfaceTint = c(ColorRole.Primary),
            surfaceContainerLowest = c(ColorRole.SurfaceContainerLowest),
            surfaceContainerLow = c(ColorRole.SurfaceContainerLow),
            surfaceContainer = c(ColorRole.SurfaceContainer),
            surfaceContainerHigh = c(ColorRole.SurfaceContainerHigh),
            surfaceContainerHighest = c(ColorRole.SurfaceContainerHighest),
            surfaceBright = c(ColorRole.SurfaceContainerLowest),
            surfaceDim = c(ColorRole.SurfaceContainerHighest),
            outline = c(ColorRole.Outline), outlineVariant = c(ColorRole.OutlineVariant),
            inverseSurface = c(ColorRole.InverseSurface), inverseOnSurface = c(ColorRole.InverseOnSurface),
            inversePrimary = c(ColorRole.InversePrimary),
        )
    }

    val typography = Typography(
        displayLarge = t(TextRole.DisplayLarge), displayMedium = t(TextRole.DisplayMedium),
        displaySmall = t(TextRole.DisplaySmall),
        headlineLarge = t(TextRole.HeadlineLarge), headlineMedium = t(TextRole.HeadlineMedium),
        headlineSmall = t(TextRole.HeadlineSmall),
        titleLarge = t(TextRole.TitleLarge), titleMedium = t(TextRole.TitleMedium),
        titleSmall = t(TextRole.TitleSmall),
        bodyLarge = t(TextRole.BodyLarge), bodyMedium = t(TextRole.BodyMedium),
        bodySmall = t(TextRole.BodySmall),
        labelLarge = t(TextRole.LabelLarge), labelMedium = t(TextRole.LabelMedium),
        labelSmall = t(TextRole.LabelSmall),
    )

    val r = spec.radius
    val shapes = Shapes(
        extraSmall = RoundedCornerShape(r.xs.dp),
        small = RoundedCornerShape(r.s.dp),
        medium = RoundedCornerShape(r.m.dp),
        large = RoundedCornerShape(r.l.dp),
        extraLarge = RoundedCornerShape(r.x3l.dp),
    )

    val s = spec.spacing
    val e = spec.elevation
    val dimens = AppDimens(
        spacing = AppDimens.Spacing(
            s.xxs.dp, s.xs.dp, s.s.dp, s.m.dp, s.l.dp, s.xl.dp, s.xxl.dp, s.x3l.dp, s.x4l.dp, s.x5l.dp,
        ),
        radius = AppDimens.Radius(r.xs.dp, r.s.dp, r.m.dp, r.l.dp, r.xl.dp, r.xxl.dp, r.x3l.dp),
        elevation = AppDimens.Elevation(e.none.dp, e.low.dp, e.mid.dp, e.high.dp, e.top.dp),
        stroke = AppDimens.Stroke(spec.stroke.thin.dp, spec.stroke.medium.dp),
    )

    return ThemeResolution.Valid(
        ResolvedTheme(
            id = spec.id,
            dark = dark,
            colors = colors,
            colorScheme = scheme,
            bar = BarColors(
                container = c(ColorRole.BarContainer),
                content = c(ColorRole.BarContent),
                selectionIndicator = c(ColorRole.BarSelectionIndicator),
                onSelectionIndicator = c(ColorRole.OnBarSelectionIndicator),
            ),
            typography = typography,
            shapes = shapes,
            dimens = dimens,
        )
    )
}

/**
 * The numbers Compose throws on: a weight outside 1..1000, a text size or line height
 * that is not positive, a negative dimension. Checked here because some of them throw
 * only when drawn, which is after the theme was applied and cached.
 */
private fun numberProblems(spec: ThemeSpec): List<String> = buildList {
    spec.typography.roles.forEach { (role, style) ->
        if (style.weight !in 1..1000) add("typography $role: weight ${style.weight} is not 1..1000")
        if (!(style.size > 0f)) add("typography $role: size ${style.size} is not positive")
        if (!(style.lineHeight > 0f)) add("typography $role: lineHeight ${style.lineHeight} is not positive")
    }
    val dimensions = with(spec) {
        mapOf(
            "spacing" to with(spacing) { listOf(xxs, xs, s, m, l, xl, xxl, x3l, x4l, x5l) },
            "radius" to with(radius) { listOf(xs, s, m, l, xl, xxl, x3l) },
            "elevation" to with(elevation) { listOf(none, low, mid, high, top) },
            "stroke" to with(stroke) { listOf(thin, medium) },
        )
    }
    dimensions.forEach { (scale, values) ->
        values.filterNot { it >= 0f }.forEach { add("$scale: $it is negative") }
    }
}

/** The fonts a theme may name. Only the platform font exists today. */
private fun fontFamily(key: String): FontFamily = when (key) {
    else -> FontFamily.Default
}

/** `#RRGGBB` (or `#AARRGGBB`) to an opaque-or-not [Color]; null if malformed. */
internal fun parseHex(hex: String): Color? {
    val digits = hex.removePrefix("#")
    if (digits.length != 6 && digits.length != 8) return null
    val value = digits.toLongOrNull(16) ?: return null
    val argb = if (digits.length == 6) 0xFF000000L or value else value
    return Color(argb.toInt())
}

/** WCAG 2 contrast ratio between two opaque colours. */
internal fun contrast(a: Color, b: Color): Double {
    val la = luminance(a)
    val lb = luminance(b)
    return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
}

private fun luminance(c: Color): Double {
    fun channel(v: Float): Double {
        val d = v.toDouble()
        return if (d <= 0.03928) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * channel(c.red) + 0.7152 * channel(c.green) + 0.0722 * channel(c.blue)
}
