package com.together.newverse.ui.theme.spec

import kotlinx.serialization.Serializable

/**
 * A brand's look as data: what it supplies, nothing it means.
 *
 * This is the **base** layer of the theme. It holds raw values only: colours by
 * family and tone, the dimension scales, and the type ramp. What the app *means* by
 * them -- "primary", "the bar", "text on a card" -- is the semantic layer
 * ([ColorRole], [SemanticMapping]), which is code and the same for every brand.
 * A brand may re-point single roles through [overrides].
 *
 * The same document is bundled (`brands/<id>/theme.json`, `BundledBrands`) and stored in Firebase at
 * `brand/{sellerId}/theme`. Everything here is plain numbers and strings, so it
 * survives the round trip; [resolveTheme] turns it into Compose values.
 *
 * Tone keys carry a `t` prefix (`t40`, not `40`): the Realtime Database turns an
 * object whose keys are numbers into an array.
 */
@Serializable
data class ThemeSpec(
    /** Bumped when the shape of this document changes incompatibly. */
    val schema: Int = SCHEMA,
    val id: String,
    /** family -> tone key -> `#RRGGBB`. Families: [ColorFamily]. */
    val palette: Map<String, Map<String, String>>,
    val overrides: ModeOverrides = ModeOverrides(),
    val spacing: SpacingSpec,
    val radius: RadiusSpec,
    val elevation: ElevationSpec,
    val stroke: StrokeSpec,
    val typography: TypographySpec,
) {
    companion object {
        const val SCHEMA = 1
    }
}

/** Per mode: role name ([ColorRole.key]) -> `family.tone`, replacing the mapping. */
@Serializable
data class ModeOverrides(
    val light: Map<String, String> = emptyMap(),
    val dark: Map<String, String> = emptyMap(),
)

/** Spacing scale in dp. Covers the padding, gaps and sizes the screens use. */
@Serializable
data class SpacingSpec(
    val xxs: Float,
    val xs: Float,
    val s: Float,
    val m: Float,
    val l: Float,
    val xl: Float,
    val xxl: Float,
    val x3l: Float,
    val x4l: Float,
    val x5l: Float,
)

/** Corner radii in dp; a full circle is a shape, not a number, so it is not here. */
@Serializable
data class RadiusSpec(
    val xs: Float,
    val s: Float,
    val m: Float,
    val l: Float,
    val xl: Float,
    val xxl: Float,
    val x3l: Float,
)

/** Shadow elevations in dp. */
@Serializable
data class ElevationSpec(
    val none: Float,
    val low: Float,
    val mid: Float,
    val high: Float,
    val top: Float,
)

/** Border widths in dp. */
@Serializable
data class StrokeSpec(
    val thin: Float,
    val medium: Float,
)

/**
 * The type ramp. [font] names a font the app knows (`default` is the platform
 * font); [roles] is keyed by [TextRole.key].
 */
@Serializable
data class TypographySpec(
    val font: String = "default",
    val roles: Map<String, TextRoleSpec>,
)

/** One text role. Sizes in sp; [weight] 100..900. */
@Serializable
data class TextRoleSpec(
    val size: Float,
    val lineHeight: Float,
    val weight: Int,
    val letterSpacing: Float = 0f,
)
