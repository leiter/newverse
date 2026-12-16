package com.together.newverse.ui.theme.spec

import com.together.newverse.data.brand.BundledBrands

/**
 * The Bodenschätze pack's theme (`brands/bodenschaetze/theme.json`), whatever brand
 * the build is for: the tests that pin today's colours and dimensions read this.
 * Test builds are debug builds, so they carry every pack.
 */
val BodenschaetzeTheme: ThemeSpec
    get() = requireNotNull(BundledBrands.pack("bodenschaetze")) { "brands/bodenschaetze is missing" }.theme
