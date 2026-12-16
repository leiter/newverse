package com.together.newverse.data.brand

import com.together.newverse.ui.brand.BrandIdentity
import com.together.newverse.ui.theme.spec.ThemeSpec
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A pack's two files as the build embedded them (`BundledBrandSource`, generated). */
internal class BundledBrandText(val brand: String, val theme: String)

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
)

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
        )
    }
}
