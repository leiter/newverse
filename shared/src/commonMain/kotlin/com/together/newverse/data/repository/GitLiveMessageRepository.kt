package com.together.newverse.data.repository

import com.together.newverse.domain.model.Conversation
import com.together.newverse.domain.model.Message
import com.together.newverse.domain.repository.MessageRepository
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.database.DataSnapshot
import dev.gitlive.firebase.database.database
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import com.together.newverse.util.Log
import com.together.newverse.util.rethrowIfCancellation
import com.together.newverse.data.firebase.setValueAt

/**
 * Firebase Realtime Database implementation of MessageRepository.
 *
 * Firebase structure:
 * - conversations/{conversationId}/ - conversation metadata
 * - messages/{conversationId}/{messageId}/ - individual messages
 * - user_conversations/{userId}/{conversationId}: true - index for user's conversations
 */
class GitLiveMessageRepository : MessageRepository {

    private companion object {
        private const val TAG = "MessageRepo"
    }

    private val database = com.together.newverse.data.firebase.DbRoot
    private val conversationsRef = database.reference("conversations")
    private val messagesRef = database.reference("messages")
    private val userConversationsRef = database.reference("user_conversations")
    private val buyerBlockedRef = database.reference("buyer_blocked")

    override fun observeConversations(userId: String): Flow<List<Conversation>> {
        return userConversationsRef.child(userId).valueEvents.map { snapshot ->
            if (!snapshot.exists) return@map emptyList()

            val conversations = mutableListOf<Conversation>()
            snapshot.children.forEach { child ->
                val conversationId = child.key ?: return@forEach
                try {
                    val convSnapshot = getConversationSnapshot(conversationId)
                    if (convSnapshot != null) {
                        conversations.add(parseConversation(conversationId, convSnapshot))
                    }
                } catch (e: Exception) {
                    e.rethrowIfCancellation()
                    Log.d(TAG) { "Failed to fetch conversation $conversationId: ${e.message}" }
                }
            }
            conversations.sortedByDescending { it.lastMessageTimestamp }
        }
    }

    override fun observeMessages(conversationId: String): Flow<List<Message>> {
        return messagesRef.child(conversationId).valueEvents.map { snapshot ->
            if (!snapshot.exists) return@map emptyList()

            val messages = mutableListOf<Message>()
            snapshot.children.forEach { child ->
                try {
                    messages.add(parseMessage(conversationId, child))
                } catch (e: Exception) {
                    e.rethrowIfCancellation()
                    Log.d(TAG) { "Failed to parse message: ${e.message}" }
                }
            }
            messages.sortedBy { it.timestamp }
        }
    }

    override fun observeUnreadCount(userId: String): Flow<Int> {
        return userConversationsRef.child(userId).valueEvents.map { snapshot ->
            if (!snapshot.exists) return@map 0

            var totalUnread = 0
            snapshot.children.forEach { child ->
                val conversationId = child.key ?: return@forEach
                try {
                    val convSnapshot = getConversationSnapshot(conversationId)
                    if (convSnapshot != null) {
                        val conv = parseConversation(conversationId, convSnapshot)
                        totalUnread += conv.getUnreadCount(userId)
                    }
                } catch (e: Exception) {
                    e.rethrowIfCancellation()
                    // Skip failed conversations
                }
            }
            totalUnread
        }
    }

    @OptIn(ExperimentalUuidApi::class)
    override suspend fun sendMessage(
        conversationId: String,
        senderId: String,
        senderName: String,
        recipientId: String,
        recipientName: String,
        text: String
    ): Result<Message> {
        return try {
            // Check if sender is blocked by recipient
            val isBlocked = checkIfBlocked(senderId, recipientId)
            if (isBlocked) {
                return Result.failure(BlockedException())
            }

            val now = Clock.System.now().toEpochMilliseconds()
            val messageId = Uuid.random().toString()

            val message = Message(
                id = messageId,
                conversationId = conversationId,
                senderId = senderId,
                senderName = senderName,
                text = text,
                timestamp = now,
                isRead = false
            )

            // Write the message as a single map. The security rules only accept a
            // message that arrives complete with its senderId; writing field by
            // field would be rejected from the second field onwards.
            //
            // No `isRead` in it: a message nobody has marked is unread, so the field
            // is only ever written by markAsRead. It used to be sent as `false`, and
            // the rule on `isRead` accepts only a boolean -- which iOS does not send
            // through GitLive (see setValueAt), so every message from iOS was refused
            // whole, appeared for a moment and vanished.
            messagesRef.child(conversationId).child(messageId).setValue(
                mapOf(
                    "id" to messageId,
                    "senderId" to senderId,
                    "senderName" to senderName,
                    "text" to text,
                    "timestamp" to now
                )
            )

            // Update conversation metadata
            val convRef = conversationsRef.child(conversationId)
            convRef.child("lastMessage").setValue(text)
            convRef.child("lastMessageTimestamp").setValue(now)
            convRef.child("lastMessageSenderId").setValue(senderId)

            // Ensure participant info is set
            convRef.child("participantIds").child("0").setValue(
                listOf(senderId, recipientId).sorted()[0]
            )
            convRef.child("participantIds").child("1").setValue(
                listOf(senderId, recipientId).sorted()[1]
            )
            convRef.child("participantNames").child(senderId).setValue(senderName)
            convRef.child("participantNames").child(recipientId).setValue(recipientName)

            // Increment unread count for recipient
            incrementUnreadCount(conversationId, recipientId)

            // Ensure user_conversations index entries exist
            userConversationsRef.child(senderId).child(conversationId).setValue(true)
            userConversationsRef.child(recipientId).child(conversationId).setValue(true)

            Log.d(TAG) { "Message sent: $messageId in conversation $conversationId" }
            Result.success(message)
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            Log.d(TAG) { "Failed to send message: ${e.message}" }
            Result.failure(e)
        }
    }

