package com.together.newverse.ui.screens.buy

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.together.newverse.data.repository.BlockedException
import com.together.newverse.domain.model.Conversation
import com.together.newverse.domain.model.Message
import com.together.newverse.domain.repository.AuthRepository
import com.together.newverse.domain.repository.MessageRepository
import com.together.newverse.ui.state.core.AsyncState
import com.together.newverse.ui.state.core.asAsyncState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.together.newverse.util.Log


private const val TAG = "BuyerConvoVM"

@OptIn(ExperimentalCoroutinesApi::class)
class BuyerConversationViewModel(
    private val messageRepository: MessageRepository,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _conversationId = MutableStateFlow("")
    private val _inputText = MutableStateFlow("")
    val inputText: StateFlow<String> = _inputText.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _isBlocked = MutableStateFlow(false)
    val isBlocked: StateFlow<Boolean> = _isBlocked.asStateFlow()

    private val _currentUserId = MutableStateFlow("")
    val currentUserId: StateFlow<String> = _currentUserId.asStateFlow()

    init {
        viewModelScope.launch {
            _currentUserId.value = authRepository.getCurrentUserId() ?: ""
        }
    }

    val messagesState: StateFlow<AsyncState<List<Message>>> =
        _conversationId.flatMapLatest { convId ->
            if (convId.isEmpty()) {
                flowOf(AsyncState.Success(emptyList()))
            } else {
                messageRepository.observeMessages(convId).asAsyncState()
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AsyncState.Loading
        )

    fun setConversationId(conversationId: String) {
        _conversationId.value = conversationId
        markAsRead()
    }

    fun updateInputText(text: String) {
        _inputText.value = text
    }

    /**
     * Send what is typed to the other party in this thread.
     *
     * The recipient is derived from the conversation id rather than passed in. It
     * used to be a parameter, and every caller left it at its empty default: the
     * message itself still landed, because it carries only the *sender*, but
     * `user_conversations/{recipient}` never got its index entry -- and that index
     * is the whole of the other side's conversation list. So a message was stored
     * that the person it was addressed to had no way to see.
     *
     * [recipientName] is only what to file the name under, and blank is survivable;
     * the id is not.
     */
    fun sendMessage(recipientName: String) {
        val text = _inputText.value.trim()
        if (text.isEmpty()) return

        val conversationId = _conversationId.value
        val senderId = _currentUserId.value
        if (senderId.isEmpty()) return

        viewModelScope.launch {
            _isSending.value = true

            val recipientId = Conversation.otherParticipantIn(conversationId, senderId)
            if (recipientId.isEmpty()) {
                // Not a thread this user is part of, by the same test the rules
                // apply. Sending would be refused anyway; say so instead.
                Log.e(TAG) { "Refusing to send: $senderId is not a participant of $conversationId" }
                _isSending.value = false
                return@launch
            }

            messageRepository.sendMessage(
                conversationId = conversationId,
                senderId = senderId,
                senderName = authRepository.getCurrentUserInfo()?.displayName.orEmpty(),
                recipientId = recipientId,
                recipientName = recipientName,
                text = text
            ).onSuccess {
                _inputText.value = ""
                _isBlocked.value = false
            }.onFailure { error ->
                if (error is BlockedException) {
                    _isBlocked.value = true
                }
                Log.e(TAG) { "Failed to send message: ${error.message}" }
            }

            _isSending.value = false
        }
    }

    private fun markAsRead() {
        val conversationId = _conversationId.value
        if (conversationId.isEmpty()) return

        viewModelScope.launch {
            val userId = authRepository.getCurrentUserId() ?: return@launch
            messageRepository.markAsRead(conversationId, userId)
        }
    }
}
