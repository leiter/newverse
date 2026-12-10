package com.together.newverse.data.firebase

import com.together.newverse.domain.repository.StoredDocument
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Reads the brand documents (`brand/{sellerId}/theme`, `/identity`) from the raw
 * value a snapshot gives (maps, lists, numbers, strings). Pure, so the parsing is
 * tested without Firebase.
 */
internal object BrandNodes {

    /** Lenient on what it does not know: a newer document may carry more. */
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun <T> fromValue(raw: Any?, serializer: KSerializer<T>): StoredDocument<T> {
        if (raw == null) return StoredDocument.None
        if (raw !is Map<*, *>) return StoredDocument.Unreadable("not an object: ${raw::class.simpleName}")
        return try {
            StoredDocument.Found(json.decodeFromJsonElement(serializer, toJson(raw)))
        } catch (e: IllegalArgumentException) {
            // SerializationException is an IllegalArgumentException.
            StoredDocument.Unreadable(e.message ?: "does not decode")
        }
    }

    /**
     * [value] as the maps, lists, strings and numbers a database write takes.
     * Defaults are written, so the rules see every key they require.
     */
    @Suppress("UNCHECKED_CAST")
    fun <T> toValue(value: T, serializer: KSerializer<T>): Map<String, Any?> =
        fromJson(json.encodeToJsonElement(serializer, value)) as Map<String, Any?>

    private fun fromJson(element: JsonElement): Any? = when (element) {
        is JsonNull -> null
        is JsonObject -> element.mapValues { (_, v) -> fromJson(v) }
        is JsonArray -> element.map(::fromJson)
        is JsonPrimitive -> when {
            element.isString -> element.content
            element.content == "true" || element.content == "false" -> element.content.toBoolean()
            else -> element.content.toLongOrNull() ?: element.content.toDouble()
        }
    }

    fun <T> encode(value: T, serializer: KSerializer<T>): String = json.encodeToString(serializer, value)

    fun <T> decode(text: String, serializer: KSerializer<T>): T? =
        try {
            json.decodeFromString(serializer, text)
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
