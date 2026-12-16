package com.together.newverse.ui.brand

import androidx.compose.runtime.staticCompositionLocalOf
import com.together.newverse.data.brand.BundledBrands
import kotlinx.serialization.Serializable

/**
 * Who the app says it is: the brand's name, logo and the texts that introduce it.
 * The second brand document beside the theme, stored at `brand/{sellerId}/identity`
 * (doc/guides/whitelabel.md). Plain data; the bundled one comes from the build's brand pack (`brands/<id>/brand.json`).
 *
 * Texts are per language (`de`, `en`). A text that is absent falls back to the
 * compiled string resource, so a brand only stores what it wants to differ.
 * The [impressum] and the fallback [contact] are the brand's too: a second brand must
 * not need a code change to show its own legal notice.
 */
@Serializable
data class BrandIdentity(
    val schema: Int = SCHEMA,
    /** The brand as people say it, e.g. the shop's name. Fills `%1$s` in the strings that name it. */
    val displayName: String,
    /** `bundled:<key>` for a logo compiled into the app, or an `https://` image. */
    val logo: String = BUNDLED_LOGO,
    val tagline: Map<String, String> = emptyMap(),
    val mission: Map<String, String> = emptyMap(),
    /** The privacy policy, per language. */
    val privacyUrl: Map<String, String> = emptyMap(),
    /** The legal notice the About screen shows. A stored identity without one keeps the bundled one. */
    val impressum: BrandImpressum? = null,
    /**
     * How to reach the brand when the seller has published no contact rows of their own
     * (the About screen's contact card). A stored identity without one keeps the bundled one.
     */
    val contact: BrandContact? = null,
    /** The year the business started ("Seit 2020" on the About screen). A stored identity without one keeps the bundled one. */
    val established: Int? = null,
) {
    companion object {
        const val SCHEMA = 1
        const val BUNDLED_LOGO = "bundled:logo_mark"
        // The lengths `brand/{sellerId}/identity` accepts (firebase/database.rules.json).
        const val MAX_NAME = 40
        const val MAX_TAGLINE = 200
        const val MAX_MISSION = 2000
        const val MAX_URL = 500
        const val MAX_IMPRESSUM_LINE = 500
        const val MAX_CONTACT = 200
        // The years `brand/{sellerId}/identity/established` accepts.
        const val EARLIEST_YEAR = 1800
        const val LATEST_YEAR = 2200
    }
}

/** The Impressum: who runs the shop and where. Plain text; `address` may hold line breaks. */
@Serializable
data class BrandImpressum(
    val owner: String,
    val address: String,
    /** Who represents the business, when that is not the owner; blank hides the line. */
    val representedBy: String = "",
)

/** The fallback contact. Blank hides a line. */
@Serializable
data class BrandContact(
    val phone: String = "",
    val email: String = "",
)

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
    if (identity.logo.length > BrandIdentity.MAX_URL) add("logo is longer than ${BrandIdentity.MAX_URL}")
    identity.tagline.forEach { (lang, text) ->
        if (text.length > BrandIdentity.MAX_TAGLINE) add("tagline.$lang is longer than ${BrandIdentity.MAX_TAGLINE}")
    }
    identity.mission.forEach { (lang, text) ->
        if (text.length > BrandIdentity.MAX_MISSION) add("mission.$lang is longer than ${BrandIdentity.MAX_MISSION}")
    }
    identity.impressum?.let { imp ->
        if (imp.owner.isBlank()) add("impressum.owner is empty")
        if (imp.address.isBlank()) add("impressum.address is empty")
        listOf("owner" to imp.owner, "address" to imp.address, "representedBy" to imp.representedBy).forEach { (key, text) ->
            if (text.length > BrandIdentity.MAX_IMPRESSUM_LINE) add("impressum.$key is longer than ${BrandIdentity.MAX_IMPRESSUM_LINE}")
        }
    }
    identity.established?.let { year ->
        if (year !in BrandIdentity.EARLIEST_YEAR..BrandIdentity.LATEST_YEAR) add("established $year is not a plausible year")
    }
    identity.contact?.let { c ->
        listOf("phone" to c.phone, "email" to c.email).forEach { (key, text) ->
            if (text.length > BrandIdentity.MAX_CONTACT) add("contact.$key is longer than ${BrandIdentity.MAX_CONTACT}")
        }
    }
    identity.privacyUrl.forEach { (lang, url) ->
        if (!url.startsWith("https://")) add("privacyUrl.$lang is not an https URL")
        if (url.length > BrandIdentity.MAX_URL) add("privacyUrl.$lang is longer than ${BrandIdentity.MAX_URL}")
    }
}

/** The identity the app currently shows. Provided at the app root by `NewverseTheme`. */
val LocalBrandIdentity = staticCompositionLocalOf { BundledBrands.active.identity }
