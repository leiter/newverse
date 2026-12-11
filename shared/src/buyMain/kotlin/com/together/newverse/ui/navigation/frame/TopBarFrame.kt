package com.together.newverse.ui.navigation.frame

import com.together.newverse.domain.model.ActionIcon
import com.together.newverse.domain.model.ActionKind
import com.together.newverse.domain.model.ActionLocation
import com.together.newverse.domain.model.SellerUiAction
import com.together.newverse.ui.kit.IntentKind
import com.together.newverse.ui.kit.KitAction
import com.together.newverse.ui.kit.KitIntent
import com.together.newverse.ui.navigation.NavRoutes
import com.together.newverse.ui.navigation.TopBarTitleSlot
import com.together.newverse.ui.state.BuyAppState
import kotlinx.serialization.Serializable

/*
 * The buyer's top bar as an app frame with slots, filled by data (Phase 5, first
 * target). `SellerUiAction` is one producer of these specs: [topBarFrame] projects
 * the published rows onto the slots this route owns, and every rule about which row
 * wins a slot lives here, tested, rather than in the composable that draws it.
 * `TopBarFrameActions.kt` draws a frame and reports taps as `KitAction`s; the
 * scaffold maps them to `BuyUiAction`s through [TopBarFrame.intentFor].
 */

/** A seller row the buyer collapsed, drawn as the icon it left behind. */
@Serializable
data class CollapsedRowSpec(val slot: ActionLocation, val icon: ActionIcon)

/** The seller's choice picker for this screen, an icon that opens its panel. */
@Serializable
data class ChoiceIconSpec(val slot: ActionLocation, val icon: ActionIcon)

/** A button the seller published. One is drawn labelled; more fold into a menu. */
@Serializable
data class PublishedButtonSpec(val id: String, val label: String, val intent: KitIntent)

/**
 * Everything the seller fills in the bar on one screen. [title] is the slot's key for
 * its animation; the trailing items are drawn inboard of the app's own icons, in the
 * order collapsed rows, choice, published buttons.
 */
data class TopBarFrame(
    val title: TopBarTitleSlot,
    val collapsed: List<CollapsedRowSpec> = emptyList(),
    val choice: ChoiceIconSpec? = null,
    val published: List<PublishedButtonSpec> = emptyList(),
) {
    /**
     * The intent behind a reported tap, or null for one this frame did not draw.
     * Ids: a collapsed row is `collapsed-{slot}` with parts `expand`/`dismiss`, the
     * choice icon `choice-{slot}`, a published button its row id.
     */
    fun intentFor(action: KitAction): KitIntent? {
        if (action !is KitAction.Invoke) return null
        collapsed.firstOrNull { collapsedId(it.slot) == action.id }?.let { row ->
            return when (action.part) {
                PART_EXPAND -> KitIntent(IntentKind.EXPAND, row.slot.name)
                PART_DISMISS_ROW -> KitIntent(IntentKind.DISMISS, row.slot.name)
                else -> null
            }
        }
        choice?.takeIf { choiceId(it.slot) == action.id }?.let { return KitIntent(IntentKind.OPEN_PANEL, it.slot.name) }
        return published.firstOrNull { it.id == action.id }?.intent
    }

    companion object {
        const val PART_EXPAND = "expand"
        const val PART_DISMISS_ROW = "dismiss"
        fun collapsedId(slot: ActionLocation) = "collapsed-${slot.name}"
        fun choiceId(slot: ActionLocation) = "choice-${slot.name}"
    }
}

/** The intent of a published button: only an address opens, its scheme from the kind. */
fun SellerUiAction.toIntent(): KitIntent? = when (kind) {
    ActionKind.OPEN_URL -> KitIntent(IntentKind.OPEN_URL, kind.normalize(value))
    ActionKind.ANNOUNCE, ActionKind.QUICK_MESSAGE, ActionKind.CHOICE -> null
}

/**
 * The bar for [route]. [displayTitle] is the screen's own name, the title when
 * nothing of the seller's holds the slot.
 *
 * The title slot, in order: the basket's own heading on the basket; the seller's
 * message box; the home announcement; the screen's name. **The announcement wins
 * over the message box** on home, where both compete: a sentence the seller tells
 * every buyer is worth more than a question only some will answer, and the box
 * comes back the moment the announcement is read and closed.
 *
 * Only Home and Profile carry seller items: the basket and the detail screens carry
 * numbers and flows a buyer is acting on.
 */
fun BuyAppState.topBarFrame(route: String, isBasket: Boolean, displayTitle: String): TopBarFrame {
    val home = route == NavRoutes.Home.route
    val profile = route == NavRoutes.Buy.Profile.route

    val announcement = if (home) homeTitleAnnouncement else null
    val prompt = when {
        home -> if (announcement != null) null else titlePromptFor(ActionLocation.TOPBAR_HOME_INPUT)
        profile -> titlePromptFor(ActionLocation.TOPBAR_PROFILE_INPUT)
        else -> null
    }
    val title = when {
        isBasket -> TopBarTitleSlot.Basket
        prompt != null -> TopBarTitleSlot.Prompt(prompt.location, prompt.value, prompt.dismissalKey)
        announcement != null -> TopBarTitleSlot.Announcement(announcement.value)
        else -> TopBarTitleSlot.Plain(displayTitle)
    }

    // On home both the announcement and the message box: they contend for one title,
    // so collapsing the announcement is also how a buyer reaches the question under it.
    val collapsibleSlots = when {
        home -> listOf(ActionLocation.TOPBAR_HOME_TITLE, ActionLocation.TOPBAR_HOME_INPUT)
        profile -> listOf(ActionLocation.TOPBAR_PROFILE_INPUT)
        else -> emptyList()
    }
    val collapsed = collapsibleSlots.mapNotNull { slot ->
        collapsedRowFor(slot)?.let { CollapsedRowSpec(slot, it.effectiveIcon) }
    }

    val choiceSlot = when {
        home -> ActionLocation.TOPBAR_HOME_CHOICE
        profile -> ActionLocation.TOPBAR_PROFILE_CHOICE
        else -> null
    }
    val choice = choiceSlot?.let { slot -> choicePickerFor(slot)?.let { ChoiceIconSpec(slot, it.effectiveIcon) } }

    val published = when {
        home -> topBarActionsFor(ActionLocation.TOPBAR_HOME)
        profile -> topBarActionsFor(ActionLocation.TOPBAR_PROFILE)
        else -> emptyList()
    }.mapNotNull { action -> action.toIntent()?.let { PublishedButtonSpec(action.id, action.label, it) } }

    return TopBarFrame(title, collapsed, choice, published)
}
