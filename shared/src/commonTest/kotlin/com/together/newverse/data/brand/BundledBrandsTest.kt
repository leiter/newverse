package com.together.newverse.data.brand

import com.together.newverse.ui.brand.problemsOf
import com.together.newverse.ui.theme.spec.ThemeResolution
import com.together.newverse.ui.theme.spec.resolveTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Every brand pack this build carries (a test build is a debug build, so all of
 * `brands/`) is one the app can start with: it decodes, its identity passes the same
 * checks a stored one must, and its theme resolves in both modes. A pack that failed
 * here would crash the app on its first frame or draw it unreadable.
 */
class BundledBrandsTest {

    @Test
    fun theActivePackIsCarried() {
        assertTrue(BundledBrands.active.id in BundledBrands.ids)
    }

    @Test
    fun aTestBuildCarriesBodenschaetzeAndAtLeastOneOther() {
        assertTrue("bodenschaetze" in BundledBrands.ids, "ids: ${BundledBrands.ids}")
        assertTrue(BundledBrands.ids.size >= 2, "a debug build carries every pack; ids: ${BundledBrands.ids}")
    }

    @Test
    fun everyPackDecodesWithItsOwnId() {
        for (id in BundledBrands.ids) {
            val pack = BundledBrands.pack(id) ?: fail("$id: not decoded")
            assertEquals(id, pack.id)
        }
    }

    @Test
    fun everyPacksIdentityPassesTheStoredChecks() {
        for (id in BundledBrands.ids) {
            assertEquals(emptyList(), problemsOf(BundledBrands.pack(id)!!.identity), "brands/$id/brand.json identity")
        }
    }

    @Test
    fun everyPackHasAnImpressumAndANewCustomerName() {
        for (id in BundledBrands.ids) {
            val pack = BundledBrands.pack(id)!!
            assertTrue(pack.identity.impressum != null, "brands/$id/brand.json: identity.impressum is required")
            assertTrue(pack.newCustomerName.isNotBlank(), "brands/$id/brand.json: newCustomerName is empty")
        }
    }

    @Test
    fun everyPackCarriesItsLogoAndIconAsPng() {
        val signature = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte())
        for (id in BundledBrands.ids) {
            val pack = BundledBrands.pack(id)!!
            assertTrue(pack.logoPng.take(4) == signature.toList(), "brands/$id/logo.png is no PNG")
            assertTrue(pack.iconPng.take(4) == signature.toList(), "brands/$id/icon.png is no PNG")
        }
    }

    @Test
    fun everyPacksThemeResolvesInBothModes() {
        for (id in BundledBrands.ids) {
            for (dark in listOf(false, true)) {
                val r = resolveTheme(BundledBrands.pack(id)!!.theme, dark)
                if (r is ThemeResolution.Invalid) {
                    fail("brands/$id/theme.json (dark=$dark):\n" + r.problems.joinToString("\n"))
                }
            }
        }
    }

    @Test
    fun anUnknownPackIsNull() {
        assertEquals(null, BundledBrands.pack("no-such-brand"))
    }
}
