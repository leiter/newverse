package com.together.newverse.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals

class ConversationTest {

    private val buyer = "buyerUid0000000000000000000"
    private val seller = "sellerUid000000000000000000"

    @Test
    fun `the id carries both participants whichever order they are given in`() {
        assertEquals(
            Conversation.createId(buyer, seller),
            Conversation.createId(seller, buyer)
        )
    }

    @Test
    fun `either participant can read the other out of the id`() {
        val id = Conversation.createId(buyer, seller)
        assertEquals(seller, Conversation.otherParticipantIn(id, buyer))
        assertEquals(buyer, Conversation.otherParticipantIn(id, seller))
    }

    @Test
    fun `the other participant is found at either end of the id`() {
        // createId sorts, so which side a uid lands on is not something a caller
        // chooses. Both orders must work or half of all threads break.
        assertEquals("zzz", Conversation.otherParticipantIn("aaa_zzz", "aaa"))
        assertEquals("aaa", Conversation.otherParticipantIn("aaa_zzz", "zzz"))
    }

    @Test
    fun `a stranger gets nothing, matching what the rules would allow them`() {
        val id = Conversation.createId(buyer, seller)
        assertEquals("", Conversation.otherParticipantIn(id, "strangerUid"))
    }

    @Test
    fun `an empty reader is not a participant in anything`() {
        // The case that caused the bug: a blank id must never be read as a
        // participant, or a message gets addressed to nobody.
        assertEquals("", Conversation.otherParticipantIn(Conversation.createId(buyer, seller), ""))
        assertEquals("", Conversation.otherParticipantIn("", ""))
    }

    @Test
    fun `a uid that merely contains the reader's id is not the reader`() {
        // Prefix matching has to be anchored on the separator, or "aaa" would
        // match the thread between "aaabbb" and someone else and read a
        // truncated uid out of it.
        assertEquals("", Conversation.otherParticipantIn("aaabbb_zzz", "aaa"))
        assertEquals("", Conversation.otherParticipantIn("zzz_aaabbb", "aaa"))
    }

    @Test
    fun `a thread with oneself resolves to oneself rather than to nobody`() {
        // Degenerate and not reachable from the UI, but createId(x, x) is "x_x" and
        // returning "" there would look like the stranger case.
        assertEquals(buyer, Conversation.otherParticipantIn("${buyer}_$buyer", buyer))
    }

    @Test
    fun `unread counts and names default rather than throwing`() {
        val c = Conversation(id = "a_b", participantIds = listOf("a", "b"))
        assertEquals(0, c.getUnreadCount("a"))
        assertEquals("", c.getOtherParticipantName("a"))
        assertEquals("b", c.getOtherParticipantId("a"))
    }
}
