package com.together.newverse.ui.theme.spec

/** The colour families a [ThemeSpec.palette] may hold. */
enum class ColorFamily(val key: String) {
    Primary("primary"),
    Secondary("secondary"),
    Tertiary("tertiary"),
    Error("error"),
    Neutral("neutral"),
    NeutralVariant("neutralVariant"),
}

/** A colour in a palette: `family.tone`, e.g. `primary.t40`. */
data class ToneRef(val family: String, val tone: String) {
    override fun toString() = "$family.$tone"

    companion object {
        fun parse(ref: String): ToneRef? {
            val family = ref.substringBefore('.', "")
            val tone = ref.substringAfter('.', "")
            return if (family.isEmpty() || tone.isEmpty()) null else ToneRef(family, tone)
        }
    }
}

/**
 * What the app means by a colour. The Material roles the screens read today, plus
 * the bars, which no Material role can express (see [com.together.newverse.ui.theme.BarColors]).
 * Roles are added when something uses them, not ahead of it.
 */
enum class ColorRole(val key: String) {
    Primary("primary"), OnPrimary("onPrimary"),
    PrimaryContainer("primaryContainer"), OnPrimaryContainer("onPrimaryContainer"),
    Secondary("secondary"), OnSecondary("onSecondary"),
    SecondaryContainer("secondaryContainer"), OnSecondaryContainer("onSecondaryContainer"),
    Tertiary("tertiary"), OnTertiary("onTertiary"),
    TertiaryContainer("tertiaryContainer"), OnTertiaryContainer("onTertiaryContainer"),
    Error("error"), OnError("onError"),
    ErrorContainer("errorContainer"), OnErrorContainer("onErrorContainer"),
    Background("background"), OnBackground("onBackground"),
    Surface("surface"), OnSurface("onSurface"),
    SurfaceVariant("surfaceVariant"), OnSurfaceVariant("onSurfaceVariant"),
    SurfaceContainerLowest("surfaceContainerLowest"),
    SurfaceContainerLow("surfaceContainerLow"),
    SurfaceContainer("surfaceContainer"),
    SurfaceContainerHigh("surfaceContainerHigh"),
    SurfaceContainerHighest("surfaceContainerHighest"),
    Outline("outline"), OutlineVariant("outlineVariant"),
    InverseSurface("inverseSurface"), InverseOnSurface("inverseOnSurface"),
    InversePrimary("inversePrimary"),
    BarContainer("barContainer"), BarContent("barContent"),
    BarSelectionIndicator("barSelectionIndicator"), OnBarSelectionIndicator("onBarSelectionIndicator");

    companion object {
        private val byKey = entries.associateBy { it.key }
        fun of(key: String): ColorRole? = byKey[key]
    }
}

/** The text roles. Today's are Material's; app-specific ones join when used. */
enum class TextRole(val key: String) {
    DisplayLarge("displayLarge"), DisplayMedium("displayMedium"), DisplaySmall("displaySmall"),
    HeadlineLarge("headlineLarge"), HeadlineMedium("headlineMedium"), HeadlineSmall("headlineSmall"),
    TitleLarge("titleLarge"), TitleMedium("titleMedium"), TitleSmall("titleSmall"),
    BodyLarge("bodyLarge"), BodyMedium("bodyMedium"), BodySmall("bodySmall"),
    LabelLarge("labelLarge"), LabelMedium("labelMedium"), LabelSmall("labelSmall"),
}

/**
 * The semantic layer: which palette tone each role takes, per mode. The same for
 * every brand; a brand changes its look through its palette, and re-points single
 * roles through [ThemeSpec.overrides] only where this mapping does not suit it.
 *
 * The rules of `doc/guides/theme.md` live here, not in the palette:
 * - the badge orange (`tertiary.t70`) is a fill only, under dark ink, in both modes;
 *   orange as text or a button is the darker `tertiary.t40` (light) / `t80` (dark);
 * - the bars are the same soil brown (`secondary.t30`) in both modes, which is why
 *   they are roles of their own and not `secondary`, which flips.
 */
object SemanticMapping {

    private fun r(ref: String) = ToneRef.parse(ref)!!

