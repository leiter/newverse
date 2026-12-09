@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package com.together.newverse.data.firebase

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.database.DatabaseException
import dev.gitlive.firebase.database.database
import dev.gitlive.firebase.database.ios
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import platform.Foundation.NSError
import platform.Foundation.NSJSONSerialization
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataUsingEncoding
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

// Writes through the native FIRDatabase, with the payload built on the Objective-C
// side. Why it has to be built there, and not merely handed over:
//
// Kotlin/Native turns every Objective-C boolean back into its own boxed Boolean the
// moment Kotlin holds it as a value, and hands that to Objective-C as KotlinBoolean
// (objCType "c"), which Firebase stores as a number. That happens to
// +[NSNumber numberWithBool:] and to kCFBooleanTrue alike -- both were tried, and
// both reached Firebase as `SharedBoolean`, refused by `isBoolean()`. So the payload
// is written out as JSON and parsed by NSJSONSerialization, which produces real
// __NSCFBoolean values inside an NSDictionary. Kotlin only ever holds the dictionary,
// and passes it back as the same object, untouched.
//
// A boolean on its own cannot be held that way, so a single boolean leaf is written
// as an update of its parent: `{ "isRead": true }` at `messages/c/m`.

actual suspend fun setValueAt(path: String, value: Any?) {
    when (value) {
        is Boolean -> {
            val parent = path.substringBeforeLast('/', missingDelimiterValue = "")
            val leaf = path.substringAfterLast('/')
            updateChildrenAt(parent, mapOf(leaf to value))
        }
        is Map<*, *>, is List<*> -> write(path) { ref, done ->
            ref.setValue(nativeFromJson(toJson(value, dropNulls = true)), withCompletionBlock = done)
        }
        // Strings, numbers and null cross over as they are.
        else -> write(path) { ref, done -> ref.setValue(value, withCompletionBlock = done) }
    }
}

actual suspend fun updateChildrenAt(path: String, update: Map<String, Any?>) {
    // Top-level nulls stay: in a multi-path update they mean "delete this path".
    val json = JsonObject(update.mapValues { (_, v) -> toJson(v, dropNulls = true) })
    @Suppress("UNCHECKED_CAST")
    val native = nativeFromJson(json) as Map<Any?, *>
    write(path) { ref, done -> ref.updateChildValues(native, withCompletionBlock = done) }
}

private suspend fun write(
    path: String,
    block: (
        cocoapods.FirebaseDatabase.FIRDatabaseReference,
        (NSError?, cocoapods.FirebaseDatabase.FIRDatabaseReference?) -> Unit
    ) -> Unit
) {
    // Under the configured root (DbRoot), like every other path the app uses.
    val full = DbRoot.path(path)
    val ref = if (full.isEmpty()) Firebase.database.ios.reference()
    else Firebase.database.ios.referenceWithPath(full)
    suspendCancellableCoroutine { cont -> block(ref, completion(cont)) }
}

private fun completion(cont: CancellableContinuation<Unit>) =
    { error: NSError?, _: cocoapods.FirebaseDatabase.FIRDatabaseReference? ->
        if (error != null) {
            cont.resumeWithException(DatabaseException(error.localizedDescription, null))
        } else {
            cont.resume(Unit)
        }
    }

private fun nativeFromJson(json: JsonElement): Any? {
    val data = NSString.create(string = json.toString()).dataUsingEncoding(NSUTF8StringEncoding)
        ?: error("could not encode the write as UTF-8")
    return NSJSONSerialization.JSONObjectWithData(data, options = 0u, error = null)
        ?: error("NSJSONSerialization rejected the write")
}

/** Kotlin value -> JSON. A null inside a map is left out, as Firebase would. */
private fun toJson(value: Any?, dropNulls: Boolean): JsonElement = when (value) {
    null -> JsonNull
    is Boolean -> JsonPrimitive(value)
    is Number -> JsonPrimitive(value)
    is String -> JsonPrimitive(value)
    is Enum<*> -> JsonPrimitive(value.name)
    is Map<*, *> -> JsonObject(
        value.entries
            .filter { !dropNulls || it.value != null }
            .associate { (k, v) -> k.toString() to toJson(v, dropNulls) }
    )
    is List<*> -> JsonArray(value.map { toJson(it, dropNulls) })
    else -> throw IllegalArgumentException(
        "setValueAt cannot write a ${value::class.simpleName}; convert it to a map first"
    )
}
