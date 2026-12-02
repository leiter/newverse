package com.together.newverse.data.firebase

/**
 * Write [value] at [path] in the Realtime Database, with every boolean in it stored
 * as a boolean.
 *
 * GitLive's `setValue` cannot be trusted with that on iOS. A Kotlin `Boolean` crosses
 * into Objective-C as `KotlinBoolean`, an `NSNumber` subclass that Firebase's iOS SDK
 * does not recognise as a boolean, so it stores the number `0` or `1`. Nothing fails
 * on the device; the damage shows up elsewhere:
 *
 * - A rule that checks `newData.isBoolean()` refuses the write. That is how in-app
 *   messages were lost: every message carried `isRead: false`, the rule on `isRead`
 *   demands a boolean, and the whole message was denied with "Permission denied".
 * - Where no rule looks, the number is stored, and every reader in this codebase
 *   reads booleans with `as? Boolean`. A `1` is not a `Boolean`, so the reader falls
 *   back to its default and the flag silently reads as whatever that default is.
 *
 * Android stores real booleans either way, which is why the same account worked
 * there. Verified on the iOS simulator against dev on 2026-12-02: the message write
 * was refused with `isRead` in it and accepted without it, and `isRead` written on
 * its own was refused too.
 *
 * Use this, or [updateChildrenAt], for **any write whose payload holds a boolean
 * that means something**. A bare `setValue(true)` used as an index marker is safe as
 * it is: readers only ask whether the key exists.
 *
 * Values may be `String`, numbers, `Boolean`, `null`, and `Map<String, *>` / `List`
 * of those, nested. A `null` inside a map is left out, as Firebase would.
 */
expect suspend fun setValueAt(path: String, value: Any?)

/**
 * Multi-path update at [path], with booleans stored as booleans -- see [setValueAt].
 * Keys are paths relative to [path]; a `null` value deletes that path, as with
 * `updateChildren`.
 */
expect suspend fun updateChildrenAt(path: String, update: Map<String, Any?>)