    val light: Map<ColorRole, ToneRef> = mapOf(
        ColorRole.Primary to r("primary.t40"),
        ColorRole.OnPrimary to r("neutral.t100"),
        ColorRole.PrimaryContainer to r("primary.t90"),
        ColorRole.OnPrimaryContainer to r("primary.t10"),
        ColorRole.Secondary to r("secondary.t30"),
        ColorRole.OnSecondary to r("neutral.t100"),
        ColorRole.SecondaryContainer to r("secondary.t90"),
        ColorRole.OnSecondaryContainer to r("secondary.t10"),
        ColorRole.Tertiary to r("tertiary.t40"),
        ColorRole.OnTertiary to r("neutral.t100"),
        ColorRole.TertiaryContainer to r("tertiary.t70"),
        ColorRole.OnTertiaryContainer to r("neutral.t10"),
        ColorRole.Error to r("error.t40"),
        ColorRole.OnError to r("neutral.t100"),
        ColorRole.ErrorContainer to r("error.t90"),
        ColorRole.OnErrorContainer to r("error.t10"),
        ColorRole.Background to r("neutral.t96"),
        ColorRole.OnBackground to r("neutral.t10"),
        ColorRole.Surface to r("neutral.t96"),
        ColorRole.OnSurface to r("neutral.t10"),
        ColorRole.SurfaceVariant to r("neutralVariant.t93"),
        ColorRole.OnSurfaceVariant to r("neutralVariant.t35"),
        ColorRole.SurfaceContainerLowest to r("neutral.t100"),
        ColorRole.SurfaceContainerLow to r("neutral.t99"),
        ColorRole.SurfaceContainer to r("neutral.t95"),
        ColorRole.SurfaceContainerHigh to r("neutral.t92"),
        ColorRole.SurfaceContainerHighest to r("neutral.t90"),
        ColorRole.Outline to r("neutralVariant.t50"),
        ColorRole.OutlineVariant to r("neutralVariant.t85"),
        ColorRole.InverseSurface to r("neutral.t20"),
        ColorRole.InverseOnSurface to r("neutral.t96"),
        ColorRole.InversePrimary to r("primary.t80"),
        ColorRole.BarContainer to r("secondary.t30"),
        ColorRole.BarContent to r("neutral.t100"),
        ColorRole.BarSelectionIndicator to r("tertiary.t70"),
        ColorRole.OnBarSelectionIndicator to r("neutral.t10"),
    )

    val dark: Map<ColorRole, ToneRef> = mapOf(
        ColorRole.Primary to r("primary.t80"),
        ColorRole.OnPrimary to r("primary.t20"),
        ColorRole.PrimaryContainer to r("primary.t40"),
        ColorRole.OnPrimaryContainer to r("primary.t90"),
        ColorRole.Secondary to r("secondary.t80"),
        ColorRole.OnSecondary to r("secondary.t20"),
        ColorRole.SecondaryContainer to r("secondary.t30"),
        ColorRole.OnSecondaryContainer to r("secondary.t92"),
        ColorRole.Tertiary to r("tertiary.t80"),
        ColorRole.OnTertiary to r("tertiary.t15"),
        ColorRole.TertiaryContainer to r("tertiary.t70"),
        ColorRole.OnTertiaryContainer to r("neutral.t10"),
        ColorRole.Error to r("error.t80"),
        ColorRole.OnError to r("error.t20"),
        ColorRole.ErrorContainer to r("error.t30"),
        ColorRole.OnErrorContainer to r("error.t90"),
        ColorRole.Background to r("neutral.t6"),
        ColorRole.OnBackground to r("neutral.t94"),
        ColorRole.Surface to r("neutral.t6"),
        ColorRole.OnSurface to r("neutral.t94"),
        ColorRole.SurfaceVariant to r("neutralVariant.t25"),
        ColorRole.OnSurfaceVariant to r("neutralVariant.t80"),
        ColorRole.SurfaceContainerLowest to r("neutral.t4"),
        ColorRole.SurfaceContainerLow to r("neutral.t11"),
        ColorRole.SurfaceContainer to r("neutral.t13"),
        ColorRole.SurfaceContainerHigh to r("neutral.t17"),
        ColorRole.SurfaceContainerHighest to r("neutral.t22"),
        ColorRole.Outline to r("neutralVariant.t60"),
        ColorRole.OutlineVariant to r("neutralVariant.t30"),
        ColorRole.InverseSurface to r("neutral.t94"),
        ColorRole.InverseOnSurface to r("neutral.t20"),
        ColorRole.InversePrimary to r("primary.t40"),
        ColorRole.BarContainer to r("secondary.t30"),
        ColorRole.BarContent to r("secondary.t92"),
        ColorRole.BarSelectionIndicator to r("tertiary.t70"),
        ColorRole.OnBarSelectionIndicator to r("neutral.t10"),
    )

    /**
     * Text/background pairs that must reach WCAG AA (4.5:1) in every brand and mode.
     * Each is a pair the app actually draws.
     */
    val contrastPairs: List<Pair<ColorRole, ColorRole>> = listOf(
        ColorRole.OnPrimary to ColorRole.Primary,
        ColorRole.OnPrimaryContainer to ColorRole.PrimaryContainer,
        ColorRole.OnSecondary to ColorRole.Secondary,
        ColorRole.OnSecondaryContainer to ColorRole.SecondaryContainer,
        ColorRole.OnTertiary to ColorRole.Tertiary,
        ColorRole.OnTertiaryContainer to ColorRole.TertiaryContainer,
        ColorRole.OnError to ColorRole.Error,
        ColorRole.OnErrorContainer to ColorRole.ErrorContainer,
        ColorRole.OnBackground to ColorRole.Background,
        ColorRole.OnSurface to ColorRole.Surface,
        ColorRole.OnSurfaceVariant to ColorRole.Surface,
        ColorRole.OnSurfaceVariant to ColorRole.SurfaceVariant,
        ColorRole.OnSurface to ColorRole.SurfaceContainerHighest,
        ColorRole.Primary to ColorRole.Surface,
        ColorRole.Error to ColorRole.Surface,
        ColorRole.InverseOnSurface to ColorRole.InverseSurface,
        ColorRole.BarContent to ColorRole.BarContainer,
        ColorRole.OnBarSelectionIndicator to ColorRole.BarSelectionIndicator,
    )
}
