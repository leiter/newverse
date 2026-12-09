package com.together.newverse.data.firebase

import com.together.newverse.shared.BuildKonfig
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.database.DatabaseReference
import dev.gitlive.firebase.database.database

/**
 * The one place that decides where in the Realtime Database the app's tree lives.
 *
 * Every path the app uses -- `articles/...`, `orders/...`, the relative keys of a
 * multi-path update -- is written as if the tree started at the root. [path] puts
 * [BuildKonfig.DB_ROOT] in front of it, so a build can work in a copy of the tree
 * (`/humus` on the long-lived branch) without a single call site knowing.
 *
 * Repositories hold this instead of `Firebase.database`, and [setValueAt] /
 * [updateChildrenAt] prefix their paths through it. Nothing else may call
 * `Firebase.database.reference` directly.
 */
object DbRoot {

    /** The configured root node, or "" for the database root. */
    val root: String = BuildKonfig.DB_ROOT.trim('/')

    /** [relative] under the configured root; "" is the configured root itself. */
    fun path(relative: String): String = prefixed(root, relative)

    /** Same as `Firebase.database.reference(path)`, under the configured root. */
    fun reference(relative: String = ""): DatabaseReference {
        val full = path(relative)
        return if (full.isEmpty()) Firebase.database.reference() else Firebase.database.reference(full)
    }

    internal fun prefixed(root: String, relative: String): String {
        val rel = relative.trim('/')
        return when {
            root.isEmpty() -> rel
            rel.isEmpty() -> root
            else -> "$root/$rel"
        }
    }
}
