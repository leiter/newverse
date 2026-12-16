package com.together.newverse.data.brand

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Every brand pack builds against a Firebase config that is registered for its apps:
 * its own (`brands/<id>/firebase/`) or that of the pack it names in `firebaseFrom`.
 * A config for other app ids builds on iOS only until the copy phase refuses it, and on
 * Android fails in the Google Services task; this says so before either, with the pack's
 * name in the message.
 */
class BrandFirebaseConfigTest {

    private val root: File =
        generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "brands").isDirectory }

    private val packs: List<File> =
        File(root, "brands").listFiles().orEmpty().filter { File(it, "brand.json").isFile }.sortedBy { it.name }

    private fun manifest(pack: File): JsonObject = Json.parseToJsonElement(File(pack, "brand.json").readText()).jsonObject

    private fun firebasePack(pack: File): File =
        manifest(pack)["firebaseFrom"]?.jsonPrimitive?.content?.let { File(root, "brands/$it") } ?: pack

    /** A plist's top-level string [key], read the plain way: the files are Firebase's own XML. */
    private fun plistString(file: File, key: String): String? =
        Regex("<key>$key</key>\\s*<string>([^<]*)</string>").find(file.readText())?.groupValues?.get(1)

    @Test
    fun everyPackHasAFirebaseConfig() {
        for (pack in packs) {
            val firebase = firebasePack(pack)
            assertTrue(
                File(firebase, "firebase/android/debug/google-services.json").isFile,
                "brands/${pack.name}: no debug google-services.json in brands/${firebase.name}/firebase/android/debug/",
            )
            assertTrue(
                File(firebase, "firebase/ios/GoogleService-Info-Debug-Buy.plist").isFile,
                "brands/${pack.name}: no GoogleService-Info-Debug-Buy.plist in brands/${firebase.name}/firebase/ios/",
            )
        }
    }

    @Test
    fun aFirebaseFromPointsAtAPackWithItsOwnConfig() {
        for (pack in packs) {
            val from = manifest(pack)["firebaseFrom"]?.jsonPrimitive?.content ?: continue
            val target = File(root, "brands/$from")
            assertTrue(File(target, "brand.json").isFile, "brands/${pack.name}: firebaseFrom '$from' is no pack")
            assertTrue(
                manifest(target)["firebaseFrom"] == null,
                "brands/${pack.name}: firebaseFrom '$from' borrows in turn; point at the pack that owns the config",
            )
        }
    }

    @Test
    fun theAndroidConfigsAreRegisteredForThePacksApplicationIds() {
        for (pack in packs) {
            val base = manifest(pack).getValue("android").jsonObject.getValue("applicationId").jsonPrimitive.content
            for (buildType in listOf("debug", "release")) {
                val file = File(firebasePack(pack), "firebase/android/$buildType/google-services.json")
                if (!file.isFile) continue
                val packages = Json.parseToJsonElement(file.readText()).jsonObject.getValue("client").jsonArray.map {
                    it.jsonObject.getValue("client_info").jsonObject.getValue("android_client_info")
                        .jsonObject.getValue("package_name").jsonPrimitive.content
                }
                for (flavor in listOf("buy", "sell")) {
                    assertTrue(
                        "$base.$flavor" in packages,
                        "brands/${pack.name}: $buildType google-services.json has no app '$base.$flavor' (has $packages)",
                    )
                }
            }
        }
    }

    @Test
    fun theIosPlistsAreRegisteredForThePacksBundleIds() {
        for (pack in packs) {
            val bundleIds = manifest(pack).getValue("ios").jsonObject.getValue("bundleId").jsonObject
            for (configuration in listOf("Debug-Buy", "Release-Buy", "Debug-Sell", "Release-Sell")) {
                val file = File(firebasePack(pack), "firebase/ios/GoogleService-Info-$configuration.plist")
                if (!file.isFile) continue
                val flavor = configuration.substringAfter('-').lowercase()
                assertEquals(
                    bundleIds.getValue(flavor).jsonPrimitive.content,
                    plistString(file, "BUNDLE_ID"),
                    "brands/${pack.name}: ${file.name} is registered for another bundle id",
                )
                assertTrue(
                    plistString(file, "REVERSED_CLIENT_ID")?.isNotBlank() == true,
                    "brands/${pack.name}: ${file.name} has no REVERSED_CLIENT_ID; Google Sign-In cannot work",
                )
            }
        }
    }
}
