package com.together.newverse.data.firebase

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * JSON text as the raw values a database snapshot gives: maps, lists, strings,
 * booleans, and whole numbers as Long, others as Double. Lets an RTDB export
 * (`firebase database:get`) go through the same `*Nodes` readers as live data.
 */
internal object RawJson {

    fun parse(text: String): Any? = toRaw(Json.parseToJsonElement(text))

    fun toRaw(element: JsonElement): Any? = when (element) {
        is JsonNull -> null
        is JsonObject -> element.mapValues { (_, v) -> toRaw(v) }
        is JsonArray -> element.map(::toRaw)
        is JsonPrimitive -> when {
            element.isString -> element.content
            element.content == "true" -> true
            element.content == "false" -> false
            else -> element.content.toLongOrNull() ?: element.content.toDouble()
        }
    }
}
