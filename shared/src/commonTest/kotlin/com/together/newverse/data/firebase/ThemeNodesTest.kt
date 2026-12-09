package com.together.newverse.data.firebase

import com.together.newverse.domain.repository.StoredTheme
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

class ThemeNodesTest {

    /**
     * The document as a snapshot hands it over: maps, and numbers as Double (iOS)
     * or Long (Android), with the empty `overrides` missing as Firebase drops it.
     */
    private fun asSnapshot(wholeAs: (Long) -> Number): Any? {
        val element = Json.parseToJsonElement(ThemeNodes.encode(BodenschaetzeTheme))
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
        val read = ThemeNodes.themeFromValue(asSnapshot { it })
        assertEquals(StoredTheme.Found(BodenschaetzeTheme), read)
    }

    @Test
    fun readsTheDocumentWithEveryNumberAsDouble() {
        val read = ThemeNodes.themeFromValue(asSnapshot { it.toDouble() })
        assertEquals(StoredTheme.Found(BodenschaetzeTheme), read)
    }

    @Test
    fun nothingStoredIsNone() {
        assertEquals(StoredTheme.None, ThemeNodes.themeFromValue(null))
    }

    @Test
    fun somethingElseIsUnreadable() {
        assertIs<StoredTheme.Unreadable>(ThemeNodes.themeFromValue("blue"))
        assertIs<StoredTheme.Unreadable>(ThemeNodes.themeFromValue(mapOf("schema" to "one")))
    }

    @Test
    fun unknownFieldsAreIgnored() {
        @Suppress("UNCHECKED_CAST")
        val withExtra = (asSnapshot { it } as Map<String, Any?>) + ("comesLater" to mapOf("x" to 1L))
        assertEquals(StoredTheme.Found(BodenschaetzeTheme), ThemeNodes.themeFromValue(withExtra))
    }
}
