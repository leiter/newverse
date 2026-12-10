package com.together.newverse.data.firebase

import com.together.newverse.domain.repository.StoredDocument
import com.together.newverse.ui.brand.BrandIdentity
import com.together.newverse.ui.theme.spec.ThemeSpec
import com.together.newverse.ui.theme.spec.BodenschaetzeTheme
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class BrandNodesTest {

    /**
     * The document as a snapshot hands it over: maps, and numbers as Double (iOS)
     * or Long (Android), with the empty `overrides` missing as Firebase drops it.
     */
    private fun asSnapshot(wholeAs: (Long) -> Number): Any? {
        val element = Json.parseToJsonElement(BrandNodes.encode(BodenschaetzeTheme, ThemeSpec.serializer()))
        fun raw(e: JsonElement): Any? = when (e) {
            is JsonObject -> e.filterNot { (k, v) -> k == "overrides" }.mapValues { (_, v) -> raw(v) }
            is JsonArray -> e.map(::raw)
            is JsonPrimitive -> when {
                e.isString -> e.content
                e.booleanOrNull != null -> e.booleanOrNull
                e.longOrNull != null -> wholeAs(e.longOrNull!!)
                else -> e.doubleOrNull
            }
        }
        return raw(element)
    }

    @Test
    fun readsTheDocumentWithNumbersAsLong() {
        val read = BrandNodes.fromValue(asSnapshot { it }, ThemeSpec.serializer())
        assertEquals(StoredDocument.Found(BodenschaetzeTheme), read)
    }

    @Test
    fun readsTheDocumentWithEveryNumberAsDouble() {
        val read = BrandNodes.fromValue(asSnapshot { it.toDouble() }, ThemeSpec.serializer())
        assertEquals(StoredDocument.Found(BodenschaetzeTheme), read)
    }

    @Test
    fun nothingStoredIsNone() {
        assertEquals(StoredDocument.None, BrandNodes.fromValue(null, ThemeSpec.serializer()))
    }

    @Test
    fun somethingElseIsUnreadable() {
        assertIs<StoredDocument.Unreadable>(BrandNodes.fromValue("blue", ThemeSpec.serializer()))
        assertIs<StoredDocument.Unreadable>(BrandNodes.fromValue(mapOf("schema" to "one"), ThemeSpec.serializer()))
    }

    @Test
    fun unknownFieldsAreIgnored() {
        @Suppress("UNCHECKED_CAST")
        val withExtra = (asSnapshot { it } as Map<String, Any?>) + ("comesLater" to mapOf("x" to 1L))
        assertEquals(StoredDocument.Found(BodenschaetzeTheme), BrandNodes.fromValue(withExtra, ThemeSpec.serializer()))
    }

    @Test
    fun readsAnIdentityWithOnlyTheName() {
        val read = BrandNodes.fromValue(mapOf("schema" to 1L, "displayName" to "Bodenschätze"), BrandIdentity.serializer())
        assertEquals(StoredDocument.Found(BrandIdentity(displayName = "Bodenschätze")), read)
    }

    @Test
    fun readsPerLanguageTexts() {
        val read = BrandNodes.fromValue(
            mapOf("displayName" to "Hof", "tagline" to mapOf("de" to "Frisch", "en" to "Fresh")),
            BrandIdentity.serializer(),
        )
        assertEquals(StoredDocument.Found(BrandIdentity(displayName = "Hof", tagline = mapOf("de" to "Frisch", "en" to "Fresh"))), read)
    }
}
