package com.together.newverse.ui.theme.spec

import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.TextStyle
import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Color
import com.together.newverse.ui.theme.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Bodenschätze as data must look exactly like Bodenschätze as code did: every
 * colour role, the bars, the type ramp and the shapes, in both modes.
 */
class BodenschaetzeThemeTest {

    private fun resolved(dark: Boolean): ResolvedTheme =
        when (val r = resolveTheme(BodenschaetzeTheme, dark)) {
            is ThemeResolution.Valid -> r.theme
            is ThemeResolution.Invalid -> fail("Bodenschätze does not resolve:\n" + r.problems.joinToString("\n"))
        }

    private val lightExpected: Map<String, Color> = mapOf(
        "primary" to LightPrimary, "onPrimary" to LightOnPrimary,
        "primaryContainer" to LightPrimaryContainer, "onPrimaryContainer" to LightOnPrimaryContainer,
        "secondary" to LightSecondary, "onSecondary" to LightOnSecondary,
        "secondaryContainer" to LightSecondaryContainer, "onSecondaryContainer" to LightOnSecondaryContainer,
        "tertiary" to LightTertiary, "onTertiary" to LightOnTertiary,
        "tertiaryContainer" to LightTertiaryContainer, "onTertiaryContainer" to LightOnTertiaryContainer,
        "error" to LightError, "onError" to LightOnError,
        "errorContainer" to LightErrorContainer, "onErrorContainer" to LightOnErrorContainer,
        "background" to LightBackground, "onBackground" to LightOnBackground,
        "surface" to LightSurface, "onSurface" to LightOnSurface,
        "surfaceVariant" to LightSurfaceVariant, "onSurfaceVariant" to LightOnSurfaceVariant,
        "surfaceTint" to LightPrimary,
        "surfaceContainerLowest" to LightSurfaceContainerLowest,
        "surfaceContainerLow" to LightSurfaceContainerLow,
        "surfaceContainer" to LightSurfaceContainer,
        "surfaceContainerHigh" to LightSurfaceContainerHigh,
        "surfaceContainerHighest" to LightSurfaceContainerHighest,
        "surfaceBright" to LightSurfaceContainerLowest,
        "surfaceDim" to LightSurfaceContainerHighest,
        "outline" to LightOutline, "outlineVariant" to LightOutlineVariant,
        "inverseSurface" to LightInverseSurface, "inverseOnSurface" to LightInverseOnSurface,
        "inversePrimary" to LightInversePrimary,
    )

    private val darkExpected: Map<String, Color> = mapOf(
        "primary" to DarkPrimary, "onPrimary" to DarkOnPrimary,
        "primaryContainer" to DarkPrimaryContainer, "onPrimaryContainer" to DarkOnPrimaryContainer,
        "secondary" to DarkSecondary, "onSecondary" to DarkOnSecondary,
        "secondaryContainer" to DarkSecondaryContainer, "onSecondaryContainer" to DarkOnSecondaryContainer,
        "tertiary" to DarkTertiary, "onTertiary" to DarkOnTertiary,
        "tertiaryContainer" to DarkTertiaryContainer, "onTertiaryContainer" to DarkOnTertiaryContainer,
        "error" to DarkError, "onError" to DarkOnError,
        "errorContainer" to DarkErrorContainer, "onErrorContainer" to DarkOnErrorContainer,
        "background" to DarkBackground, "onBackground" to DarkOnBackground,
        "surface" to DarkSurface, "onSurface" to DarkOnSurface,
        "surfaceVariant" to DarkSurfaceVariant, "onSurfaceVariant" to DarkOnSurfaceVariant,
        "surfaceTint" to DarkPrimary,
        "surfaceContainerLowest" to DarkSurfaceContainerLowest,
        "surfaceContainerLow" to DarkSurfaceContainerLow,
        "surfaceContainer" to DarkSurfaceContainer,
        "surfaceContainerHigh" to DarkSurfaceContainerHigh,
        "surfaceContainerHighest" to DarkSurfaceContainerHighest,
        "surfaceBright" to DarkSurfaceContainerHighest,
        "surfaceDim" to DarkSurfaceContainerLowest,
        "outline" to DarkOutline, "outlineVariant" to DarkOutlineVariant,
        "inverseSurface" to DarkInverseSurface, "inverseOnSurface" to DarkInverseOnSurface,
        "inversePrimary" to DarkInversePrimary,
    )

