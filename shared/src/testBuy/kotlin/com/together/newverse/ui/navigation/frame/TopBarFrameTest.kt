package com.together.newverse.ui.navigation.frame

import com.together.newverse.domain.model.AccessStatus
import com.together.newverse.domain.model.ActionKind
import com.together.newverse.domain.model.ActionLocation
import com.together.newverse.domain.model.SellerUiAction
import com.together.newverse.ui.kit.IntentKind
import com.together.newverse.ui.kit.KitAction
import com.together.newverse.ui.kit.KitIntent
import com.together.newverse.ui.kit.PART_PRESS
import com.together.newverse.ui.navigation.NavRoutes
import com.together.newverse.ui.navigation.TopBarTitleSlot
import com.together.newverse.ui.state.BuyAppState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Which seller row fills which part of the buyer's bar, per screen. */
class TopBarFrameTest {

    private val home = NavRoutes.Home.route
    private val profile = NavRoutes.Buy.Profile.route

    private val announcement = SellerUiAction(
        id = "ann", kind = ActionKind.ANNOUNCE, value = "Heute Spargel", location = ActionLocation.TOPBAR_HOME_TITLE,
    )
    private val homeBox = SellerUiAction(
        id = "box", kind = ActionKind.QUICK_MESSAGE, value = "Was fehlt dir?", location = ActionLocation.TOPBAR_HOME_INPUT,
    )
    private val profileBox = homeBox.copy(id = "pbox", location = ActionLocation.TOPBAR_PROFILE_INPUT)
    private val choice = SellerUiAction(
        id = "ch", kind = ActionKind.CHOICE, value = "Welche Sorte?", location = ActionLocation.TOPBAR_HOME_CHOICE,
        options = listOf("Rot", "Grün"),
    )
    private val link = SellerUiAction(
        id = "l1", label = "Wünsche", value = "https://example.org/w", location = ActionLocation.TOPBAR_HOME,
    )

    private fun state(vararg rows: SellerUiAction, collapsed: Set<String> = emptySet()) = BuyAppState(
        isAccessStatusLoaded = true,
        accessStatus = AccessStatus.APPROVED,
        sellerUiActions = rows.toList(),
        collapsedRows = collapsed,
    )

    @Test
    fun `on home the announcement wins the title over the message box`() {
        val frame = state(announcement, homeBox).topBarFrame(home, isBasket = false, displayTitle = "Probehof")
        assertEquals(TopBarTitleSlot.Announcement("Heute Spargel"), frame.title)
    }

    @Test
    fun `with the announcement collapsed the message box takes the title and the announcement leaves its icon`() {
        val frame = state(announcement, homeBox, collapsed = setOf(announcement.dismissalKey))
            .topBarFrame(home, isBasket = false, displayTitle = "Probehof")
        assertEquals(
            TopBarTitleSlot.Prompt(ActionLocation.TOPBAR_HOME_INPUT, "Was fehlt dir?", homeBox.dismissalKey),
            frame.title,
        )
        assertEquals(listOf(ActionLocation.TOPBAR_HOME_TITLE), frame.collapsed.map { it.slot })
    }

    @Test
    fun `the basket keeps its own heading whatever the seller published`() {
        val frame = state(announcement, homeBox).topBarFrame(home, isBasket = true, displayTitle = "Warenkorb")
        assertEquals(TopBarTitleSlot.Basket, frame.title)
    }

    @Test
    fun `the profile shows its own message box and never the home announcement`() {
        val frame = state(announcement, homeBox, profileBox).topBarFrame(profile, isBasket = false, displayTitle = "Profil")
        assertEquals(ActionLocation.TOPBAR_PROFILE_INPUT, (frame.title as TopBarTitleSlot.Prompt).location)
    }

    @Test
    fun `screens other than home and profile carry nothing of the seller's`() {
        val frame = state(announcement, homeBox, choice, link)
            .topBarFrame(NavRoutes.Buy.Messages.route, isBasket = false, displayTitle = "Nachrichten")
        assertEquals(TopBarFrame(TopBarTitleSlot.Plain("Nachrichten")), frame)
    }

    @Test
    fun `a published link becomes a button whose address takes its scheme from the kind`() {
        val frame = state(link).topBarFrame(home, isBasket = false, displayTitle = "Probehof")
        val button = frame.published.single()
        assertEquals(PublishedButtonSpec("l1", "Wünsche", KitIntent(IntentKind.OPEN_URL, "example.org/w")), button)
        assertEquals("https://example.org/w", button.intent.toUri())
    }

    @Test
    fun `the choice picker on home is an icon that opens its panel`() {
        val frame = state(choice).topBarFrame(home, isBasket = false, displayTitle = "Probehof")
        val icon = frame.choice!!
        assertEquals(ActionLocation.TOPBAR_HOME_CHOICE, icon.slot)
        assertEquals(
            KitIntent(IntentKind.OPEN_PANEL, "TOPBAR_HOME_CHOICE"),
            frame.intentFor(KitAction.Invoke(TopBarFrame.choiceId(icon.slot), PART_PRESS)),
        )
    }

    @Test
    fun `a collapsed icon reports expand on a tap and dismiss on a long press`() {
        val frame = state(announcement, collapsed = setOf(announcement.dismissalKey))
            .topBarFrame(home, isBasket = false, displayTitle = "Probehof")
        val id = TopBarFrame.collapsedId(ActionLocation.TOPBAR_HOME_TITLE)
        assertEquals(KitIntent(IntentKind.EXPAND, "TOPBAR_HOME_TITLE"), frame.intentFor(KitAction.Invoke(id, TopBarFrame.PART_EXPAND)))
        assertEquals(KitIntent(IntentKind.DISMISS, "TOPBAR_HOME_TITLE"), frame.intentFor(KitAction.Invoke(id, TopBarFrame.PART_DISMISS_ROW)))
    }

    @Test
    fun `a tap the frame did not draw means nothing`() {
        val frame = state(link).topBarFrame(home, isBasket = false, displayTitle = "Probehof")
        assertNull(frame.intentFor(KitAction.Invoke("elsewhere", PART_PRESS)))
        assertNull(frame.intentFor(KitAction.Toggle("l1", PART_PRESS, true)))
    }

    @Test
    fun `an unknown intent kind reads as nothing`() {
        assertNull(IntentKind.fromStored("ADD_TO_BASKET_V9"))
        assertTrue(IntentKind.entries.all { IntentKind.fromStored(it.name) == it })
    }
}
