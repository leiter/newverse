package com.together.newverse.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.together.newverse.data.fake.FakeBackendSession
import com.together.newverse.data.brand.ActiveBrand
import com.together.newverse.ui.brand.LocalBrandIdentity
import com.together.newverse.ui.debug.FakeBackendFrame
import com.together.newverse.ui.theme.spec.AppDimens
import com.together.newverse.ui.theme.spec.BodenschaetzeTheme
import com.together.newverse.ui.theme.spec.ResolvedTheme
import com.together.newverse.ui.theme.spec.ThemeResolution
import com.together.newverse.ui.theme.spec.ThemeSpec
import com.together.newverse.ui.theme.spec.resolveTheme
import com.together.newverse.util.Log

/**
 * The colours of the bars that frame the app: the top app bar and the bottom
 * navigation bar.
 *
 * Both are soil brown in both themes, the way the badge orange is the same
 * orange in both. That cannot be expressed with a single Material role:
 * `secondary` is an accent, so it flips from dark brown in the light scheme to
 * pale potato in the dark one, and a bar painted with it turns into the
 * brightest thing on a dark screen. The bars are therefore roles of their own
 * (`ColorRole.Bar*` in `spec/SemanticMapping.kt`), which point at the same brown
 * in both modes, and this pair carries the result.
 *
 * Content and container travel together so a future change cannot leave text
 * on a bar it has no contrast against. Read it as [LocalBarColors].
 *
 * [selectionIndicator] is the pill behind the selected bottom-bar icon. It is
 * the badge orange, identical in both themes: the bar's own `secondaryContainer`
 * is that same brown in the dark scheme, so an indicator taken from the scheme
 * would be brown on brown and the selected tab would disappear.
 */
@Immutable
data class BarColors(
    val container: Color,
    val content: Color,
    val selectionIndicator: Color,
    val onSelectionIndicator: Color,
)

/**
 * The bar colours for the current theme. Always provided by [NewverseTheme],
 * [NewverseLightTheme] and [NewverseDarkTheme]; the default is the light pair
 * so a stray preview outside the theme still renders.
 */
val LocalBarColors = staticCompositionLocalOf { BundledLight.bar }

/**
 * The theme document the app is drawn with. Bodenschätze unless something above
 * provides another -- the live brand from Firebase, once it is loaded. Changing it
 * re-resolves the theme; a document that does not resolve falls back to the bundled
 * one (see [resolveOrBundled]).
 */
val LocalThemeSpec = staticCompositionLocalOf { BodenschaetzeTheme }

/** Spacing, radius, elevation and stroke of the current theme. Read through [AppTheme]. */
val LocalAppDimens = staticCompositionLocalOf { BundledLight.dimens }

/** The theme's own values that Material has no slot for. */
object AppTheme {
    val dimens: AppDimens
        @Composable @ReadOnlyComposable get() = LocalAppDimens.current
    val bar: BarColors
        @Composable @ReadOnlyComposable get() = LocalBarColors.current
}

private val BundledLight by lazy { (resolveTheme(BodenschaetzeTheme, dark = false) as ThemeResolution.Valid).theme }
private val BundledDark by lazy { (resolveTheme(BodenschaetzeTheme, dark = true) as ThemeResolution.Valid).theme }

/**
 * [spec] resolved for one mode, or the bundled Bodenschätze theme if it does not
 * resolve. A brand document that fails validation -- a missing tone, a colour pair
 * below AA -- must never leave the app unreadable, so it is logged and ignored.
 */
internal fun resolveOrBundled(spec: ThemeSpec, dark: Boolean): ResolvedTheme =
    when (val r = resolveTheme(spec, dark)) {
        is ThemeResolution.Valid -> r.theme
        is ThemeResolution.Invalid -> {
            Log.w("Theme") { "theme '${spec.id}' (${if (dark) "dark" else "light"}) rejected: ${r.problems.joinToString("; ")}" }
            if (dark) BundledDark else BundledLight
        }
    }

@Composable
private fun AppThemeProvider(
    dark: Boolean,
    content: @Composable () -> Unit,
) {
    val spec = LocalThemeSpec.current
    val theme = remember(spec, dark) { resolveOrBundled(spec, dark) }
    CompositionLocalProvider(
        LocalBarColors provides theme.bar,
        LocalAppDimens provides theme.dimens,
    ) {
        MaterialTheme(
            colorScheme = theme.colorScheme,
            typography = theme.typography,
            shapes = theme.shapes,
        ) {
            // Fake mode marks every screen (doc/plans/humus-branch.md, Phase 0b).
            val fake = FakeBackendSession.current
            if (fake == null) content() else FakeBackendFrame(fake.label, content)
        }
    }
}

/**
 * Newverse App Theme, drawn from a theme document ([LocalThemeSpec]).
 *
 * The bundled document is Bodenschätze: the neighbourhood flyer's paper, brand
 * green, badge orange and soil brown, with the Nachterde dark variant. Its values
 * are data (`ui/theme/spec/BodenschaetzeTheme.kt`), resolved through the semantic
 * mapping; see `doc/guides/theme.md`.
 *
 * @param darkTheme Whether to use dark theme (defaults to system preference)
 * @param content The composable content to theme
 */
@Composable
fun NewverseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    // The seller's live brand, once BrandSync has it; the bundled one until then.
    val spec by ActiveBrand.theme.collectAsState()
    val identity by ActiveBrand.identity.collectAsState()
    CompositionLocalProvider(LocalThemeSpec provides spec, LocalBrandIdentity provides identity) {
        AppThemeProvider(dark = darkTheme, content = content)
    }
}

/** Light theme variant (always uses light colors) */
@Composable
fun NewverseLightTheme(content: @Composable () -> Unit) =
    AppThemeProvider(dark = false, content = content)

/** Dark theme variant (always uses dark colors) */
@Composable
fun NewverseDarkTheme(content: @Composable () -> Unit) =
    AppThemeProvider(dark = true, content = content)
