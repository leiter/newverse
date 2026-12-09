package com.together.newverse.data.firebase

import com.together.newverse.domain.repository.StoredTheme
import com.together.newverse.ui.theme.spec.ThemeSpec
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Reads `brand/{sellerId}/theme` from the raw value a snapshot gives (maps, lists,
 * numbers, strings). Pure, so the parsing is tested without Firebase.
 */
internal object ThemeNodes {

    /** Lenient on what it does not know: a newer document may carry more. */
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun themeFromValue(raw: Any?): StoredTheme {
        if (raw == null) return StoredTheme.None
        if (raw !is Map<*, *>) return StoredTheme.Unreadable("not an object: ${raw::class.simpleName}")
        return try {
            StoredTheme.Found(json.decodeFromJsonElement(ThemeSpec.serializer(), toJson(raw)))
        } catch (e: IllegalArgumentException) {
            // SerializationException is an IllegalArgumentException.
            StoredTheme.Unreadable(e.message ?: "does not decode")
        }
    }

    fun encode(spec: ThemeSpec): String = json.encodeToString(ThemeSpec.serializer(), spec)

    fun decode(text: String): ThemeSpec? =
        try {
            json.decodeFromString(ThemeSpec.serializer(), text)
        } catch (e: IllegalArgumentException) {
            null
        }

    private fun toJson(value: Any?): JsonElement = when (value) {
        null -> JsonNull
        is Map<*, *> -> JsonObject(value.entries.associate { (k, v) -> k.toString() to toJson(v) })
        is List<*> -> JsonArray(value.map(::toJson))
        is Boolean -> JsonPrimitive(value)
        // Firebase hands whole numbers back as Long or Double depending on the
        // platform; an Int field must not see "1.0".
        is Number -> value.toDouble().let { d ->
            if (d % 1.0 == 0.0 && d >= Long.MIN_VALUE.toDouble() && d <= Long.MAX_VALUE.toDouble()) JsonPrimitive(d.toLong())
            else JsonPrimitive(d)
        }
        else -> JsonPrimitive(value.toString())
    }
}
