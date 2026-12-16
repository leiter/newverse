package com.together.newverse.data.brand

import com.together.newverse.ui.brand.BrandIdentity
import com.together.newverse.ui.theme.spec.ThemeSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.io.encoding.Base64

/**
 * A pack's files as the build embedded them (`BundledBrandSource`, generated): the two
 * JSON documents as text, the two images as base64 in pieces.
 */
internal class BundledBrandText(
    val brand: String,
    val theme: String,
    val logo: List<String>,
    val icon: List<String>,
)

/**
 * A brand as a build carries it: the identity and theme it falls back to when Firebase
 * has none stored (or cannot be reached). Read from a brand pack, `brands/<id>/`.
 */
data class BrandPack(
    val id: String,
    val identity: BrandIdentity,
    val theme: ThemeSpec,
    /**
     * The display name a new buyer profile is stored with until the buyer states their
     * own. Build data, not part of the stored identity: it is written into profiles and
     * recognised in them later, so it must not change under a running app.
     */
    val newCustomerName: String,
    /**
     * The mark (`logo.png`): a black-on-transparent template the app tints from the
     * scheme. Shown where the identity's logo is `bundled:logo_mark`.
     */
    val logoPng: ByteArray,
    /** The app icon in full colour (`icon.png`), as the About screen shows it. */
    val iconPng: ByteArray,
) {
    // Identity by id: a pack is decoded once per build.
    override fun equals(other: Any?): Boolean = other is BrandPack && other.id == id &&
        other.identity == identity && other.theme == theme && other.newCustomerName == newCustomerName
    override fun hashCode(): Int = id.hashCode()
}

/** The part of `brand.json` the app reads; ids and store settings are the build's. */
@Serializable
private class BrandManifest(val id: String, val identity: BrandIdentity, val newCustomerName: String)

/**
 * The brand packs compiled into this build. [active] is the one the build is for
 * (`-Pbrand`); a debug build carries every pack under `brands/` besides it ([ids]).
 *
 * Nothing here names a brand: which one this is lives in the pack, and the app code
 * reads it through [active] (or the brand sync that falls back to it).
 */
object BundledBrands {
    private val json = Json { ignoreUnknownKeys = true }
    private val decoded: Map<String, Lazy<BrandPack>> =
        BundledBrandSource.packs.mapValues { (id, text) -> lazy { decode(id, text) } }

    /** Every pack this build carries, the active one included. */
    val ids: List<String> = BundledBrandSource.packs.keys.toList()

    /** The brand this build is for. */
    val active: BrandPack by lazy { requireNotNull(pack(BundledBrandSource.ACTIVE)) }

    private val selected by lazy { MutableStateFlow(active) }

    /**
     * The pack the app falls back to right now: [active], unless the debug brand switcher
     * picked another ([select]). What a seller stores in Firebase still wins over it.
     */
    val current: StateFlow<BrandPack> get() = selected.asStateFlow()

    /**
     * Makes [id] the [current] pack. For the debug brand switcher, in fake mode: the
     * seller ids, store ids and resources stay the build's. False when this build
     * does not carry [id] (a release carries only its own).
     */
    fun select(id: String): Boolean {
        val pack = pack(id) ?: return false
        selected.value = pack
        return true
    }

    /** The pack [id], decoded; null when this build does not carry it. Throws on a malformed pack. */
    fun pack(id: String): BrandPack? = decoded[id]?.value

    private fun decode(id: String, text: BundledBrandText): BrandPack {
        val manifest = json.decodeFromString(BrandManifest.serializer(), text.brand)
        check(manifest.id == id) { "brands/$id/brand.json says id '${manifest.id}'" }
        return BrandPack(
            id = id,
            identity = manifest.identity,
            theme = json.decodeFromString(ThemeSpec.serializer(), text.theme),
            newCustomerName = manifest.newCustomerName,
            logoPng = Base64.decode(text.logo.joinToString("")),
            iconPng = Base64.decode(text.icon.joinToString("")),
        )
    }
}
