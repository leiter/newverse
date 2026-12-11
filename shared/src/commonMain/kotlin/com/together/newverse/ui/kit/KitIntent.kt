package com.together.newverse.ui.kit

import kotlinx.serialization.Serializable

/**
 * What a tap on a piece of server-fed UI asks the app to do: a behaviour the app
 * already has, named, never an instruction (doc/plans/humus-branch.md, rule 7).
 * The generalisation of `ActionKind` from the component's side: `ActionKind` says what
 * a published row *is*, an intent what tapping it *does*.
 *
 * Closed, and grown only when a producer needs a kind. A kind this version does not
 * know is skipped by [fromStored], so the element carrying it is not drawn.
 */
@Serializable
enum class IntentKind {
    /** Open a web address; [KitIntent.value] is the address without its scheme. */
    OPEN_URL,

    /** Bring a collapsed seller row back; the value names its slot. */
    EXPAND,

    /** Put a seller row away for good on this device; the value names its slot. */
    DISMISS,

    /** Open the panel that belongs to a slot (the choice picker); the value names it. */
    OPEN_PANEL;

    companion object {
        fun fromStored(raw: String?): IntentKind? = entries.firstOrNull { it.name == raw }
    }
}

@Serializable
data class KitIntent(val kind: IntentKind, val value: String = "") {
    /**
     * The address to open, with the scheme taken from the kind, never from the data;
     * null for a kind that opens nothing.
     */
    fun toUri(): String? = when (kind) {
        IntentKind.OPEN_URL -> "https://" + value
        IntentKind.EXPAND, IntentKind.DISMISS, IntentKind.OPEN_PANEL -> null
    }
}