    override suspend fun markAsRead(conversationId: String, userId: String): Result<Unit> {
        return try {
            // Reset unread count for this user
            conversationsRef.child(conversationId)
                .child("unreadCounts").child(userId).setValue(0)

            // Mark individual messages as read
            val snapshot = getMessagesSnapshot(conversationId)
            snapshot?.children?.forEach { child ->
                try {
                    val msgSenderId = child.child("senderId").value<String>()
                    val isRead = try {
                        child.child("isRead").value<Boolean>()
                    } catch (e: Exception) { false }

                    // Mark as read if message is from other user and not yet read
                    if (msgSenderId != userId && !isRead) {
                        val msgId = child.key ?: return@forEach
                        // Through setValueAt, so iOS writes a real boolean: the
                        // rule on `isRead` refuses anything else.
                        setValueAt("messages/$conversationId/$msgId/isRead", true)
                    }
                } catch (e: Exception) {
                    e.rethrowIfCancellation()
                    // Skip malformed messages
                }
            }

            Result.success(Unit)
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            Log.d(TAG) { "Failed to mark as read: ${e.message}" }
            Result.failure(e)
        }
    }

    override suspend fun getOrCreateConversation(
        userAId: String,
        userAName: String,
        userBId: String,
        userBName: String
    ): Result<Conversation> {
        return try {
            val conversationId = Conversation.createId(userAId, userBId)

            // Check if conversation already exists
            val existing = getConversationSnapshot(conversationId)
            if (existing != null) {
                // Update names in case they changed
                val convRef = conversationsRef.child(conversationId)
                convRef.child("participantNames").child(userAId).setValue(userAName)
                convRef.child("participantNames").child(userBId).setValue(userBName)

                return Result.success(parseConversation(conversationId, existing))
            }

            // Create new conversation
            val sortedIds = listOf(userAId, userBId).sorted()
            val convRef = conversationsRef.child(conversationId)
            convRef.child("participantIds").child("0").setValue(sortedIds[0])
            convRef.child("participantIds").child("1").setValue(sortedIds[1])
            convRef.child("participantNames").child(userAId).setValue(userAName)
            convRef.child("participantNames").child(userBId).setValue(userBName)
            convRef.child("lastMessage").setValue("")
            convRef.child("lastMessageTimestamp").setValue(0L)
            convRef.child("lastMessageSenderId").setValue("")
            convRef.child("unreadCounts").child(userAId).setValue(0)
            convRef.child("unreadCounts").child(userBId).setValue(0)

            // Add to user_conversations index
            userConversationsRef.child(userAId).child(conversationId).setValue(true)
            userConversationsRef.child(userBId).child(conversationId).setValue(true)

            val conversation = Conversation(
                id = conversationId,
                participantIds = sortedIds,
                participantNames = mapOf(userAId to userAName, userBId to userBName),
                lastMessage = "",
                lastMessageTimestamp = 0L,
                lastMessageSenderId = "",
                unreadCounts = mapOf(userAId to 0, userBId to 0)
            )

            Log.d(TAG) { "Conversation created: $conversationId" }
            Result.success(conversation)
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            Log.d(TAG) { "Failed to create conversation: ${e.message}" }
            Result.failure(e)
        }
    }

    // ===== Private helpers =====

    // `valueEvents` is a live subscription and never completes, so reading one value
    // out of it means taking the first and letting go -- `first()`. These three used
    // `collect { ... return@collect }`, which returns from the *lambda* and leaves the
    // collection running, so each of them suspended for ever on a node the caller
    // could read. Nothing threw and nothing logged; the work simply stopped at the
    // call, and every statement after it in the caller never ran. That is what left a
    // sent message with no `user_conversations` entry on either side -- the index the
    // other person's conversation list is built from -- and `markAsRead` zeroing its
    // own count and then stopping before it marked a single message.

    private suspend fun getConversationSnapshot(conversationId: String): DataSnapshot? =
        conversationsRef.child(conversationId).valueEvents.first().takeIf { it.exists }

