package com.together.newverse.domain.model

data class Conversation(
    val id: String = "",
    val participantIds: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val lastMessage: String = "",
    val lastMessageTimestamp: Long = 0L,
    val lastMessageSenderId: String = "",
    val unreadCounts: Map<String, Int> = emptyMap()
) {
    companion object {
        fun createId(userA: String, userB: String): String {
            return listOf(userA, userB).sorted().joinToString("_")
        }

        /**
         * The other party in a conversation, read out of the id rather than out of
         * the stored participant list.
         *
         * [createId] sorts the two uids and joins them with `_`, so the id carries
         * both participants and cannot disagree with itself. [participantIds] can:
         * it is written by whoever sends first, so a sender that does not know who
         * it is writing to stores a blank there and the thread loses the very fact
         * it needed. Reading the id instead means a thread is addressable from
         * nothing but its id and the reader's own uid -- which is all a screen
         * opened from a contact row is given.
         *
         * Matches the database rules' own test for a participant
         * (`beginsWith(auth.uid + '_') || endsWith('_' + auth.uid)`), so a
         * conversation this returns "" for is exactly one the reader may not touch.
         */
        fun otherParticipantIn(conversationId: String, myId: String): String = when {
            myId.isEmpty() -> ""
            conversationId == myId + "_" + myId -> myId
            conversationId.startsWith(myId + "_") -> conversationId.removePrefix(myId + "_")
            conversationId.endsWith("_" + myId) -> conversationId.removeSuffix("_" + myId)
            else -> ""
        }
    }

    fun getOtherParticipantId(myId: String): String =
        participantIds.firstOrNull { it != myId } ?: ""

    fun getOtherParticipantName(myId: String): String =
        participantNames[getOtherParticipantId(myId)] ?: ""

    fun getUnreadCount(myId: String): Int =
        unreadCounts[myId] ?: 0
}
