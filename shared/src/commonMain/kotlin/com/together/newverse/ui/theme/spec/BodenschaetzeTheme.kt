package com.together.newverse.ui.theme.spec

/**
 * Bodenschätze, the first brand, as data: the flyer's colours and today's
 * dimensions, nothing invented. Bundled as the fallback, and the source of
 * `firebase/brand/bodenschaetze.theme.json`, which is pushed to
 * `brand/{sellerId}/theme` (see `BodenschaetzeThemeJsonTest`).
 *
 * Tone keys are labels for lightness, low = dark, chosen so the semantic mapping
 * reads naturally; they are not computed tones.
 */
val BodenschaetzeTheme = ThemeSpec(
    id = "bodenschaetze",
    palette = mapOf(
        // Brand green, and the leaf green of the dark scheme.
        ColorFamily.Primary.key to mapOf(
            "t10" to "#052E03",
            "t20" to "#053902",
            "t40" to "#0A6308",
            "t80" to "#8FD47F",
            "t90" to "#C6E8BC",
        ),
        // Soil brown and potato.
        ColorFamily.Secondary.key to mapOf(
            "t10" to "#2B1C11",
            "t20" to "#3F2B1D",
            "t30" to "#5A3E2B",
            "t80" to "#E2C3A3",
            "t90" to "#EADBC8",
            "t92" to "#F2DFCB",
        ),
        // The flyer's badge orange (t70) and the darkened orange usable as text (t40).
        ColorFamily.Tertiary.key to mapOf(
            "t15" to "#4A2500",
            "t40" to "#8F4A0E",
            "t70" to "#FA9C4D",
            "t80" to "#FFB77C",
        ),
        ColorFamily.Error.key to mapOf(
            "t10" to "#410E0B",
            "t20" to "#601410",
            "t30" to "#8C1D18",
            "t40" to "#B3261E",
            "t80" to "#F2B8B5",
            "t90" to "#F9DEDC",
        ),
        // Paper, card and ink by day; Nachterde ("night soil") by night.
        ColorFamily.Neutral.key to mapOf(
            "t4" to "#0F0D0A",
            "t6" to "#14120E",
            "t10" to "#1B2A16",
            "t11" to "#1C1914",
            "t13" to "#211D17",
            "t17" to "#2B261F",
            "t20" to "#2E2A22",
            "t22" to "#36302A",
            "t90" to "#E4DDCD",
            "t92" to "#EAE4D6",
            "t94" to "#ECE6D8",
            "t95" to "#F0EBDF",
            "t96" to "#F6F2E8",
            "t99" to "#FFFDF8",
            "t100" to "#FFFFFF",
        ),
        ColorFamily.NeutralVariant.key to mapOf(
            "t25" to "#3A342A",
            "t30" to "#4A4338",
            "t35" to "#4A5145",
            "t50" to "#7A7466",
            "t60" to "#968E7C",
            "t80" to "#C9C1AE",
            "t85" to "#D9D0BC",
            "t93" to "#ECE5D6",
        ),
    ),
    spacing = SpacingSpec(
        xxs = 2f, xs = 4f, s = 8f, m = 12f, l = 16f,
        xl = 20f, xxl = 24f, x3l = 32f, x4l = 40f, x5l = 48f,
    ),
    radius = RadiusSpec(xs = 4f, s = 8f, m = 12f, l = 16f, xl = 20f, xxl = 24f, x3l = 28f),
    elevation = ElevationSpec(none = 0f, low = 2f, mid = 4f, high = 6f, top = 8f),
    stroke = StrokeSpec(thin = 1f, medium = 2f),
    typography = TypographySpec(
        font = "default",
        roles = mapOf(
            TextRole.DisplayLarge.key to TextRoleSpec(57f, 64f, 400, -0.25f),
            TextRole.DisplayMedium.key to TextRoleSpec(45f, 52f, 400),
            TextRole.DisplaySmall.key to TextRoleSpec(36f, 44f, 400),
            TextRole.HeadlineLarge.key to TextRoleSpec(32f, 40f, 600),
            TextRole.HeadlineMedium.key to TextRoleSpec(28f, 36f, 600),
            TextRole.HeadlineSmall.key to TextRoleSpec(24f, 32f, 600),
            TextRole.TitleLarge.key to TextRoleSpec(22f, 28f, 600),
            TextRole.TitleMedium.key to TextRoleSpec(16f, 24f, 600, 0.15f),
            TextRole.TitleSmall.key to TextRoleSpec(14f, 20f, 700, 0.1f),
            TextRole.BodyLarge.key to TextRoleSpec(16f, 24f, 400, 0.5f),
            TextRole.BodyMedium.key to TextRoleSpec(14f, 20f, 400, 0.25f),
            TextRole.BodySmall.key to TextRoleSpec(12f, 16f, 400, 0.4f),
            TextRole.LabelLarge.key to TextRoleSpec(14f, 20f, 600, 0.1f),
            TextRole.LabelMedium.key to TextRoleSpec(12f, 16f, 600, 0.5f),
            TextRole.LabelSmall.key to TextRoleSpec(11f, 16f, 600, 0.5f),
        ),
    ),
)
