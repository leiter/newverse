package com.together.newverse.ui.brand

import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.serialization.Serializable

/**
 * Who the app says it is: the brand's name, logo and the texts that introduce it.
 * The second brand document beside the theme, stored at `brand/{sellerId}/identity`
 * (doc/guides/whitelabel.md). Plain data; the bundled one is [BodenschaetzeIdentity].
 *
 * Texts are per language (`de`, `en`). A text that is absent falls back to the
 * compiled string resource, so a brand only stores what it wants to differ.
 * Contact details and the Impressum are not here: they come from the seller's
 * profile already.
 */
@Serializable
data class BrandIdentity(
    val schema: Int = SCHEMA,
    /** The brand as people say it, e.g. "Bodenschätze". Fills `%1$s` in the strings that name it. */
    val displayName: String,
    /** `bundled:<key>` for a logo compiled into the app, or an `https://` image. */
    val logo: String = BUNDLED_LOGO,
    val tagline: Map<String, String> = emptyMap(),
    val mission: Map<String, String> = emptyMap(),
    /** The privacy policy, per language. */
    val privacyUrl: Map<String, String> = emptyMap(),
) {
    companion object {
        const val SCHEMA = 1
        const val BUNDLED_LOGO = "bundled:logo_mark"
        const val MAX_NAME = 40
    }
}

/** The text in [language], else German, else any; null when the brand stores none. */
fun Map<String, String>.inLanguage(language: String): String? =
    this[language]?.takeIf { it.isNotBlank() }
        ?: this["de"]?.takeIf { it.isNotBlank() }
        ?: values.firstOrNull { it.isNotBlank() }

/** Why [identity] cannot be shown; empty when it can. */
fun problemsOf(identity: BrandIdentity): List<String> = buildList {
    if (identity.schema > BrandIdentity.SCHEMA) add("schema ${identity.schema} is newer than ${BrandIdentity.SCHEMA}")
    val name = identity.displayName.trim()
    if (name.isEmpty()) add("displayName is empty")
    if (name.length > BrandIdentity.MAX_NAME) add("displayName is longer than ${BrandIdentity.MAX_NAME}")
    if (identity.logo != BrandIdentity.BUNDLED_LOGO && !identity.logo.startsWith("https://")) {
        add("logo is neither ${BrandIdentity.BUNDLED_LOGO} nor an https URL")
    }
    identity.privacyUrl.forEach { (lang, url) ->
        if (!url.startsWith("https://")) add("privacyUrl.$lang is not an https URL")
    }
}

/**
 * The bundled identity: the name and the privacy policy (the localized `docs/de/`
 * copy the About screen has always linked). Every other text comes from the
 * resources.
 */
val BodenschaetzeIdentity = BrandIdentity(
    displayName = "Bodenschätze",
    privacyUrl = mapOf("de" to "https://leiter.github.io/newverse/de/privacy.html"),
)

/** The identity the app currently shows. Provided at the app root by `NewverseTheme`. */
val LocalBrandIdentity = staticCompositionLocalOf { BodenschaetzeIdentity }
