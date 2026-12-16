package com.together.newverse.ui.brand

import com.together.newverse.data.brand.BundledBrands

/** The Bodenschätze pack's identity (`brands/bodenschaetze/brand.json`), for tests that pin it. */
val BodenschaetzeIdentity: BrandIdentity
    get() = requireNotNull(BundledBrands.pack("bodenschaetze")) { "brands/bodenschaetze is missing" }.identity
