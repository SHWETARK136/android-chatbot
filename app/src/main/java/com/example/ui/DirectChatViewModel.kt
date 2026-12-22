package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BotAiService
import com.example.data.DirectChatRepository
import com.example.model.AiAssistAction
import com.example.model.AiSupportMessage
import com.example.model.AiSupportSender
import com.example.model.Bot
import com.example.model.BotExporter
import com.example.model.DirectChat
import com.example.model.DirectChatHelper
import com.example.model.DirectMessage
import com.example.model.DirectMessageKind
import com.example.model.PublicProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "DirectChatViewModel"

data class DirectAiState(
    val smartReplies: List<String> = emptyList(),
    val isLoadingReplies: Boolean = false,
    val isAssistingDraft: Boolean = false,
    val summaryText: String? = null,
    val isSummarizing: Boolean = false,
    val errorMessage: String? = null
)

data class AiSupportRuntimeState(
    val isStreaming: Boolean = false,
    val streamingText: String = "",
    val errorMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class DirectChatViewModel(
    private val myUid: String,
    private val userDisplayName: String,
    private val userEmail: String,
    private val repository: DirectChatRepository,
    private val aiService: BotAiService
) : ViewModel() {

    private val _myProfile = MutableStateFlow(
        PublicProfile(
            id = myUid,
            userId = myUid,
            displayName = userDisplayName.ifBlank { userEmail.substringBefore("@").ifBlank { "BotCraft User" } },
            handle = DirectChatHelper.buildHandle(userDisplayName, userEmail, myUid),
            colorHex = DirectChatHelper.pickAvatarColor(myUid)
        )
    )
    val myProfile: StateFlow<PublicProfile> = _myProfile.asStateFlow()

    val directoryState: StateFlow<UiState<List<PublicProfile>>> = repository.observePublicProfiles()
        .map<List<PublicProfile>, UiState<List<PublicProfile>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(UiState.Error((fsErr ?: error).message ?: "Failed to load people directory."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val directChatsState: StateFlow<UiState<List<DirectChat>>> = repository.observeDirectChats()
        .map<List<DirectChat>, UiState<List<DirectChat>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(UiState.Error((fsErr ?: error).message ?: "Failed to load direct chats."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _activeChatId = MutableStateFlow<String?>(null)
    val activeChatId: StateFlow<String?> = _activeChatId.asStateFlow()

    val directMessagesState: StateFlow<UiState<List<DirectMessage>>> = _activeChatId
        .flatMapLatest { chatId ->
            if (chatId.isNullOrBlank()) {
                flowOf<UiState<List<DirectMessage>>>(UiState.Success(emptyList()))
            } else {
                repository.observeDirectMessages(chatId)
                    .map<List<DirectMessage>, UiState<List<DirectMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val fsErr = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsErr == null && error is CancellationException) throw error
                        emit(UiState.Error((fsErr ?: error).message ?: "Failed to load messages."))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val aiSupportMessagesState: StateFlow<UiState<List<AiSupportMessage>>> =
        repository.observeAiSupportMessages()
            .map<List<AiSupportMessage>, UiState<List<AiSupportMessage>>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(UiState.Error((fsErr ?: error).message ?: "Failed to load AI Support chat."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _directAiState = MutableStateFlow(DirectAiState())
    val directAiState: StateFlow<DirectAiState> = _directAiState.asStateFlow()

    private val _aiSupportRuntime = MutableStateFlow(AiSupportRuntimeState())
    val aiSupportRuntime: StateFlow<AiSupportRuntimeState> = _aiSupportRuntime.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private var lastAutoReplyMsgId: String? = null

    init {
        viewModelScope.launch {
            repository.ensureMyPublicProfile(userDisplayName, userEmail)
                .onSuccess { profile -> _myProfile.value = profile }
                .onFailure { err ->
                    Log.w(TAG, "Profile sync warning: ${err.message}")
                }
        }
    }

    fun consumeToast() {
        _toastMessage.value = null
    }

    fun selectDirectChat(chatId: String?) {
        if (_activeChatId.value != chatId) {
            _activeChatId.value = chatId
            _directAiState.value = DirectAiState()
            lastAutoReplyMsgId = null
        }
    }

    fun markChatReadIfNeeded(chat: DirectChat) {
        if (!chat.hasUnread(myUid)) return
        viewModelScope.launch {
            repository.markChatRead(chat)
        }
    }

    fun updateMyProfile(name: String, status: String) {
        viewModelScope.launch {
            repository.updateMyStatus(name, status)
                .onSuccess {
                    _myProfile.update {
                        it.copy(
                            displayName = name.trim().ifBlank { it.displayName },
                            statusMessage = status.trim()
                        )
                    }
                    _toastMessage.value = "Profile updated"
                }
                .onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "Failed to update profile."
                }
        }
    }

    fun startChatWith(other: PublicProfile, onOpened: (String) -> Unit) {
        viewModelScope.launch {
            repository.openOrCreateDirectChat(_myProfile.value, other)
                .onSuccess { chatId ->
                    selectDirectChat(chatId)
                    onOpened(chatId)
                }
                .onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "Could not start conversation."
                }
        }
    }

    fun sendDirectMessage(
        chat: DirectChat,
        text: String,
        kind: DirectMessageKind = DirectMessageKind.TEXT
    ) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            repository.sendDirectMessage(chat, _myProfile.value, cleaned, kind)
                .onSuccess {
                    _directAiState.update { it.copy(smartReplies = emptyList()) }
                }
                .onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "Message failed to send."
                }
        }
    }

    fun shareBotInDirectChat(chat: DirectChat, bot: Bot) {
        val summary = BotExporter.toReadableScript(bot).take(3500)
        sendDirectMessage(chat, summary, DirectMessageKind.BOT_SHARE)
    }

    fun deleteDirectMessage(chatId: String, messageId: String) {
        viewModelScope.launch {
            repository.deleteDirectMessage(chatId, messageId)
                .onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "Could not delete message."
                }
        }
    }

    fun loadSmartReplies(chat: DirectChat, messages: List<DirectMessage>, force: Boolean = false) {
        val lastMsg = messages.lastOrNull()
        if (!force && lastMsg?.id != null && lastMsg.id == lastAutoReplyMsgId) return
        if (_directAiState.value.isLoadingReplies) return
        lastAutoReplyMsgId = lastMsg?.id

        viewModelScope.launch {
            _directAiState.update { it.copy(isLoadingReplies = true, errorMessage = null) }
            try {
                val chips = aiService.generateSmartReplies(
                    otherPersonName = chat.otherName(myUid),
                    recentMessages = messages,
                    myUid = myUid
                )
                _directAiState.update {
                    it.copy(smartReplies = chips, isLoadingReplies = false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Smart replies failed", e)
                _directAiState.update {
                    it.copy(
                        isLoadingReplies = false,
                        errorMessage = e.localizedMessage ?: "Could not load smart replies."
                    )
                }
            }
        }
    }

    fun assistDraft(
        action: AiAssistAction,
        currentDraft: String,
        chat: DirectChat,
        messages: List<DirectMessage>,
        onResult: (String) -> Unit
    ) {
        if (_directAiState.value.isAssistingDraft) return
        viewModelScope.launch {
            _directAiState.update { it.copy(isAssistingDraft = true, errorMessage = null) }
            try {
                val drafted = aiService.assistMessageDraft(
                    action = action,
                    currentDraft = currentDraft,
                    recentMessages = messages,
                    myUid = myUid,
                    otherPersonName = chat.otherName(myUid)
                )
                _directAiState.update { it.copy(isAssistingDraft = false) }
                if (drafted.isNotBlank()) onResult(drafted)
            } catch (e: TimeoutCancellationException) {
                _directAiState.update {
                    it.copy(isAssistingDraft = false, errorMessage = "AI draft timed out.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI draft failed", e)
                _directAiState.update {
                    it.copy(
                        isAssistingDraft = false,
                        errorMessage = e.localizedMessage ?: "AI assistant failed."
                    )
                }
            }
        }
    }

    fun summarizeChat(chat: DirectChat, messages: List<DirectMessage>) {
        if (_directAiState.value.isSummarizing) return
        viewModelScope.launch {
            _directAiState.update { it.copy(isSummarizing = true, summaryText = null, errorMessage = null) }
            try {
                val summary = aiService.summarizeConversation(
                    otherPersonName = chat.otherName(myUid),
                    messages = messages,
                    myUid = myUid
                )
                _directAiState.update { it.copy(isSummarizing = false, summaryText = summary) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Summarize failed", e)
                _directAiState.update {
                    it.copy(
                        isSummarizing = false,
                        errorMessage = e.localizedMessage ?: "Could not summarize chat."
                    )
                }
            }
        }
    }

    fun dismissDirectSummary() {
        _directAiState.update { it.copy(summaryText = null, errorMessage = null) }
    }

    // --- Dedicated Google AI Support Chat ---

    fun sendAiSupportMessage(rawText: String, userBotNames: List<String>) {
        val text = rawText.trim()
        if (text.isEmpty() || _aiSupportRuntime.value.isStreaming) return

        val historySnapshot = (aiSupportMessagesState.value as? UiState.Success)?.data.orEmpty()

        viewModelScope.launch {
            _aiSupportRuntime.value = AiSupportRuntimeState(isStreaming = true, streamingText = "")
            val userRes = repository.appendAiSupportMessage(AiSupportSender.USER, text)
            if (userRes.isFailure) {
                _aiSupportRuntime.value = AiSupportRuntimeState(
                    errorMessage = userRes.exceptionOrNull()?.localizedMessage ?: "Failed to send."
                )
                return@launch
            }
            try {
                val reply = aiService.streamAiSupportReply(
                    history = historySnapshot,
                    userMessage = text,
                    userBotNames = userBotNames,
                    onDelta = { partial ->
                        _aiSupportRuntime.value = AiSupportRuntimeState(
                            isStreaming = true,
                            streamingText = partial
                        )
                    }
                )
                if (reply.isNotBlank()) {
                    repository.appendAiSupportMessage(AiSupportSender.AI, reply)
                }
                _aiSupportRuntime.value = AiSupportRuntimeState()
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI Support timed out", e)
                _aiSupportRuntime.value = AiSupportRuntimeState(
                    errorMessage = "Google AI Support timed out. Please try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI Support failed", e)
                _aiSupportRuntime.value = AiSupportRuntimeState(
                    errorMessage = e.localizedMessage ?: "AI Support unavailable right now."
                )
            }
        }
    }

    fun clearAiSupportChat() {
        viewModelScope.launch {
            repository.clearAiSupportChat()
                .onSuccess { _toastMessage.value = "AI Support chat cleared" }
                .onFailure { err -> _toastMessage.value = err.localizedMessage ?: "Failed to clear chat." }
        }
    }

    fun dismissAiSupportError() {
        _aiSupportRuntime.update { it.copy(errorMessage = null) }
    }
}