    private suspend fun getMessagesSnapshot(conversationId: String): DataSnapshot? =
        messagesRef.child(conversationId).valueEvents.first().takeIf { it.exists }

    /**
     * Add one to [userId]'s unread count on this conversation.
     *
     * Read-then-write rather than a transaction, which is what it was before and is
     * honest about what it is: two people writing at the same instant can lose a
     * count. A lost count shows a smaller badge, which is worth less than the
     * complexity here -- but it is a real limit, not an oversight.
     */
    private suspend fun incrementUnreadCount(conversationId: String, userId: String) {
        try {
            val countRef = conversationsRef.child(conversationId)
                .child("unreadCounts").child(userId)
            val snap = countRef.valueEvents.first()
            val currentCount = try {
                if (snap.exists) snap.value<Int>() else 0
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                0
            }
            countRef.setValue(currentCount + 1)
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            Log.d(TAG) { "Failed to increment unread count: ${e.message}" }
        }
    }

    /**
     * Whether [recipientId] has blocked [senderId], read from
     * `buyer_blocked/{recipientId}/{senderId}`.
     *
     * A single read, not a subscription. It used to `collect` the live
     * `valueEvents` flow and `return@collect` out of the lambda -- which returns
     * from the lambda and leaves the collection running, so on a node the caller
     * *could* read this never returned and sending hung. It only ever appeared to
     * work because the read was refused and the exception below caught it.
     *
     * The answer here is a courtesy, not the enforcement: it exists so the person
     * typing gets told, and `database.rules.json` refuses the write regardless. A
     * false from a failed read therefore cannot let anything through -- the rules
     * have the last word, and the send fails there instead.
     */
    private suspend fun checkIfBlocked(senderId: String, recipientId: String): Boolean {
        if (senderId.isEmpty() || recipientId.isEmpty()) return false
        return try {
            buyerBlockedRef.child(recipientId).child(senderId).valueEvents.first().exists
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            Log.d(TAG) { "checkIfBlocked: unreadable, leaving it to the rules - ${e.message}" }
            false
        }
    }

    private fun parseConversation(id: String, snapshot: DataSnapshot): Conversation {
        val participantIds = mutableListOf<String>()
        try {
            snapshot.child("participantIds").children.forEach { child ->
                try {
                    participantIds.add(child.value<String>())
                } catch (e: Exception) { /* skip */ }
            }
        } catch (e: Exception) { /* no participants */ }

        val participantNames = mutableMapOf<String, String>()
        try {
            snapshot.child("participantNames").children.forEach { child ->
                val key = child.key ?: return@forEach
                try {
                    participantNames[key] = child.value<String>()
                } catch (e: Exception) { /* skip */ }
            }
        } catch (e: Exception) { /* no names */ }

        val unreadCounts = mutableMapOf<String, Int>()
        try {
            snapshot.child("unreadCounts").children.forEach { child ->
                val key = child.key ?: return@forEach
                try {
                    unreadCounts[key] = child.value<Int>()
                } catch (e: Exception) { /* skip */ }
            }
        } catch (e: Exception) { /* no unread counts */ }

        return Conversation(
            id = id,
            participantIds = participantIds,
            participantNames = participantNames,
            lastMessage = try { snapshot.child("lastMessage").value<String>() } catch (e: Exception) { "" },
            lastMessageTimestamp = try { snapshot.child("lastMessageTimestamp").value<Long>() } catch (e: Exception) { 0L },
            lastMessageSenderId = try { snapshot.child("lastMessageSenderId").value<String>() } catch (e: Exception) { "" },
            unreadCounts = unreadCounts
        )
    }

    /**
     * Every field is read as optional, because "missing" does not look the same on
     * both platforms. On Android `value<String>()` of an absent child throws, and the
     * old `catch` supplied the fallback. On iOS it returns `null` -- typed as a
     * non-null `String` -- so no fallback ran: a message without an `id` got a null
     * id, two of them made the list's item keys collide, and the conversation screen
     * crashed on opening. A message without `senderId` is still skipped, as before.
     */
    private fun parseMessage(conversationId: String, snapshot: DataSnapshot): Message {
        val senderId = snapshot.optional<String>("senderId")
            ?: throw IllegalStateException("message ${snapshot.key} has no senderId")
        return Message(
            id = snapshot.optional<String>("id")?.takeIf { it.isNotEmpty() } ?: snapshot.key.orEmpty(),
            conversationId = conversationId,
            senderId = senderId,
            senderName = snapshot.optional<String>("senderName").orEmpty(),
            text = snapshot.optional<String>("text").orEmpty(),
            timestamp = snapshot.optional<Long>("timestamp") ?: 0L,
            // Absent means unread: new messages are written without it.
            isRead = snapshot.optional<Boolean>("isRead") ?: false
        )
    }

    private inline fun <reified T> DataSnapshot.optional(name: String): T? = try {
        child(name).takeIf { it.exists }?.value<T?>()
    } catch (e: Exception) {
        null
    }
}

class BlockedException : Exception("Message could not be sent - contact is not available")
