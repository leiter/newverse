package com.together.newverse.data.config

import com.together.newverse.shared.BuildKonfig

/**
 * Whose app this build is: the tenant, and its seller in each Firebase project.
 * Generated from `shared/build.gradle.kts` (TENANT_ID, DEV_SELLER_ID,
 * PROD_SELLER_ID), so no platform keeps its own copy of an id.
 *
 * At runtime read the seller through `SellerConfig`; this is what it starts from.
 */
object TenantConfig {
    val tenantId: String = BuildKonfig.TENANT_ID

    /** The seller in the development project, `fire-one-58ddc`. */
    val devSellerId: String = BuildKonfig.DEV_SELLER_ID

    /** The seller in the production project, `bodenschaetze-a988e`. */
    val prodSellerId: String = BuildKonfig.PROD_SELLER_ID
}
