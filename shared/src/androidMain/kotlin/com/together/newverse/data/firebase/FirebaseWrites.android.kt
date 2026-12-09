package com.together.newverse.data.firebase


// Android stores Kotlin booleans as booleans, so GitLive's own writes are right here.
//
// Each branch calls setValue with the same static type the call sites used before
// this helper existed -- a Map<String, Any?> for a record, a Boolean for a leaf --
// because GitLive's setValue is reified on that type. Android's writes are therefore
// the ones it always made; only iOS takes a different road.

@Suppress("UNCHECKED_CAST")
actual suspend fun setValueAt(path: String, value: Any?) {
    val ref = DbRoot.reference(path)
    when (value) {
        is Map<*, *> -> ref.setValue(value as Map<String, Any?>)
        is Boolean -> ref.setValue(value)
        is String -> ref.setValue(value)
        is Long -> ref.setValue(value)
        is Int -> ref.setValue(value)
        is Double -> ref.setValue(value)
        is List<*> -> ref.setValue(value as List<Any?>)
        null -> ref.removeValue()
        else -> throw IllegalArgumentException(
            "setValueAt cannot write a ${value::class.simpleName}; convert it to a map first"
        )
    }
}

actual suspend fun updateChildrenAt(path: String, update: Map<String, Any?>) {
    // "" is the configured root, for multi-path updates.
    val ref = DbRoot.reference(path)
    ref.updateChildren(update)
}
