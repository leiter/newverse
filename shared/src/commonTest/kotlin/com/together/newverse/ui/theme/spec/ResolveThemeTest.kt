package com.together.newverse.ui.theme.spec

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ResolveThemeTest {

    private fun problems(spec: ThemeSpec, dark: Boolean = false): List<String> =
        (resolveTheme(spec, dark) as? ThemeResolution.Invalid)?.problems.orEmpty()

    private fun withTone(family: String, tone: String, hex: String) = BodenschaetzeTheme.copy(
        palette = BodenschaetzeTheme.palette + (family to (BodenschaetzeTheme.palette.getValue(family) + (tone to hex)))
    )

    @Test
    fun aMissingToneIsReported() {
        val spec = BodenschaetzeTheme.copy(
            palette = BodenschaetzeTheme.palette + ("primary" to BodenschaetzeTheme.palette.getValue("primary") - "t40")
        )
        assertTrue(problems(spec).any { "primary.t40" in it }, problems(spec).toString())
    }

    @Test
    fun aMalformedHexIsReported() {
        assertTrue(problems(withTone("primary", "t40", "green")).any { "'green'" in it })
    }

    @Test
    fun tooLittleContrastIsRefused() {
        // A pale primary under white text: onPrimary on primary falls far below 4.5:1.
        val p = problems(withTone("primary", "t40", "#C6E8BC"))
        assertTrue(p.any { "onPrimary on primary" in it }, p.toString())
    }

    @Test
    fun anOverrideRepointsOneRole() {
        val spec = BodenschaetzeTheme.copy(overrides = ModeOverrides(light = mapOf("tertiary" to "secondary.t30")))
        val theme = assertIs<ThemeResolution.Valid>(resolveTheme(spec, false)).theme
        assertEquals(parseHex("#5A3E2B"), theme.colorScheme.tertiary)
    }

    @Test
    fun anOverrideOfAnUnknownRoleIsReported() {
        val spec = BodenschaetzeTheme.copy(overrides = ModeOverrides(dark = mapOf("sparkle" to "primary.t40")))
        assertTrue(problems(spec, dark = true).any { "sparkle" in it })
    }

    @Test
    fun aNewerSchemaIsRefused() {
        assertTrue(problems(BodenschaetzeTheme.copy(schema = ThemeSpec.SCHEMA + 1)).single().contains("newer"))
    }

    @Test
    fun numbersComposeThrowsOnAreReported() {
        val body = BodenschaetzeTheme.typography.roles.getValue("bodyLarge")
        fun withBody(style: TextRoleSpec) = BodenschaetzeTheme.copy(
            typography = BodenschaetzeTheme.typography.copy(
                roles = BodenschaetzeTheme.typography.roles + ("bodyLarge" to style)
            )
        )
        listOf(0, 1200).forEach { weight ->
            assertTrue(problems(withBody(body.copy(weight = weight))).any { "weight $weight" in it })
        }
        assertTrue(problems(withBody(body.copy(size = 0f))).any { "bodyLarge: size" in it })
        assertTrue(problems(withBody(body.copy(lineHeight = -1f))).any { "bodyLarge: lineHeight" in it })

        val radius = BodenschaetzeTheme.copy(radius = BodenschaetzeTheme.radius.copy(m = -1f))
        assertTrue(problems(radius).single().startsWith("radius"))
        val spacing = BodenschaetzeTheme.copy(spacing = BodenschaetzeTheme.spacing.copy(l = -4f))
        assertTrue(problems(spacing).single().startsWith("spacing"))
    }

    @Test
    fun hexParses() {
        assertEquals(parseHex("#FF0A6308"), parseHex("#0A6308"))
        assertEquals(null, parseHex("#0A63"))
    }
}
