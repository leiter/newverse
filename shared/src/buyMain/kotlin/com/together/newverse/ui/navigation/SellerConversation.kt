package com.together.newverse.ui.navigation

import com.together.newverse.domain.model.Conversation
import com.together.newverse.ui.state.BuyAppState
import com.together.newverse.ui.state.UserState

/**
 * The route to the buyer's thread with the seller, or null when there is nobody to
 * address it to.
 *
 * This is what `ContactChannel.IN_APP_MESSAGE` opens instead of handing a `sms:`
 * URI to the phone. Two things have to be in hand for a thread to exist at all: the
 * buyer's own id, which a guest or a half-finished sign-in may not have yet, and
 * `connectedSellerId`, which is empty until the seller config has loaded. Either
 * missing means the contact row does nothing rather than navigating into a
 * conversation addressed to "" -- a path the database rules would reject anyway,
 * since they key on both uids.
 *
 * The id is built the same way everywhere ([Conversation.createId] sorts the pair),
 * so the buyer and the seller compute the same thread without either of them having
 * to have created it first.
 *
 * Lives in the buy flavor because only a buyer has a single seller to write to. A
 * seller has many buyers and reaches a thread from their conversation list.
 */
fun BuyAppState.sellerConversationRoute(): String? {
    val buyerId = (user as? UserState.LoggedIn)?.id.orEmpty()
    if (buyerId.isEmpty() || connectedSellerId.isEmpty()) return null
    return NavRoutes.Buy.ConversationDetail.createRoute(
        Conversation.createId(buyerId, connectedSellerId)
    )
}