    private fun actual(t: ResolvedTheme): Map<String, Color> = with(t.colorScheme) {
        mapOf(
            "primary" to primary, "onPrimary" to onPrimary,
            "primaryContainer" to primaryContainer, "onPrimaryContainer" to onPrimaryContainer,
            "secondary" to secondary, "onSecondary" to onSecondary,
            "secondaryContainer" to secondaryContainer, "onSecondaryContainer" to onSecondaryContainer,
            "tertiary" to tertiary, "onTertiary" to onTertiary,
            "tertiaryContainer" to tertiaryContainer, "onTertiaryContainer" to onTertiaryContainer,
            "error" to error, "onError" to onError,
            "errorContainer" to errorContainer, "onErrorContainer" to onErrorContainer,
            "background" to background, "onBackground" to onBackground,
            "surface" to surface, "onSurface" to onSurface,
            "surfaceVariant" to surfaceVariant, "onSurfaceVariant" to onSurfaceVariant,
            "surfaceTint" to surfaceTint,
            "surfaceContainerLowest" to surfaceContainerLowest,
            "surfaceContainerLow" to surfaceContainerLow,
            "surfaceContainer" to surfaceContainer,
            "surfaceContainerHigh" to surfaceContainerHigh,
            "surfaceContainerHighest" to surfaceContainerHighest,
            "surfaceBright" to surfaceBright,
            "surfaceDim" to surfaceDim,
            "outline" to outline, "outlineVariant" to outlineVariant,
            "inverseSurface" to inverseSurface, "inverseOnSurface" to inverseOnSurface,
            "inversePrimary" to inversePrimary,
        )
    }

    private fun assertSameColors(expected: Map<String, Color>, actual: Map<String, Color>, mode: String) {
        val wrong = expected.filter { (k, v) -> actual[k] != v }.map { (k, v) -> "$mode $k: expected $v, got ${actual[k]}" }
        assertTrue(wrong.isEmpty(), wrong.joinToString("\n"))
    }

    @Test
    fun lightSchemeIsTodays() = assertSameColors(lightExpected, actual(resolved(false)), "light")

    @Test
    fun darkSchemeIsTodays() = assertSameColors(darkExpected, actual(resolved(true)), "dark")

    @Test
    fun barsAreTodays() {
        assertEquals(BarColors(LightSecondary, LightOnSecondary, LightTertiaryContainer, LightOnTertiaryContainer), resolved(false).bar)
        assertEquals(BarColors(DarkSecondaryContainer, DarkOnSecondaryContainer, DarkTertiaryContainer, DarkOnTertiaryContainer), resolved(true).bar)
    }

    @Test
    fun typographyIsTodaysWithLineBreaking() {
        // Today's sizes and weights; every style also hyphenates long words
        // (Phase 4, font scale), which the golden predates.
        assertEquals(AppTypography.withLineBreaking(), resolved(false).typography)
        assertEquals(AppTypography.withLineBreaking(), resolved(true).typography)
    }

    private fun Typography.withLineBreaking(): Typography {
        fun TextStyle.b() = copy(hyphens = Hyphens.Auto, lineBreak = LineBreak.Paragraph)
        return Typography(
            displayLarge = displayLarge.b(), displayMedium = displayMedium.b(), displaySmall = displaySmall.b(),
            headlineLarge = headlineLarge.b(), headlineMedium = headlineMedium.b(), headlineSmall = headlineSmall.b(),
            titleLarge = titleLarge.b(), titleMedium = titleMedium.b(), titleSmall = titleSmall.b(),
            bodyLarge = bodyLarge.b(), bodyMedium = bodyMedium.b(), bodySmall = bodySmall.b(),
            labelLarge = labelLarge.b(), labelMedium = labelMedium.b(), labelSmall = labelSmall.b(),
        )
    }

    @Test
    fun shapesAreTodays() = assertEquals(AppShapes, resolved(false).shapes)
}
