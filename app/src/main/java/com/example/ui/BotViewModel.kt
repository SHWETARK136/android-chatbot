package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BotAiService
import com.example.data.BotRepository
import com.example.model.AutoReplyRule
import com.example.model.Bot
import com.example.model.BotEngine
import com.example.model.BotMode
import com.example.model.BotTone
import com.example.model.ChatMessage
import com.example.model.MessageSender
import com.example.model.MessageSource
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

private const val TAG = "BotViewModel"

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface BuilderUiState {
    data object Idle : BuilderUiState
    data class Building(val progressChars: Int) : BuilderUiState
    data class Ready(val draft: Bot) : BuilderUiState
    data class Error(val message: String) : BuilderUiState
}

data class ChatRuntimeState(
    val isThinking: Boolean = false,
    val streamingReply: String = "",
    val errorMessage: String? = null
)

data class RuleSuggestState(
    val isSuggesting: Boolean = false,
    val errorMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class BotViewModel(
    private val repository: BotRepository,
    private val aiService: BotAiService
) : ViewModel() {

    val botsState: StateFlow<UiState<List<Bot>>> = repository.observeBots()
        .map<List<Bot>, UiState<List<Bot>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(UiState.Error(rootError.message ?: "Failed to load chatbots."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _activeBotId = MutableStateFlow<String?>(null)
    val activeBotId: StateFlow<String?> = _activeBotId.asStateFlow()

    val messagesState: StateFlow<UiState<List<ChatMessage>>> = _activeBotId
        .flatMapLatest { botId ->
            if (botId.isNullOrBlank()) {
                flowOf<UiState<List<ChatMessage>>>(UiState.Success(emptyList()))
            } else {
                repository.observeMessages(botId)
                    .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        emit(UiState.Error(rootError.message ?: "Failed to load messages."))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _builderState = MutableStateFlow<BuilderUiState>(BuilderUiState.Idle)
    val builderState: StateFlow<BuilderUiState> = _builderState.asStateFlow()

    private val _chatRuntime = MutableStateFlow(ChatRuntimeState())
    val chatRuntime: StateFlow<ChatRuntimeState> = _chatRuntime.asStateFlow()

    private val _ruleSuggestState = MutableStateFlow(RuleSuggestState())
    val ruleSuggestState: StateFlow<RuleSuggestState> = _ruleSuggestState.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    fun selectBot(botId: String?) {
        if (_activeBotId.value != botId) {
            _activeBotId.value = botId
            _chatRuntime.value = ChatRuntimeState()
        }
    }

    fun getBotById(botId: String): Bot? {
        val current = botsState.value
        return if (current is UiState.Success) current.data.firstOrNull { it.id == botId } else null
    }

    fun consumeToast() {
        _toastMessage.value = null
    }

    fun resetBuilder() {
        _builderState.value = BuilderUiState.Idle
    }

    fun autoBuildBot(idea: String, tone: BotTone, mode: BotMode) {
        val cleaned = idea.trim()
        if (cleaned.length < 4) {
            _builderState.value = BuilderUiState.Error("Describe your bot in a few words first.")
            return
        }
        viewModelScope.launch {
            _builderState.value = BuilderUiState.Building(progressChars = 0)
            try {
                val draft = aiService.autoBuildBot(
                    idea = cleaned,
                    tone = tone,
                    mode = mode,
                    onProgressCharCount = { count ->
                        _builderState.value = BuilderUiState.Building(progressChars = count)
                    }
                )
                _builderState.value = BuilderUiState.Ready(draft)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Auto-build timed out", e)
                _builderState.value = BuilderUiState.Error("AI took too long to respond. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Auto-build failed", e)
                _builderState.value = BuilderUiState.Error(
                    e.localizedMessage ?: "Could not auto-build chatbot right now."
                )
            }
        }
    }

    fun saveBotAndOpen(bot: Bot, onSaved: (String) -> Unit) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.createBotWithGreeting(bot)
            _isSaving.value = false
            result.onSuccess { newBotId ->
                _builderState.value = BuilderUiState.Idle
                _toastMessage.value = "${bot.name} is ready!"
                onSaved(newBotId)
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Failed to save chatbot."
            }
        }
    }

    fun createBlankBot(name: String, emoji: String, colorHex: String, onSaved: (String) -> Unit) {
        val bot = Bot(
            name = name.trim().ifBlank { "My New Bot" },
            description = "Custom WhatsApp-style auto-reply bot.",
            avatarEmoji = emoji.ifBlank { "💬" },
            colorHex = colorHex,
            greetingMessage = "Hi! Welcome to ${name.trim().ifBlank { "our chat" }}! How can I help?",
            fallbackMessage = "Sorry, I didn't catch that. Try asking for 'help' or 'hours'.",
            systemPrompt = "You are a helpful WhatsApp assistant for ${name.trim().ifBlank { "this business" }}. Keep answers short and clear.",
            mode = BotMode.HYBRID.name,
            tone = BotTone.FRIENDLY.name,
            active = true,
            rules = listOf(
                AutoReplyRule(
                    name = "Welcome Help",
                    keywords = listOf("hi", "hello", "help"),
                    replyText = "Hey! I'm online and ready to help. Ask me anything!",
                    quickReplies = listOf("Hours", "Pricing"),
                    priority = 8
                )
            ),
            samplePrompts = listOf("Hi", "Hours", "Pricing")
        )
        saveBotAndOpen(bot, onSaved)
    }

    fun duplicateBot(bot: Bot, onDuplicated: (String) -> Unit = {}) {
        val copy = bot.copy(
            id = "",
            name = "${bot.name} (Copy)".take(80),
            messageCount = 0L
        )
        saveBotAndOpen(copy, onDuplicated)
    }

    fun updateBot(bot: Bot) {
        viewModelScope.launch {
            val result = repository.updateBotConfig(bot)
            result.onSuccess {
                _toastMessage.value = "Changes saved"
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Could not save changes."
            }
        }
    }

    fun toggleBotActive(bot: Bot) {
        viewModelScope.launch {
            val next = !bot.active
            repository.toggleBotActive(bot.id, next)
                .onSuccess {
                    _toastMessage.value = if (next) "${bot.name} is active" else "${bot.name} paused"
                }
                .onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "Failed to update status."
                }
        }
    }

    fun setBotMode(bot: Bot, mode: BotMode) {
        viewModelScope.launch {
            repository.updateBotMode(bot.id, mode)
                .onSuccess {
                    _toastMessage.value = "Switched to ${mode.label}"
                }
                .onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "Failed to change mode."
                }
        }
    }

    fun saveRule(bot: Bot, rule: AutoReplyRule) {
        val existingIdx = bot.rules.indexOfFirst { it.id == rule.id }
        val updatedRules = if (existingIdx >= 0) {
            bot.rules.toMutableList().apply { set(existingIdx, rule) }
        } else {
            (listOf(rule) + bot.rules).take(40)
        }
        updateBot(bot.copy(rules = updatedRules))
    }

    fun toggleRule(bot: Bot, ruleId: String) {
        val updatedRules = bot.rules.map { rule ->
            if (rule.id == ruleId) rule.copy(enabled = !rule.enabled) else rule
        }
        updateBot(bot.copy(rules = updatedRules))
    }

    fun deleteRule(bot: Bot, ruleId: String) {
        val updatedRules = bot.rules.filterNot { it.id == ruleId }
        updateBot(bot.copy(rules = updatedRules))
    }

    fun suggestMoreRules(bot: Bot) {
        if (_ruleSuggestState.value.isSuggesting) return
        viewModelScope.launch {
            _ruleSuggestState.value = RuleSuggestState(isSuggesting = true)
            try {
                val suggested = aiService.suggestMoreRules(bot)
                if (suggested.isEmpty()) {
                    _ruleSuggestState.value = RuleSuggestState(errorMessage = "No new rules suggested.")
                    return@launch
                }
                val merged = (bot.rules + suggested).take(40)
                repository.updateBotConfig(bot.copy(rules = merged))
                    .onSuccess {
                        _toastMessage.value = "Added ${suggested.size} AI auto-reply rules"
                        _ruleSuggestState.value = RuleSuggestState()
                    }
                    .onFailure { err ->
                        _ruleSuggestState.value = RuleSuggestState(
                            errorMessage = err.localizedMessage ?: "Failed to save suggested rules."
                        )
                    }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Rule suggestion timed out", e)
                _ruleSuggestState.value = RuleSuggestState(errorMessage = "AI timed out. Try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Rule suggestion failed", e)
                _ruleSuggestState.value = RuleSuggestState(
                    errorMessage = e.localizedMessage ?: "Could not suggest rules."
                )
            }
        }
    }

    fun clearRuleSuggestError() {
        _ruleSuggestState.update { it.copy(errorMessage = null) }
    }

    fun clearChat(bot: Bot) {
        viewModelScope.launch {
            repository.clearConversation(bot)
                .onSuccess { _toastMessage.value = "Chat reset to greeting" }
                .onFailure { err -> _toastMessage.value = err.localizedMessage ?: "Failed to clear chat." }
        }
    }

    fun deleteBot(botId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteBot(botId)
                .onSuccess {
                    if (_activeBotId.value == botId) _activeBotId.value = null
                    _toastMessage.value = "Bot deleted"
                    onDeleted()
                }
                .onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "Failed to delete bot."
                }
        }
    }

    fun sendMessage(bot: Bot, rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || _chatRuntime.value.isThinking) return

        val historySnapshot = (messagesState.value as? UiState.Success)?.data.orEmpty()

        viewModelScope.launch {
            _chatRuntime.value = ChatRuntimeState(isThinking = true, streamingReply = "")
            val userSaveResult = repository.appendMessage(
                botId = bot.id,
                sender = MessageSender.USER,
                text = text,
                source = MessageSource.USER_INPUT
            )
            if (userSaveResult.isFailure) {
                _chatRuntime.value = ChatRuntimeState(
                    errorMessage = userSaveResult.exceptionOrNull()?.localizedMessage
                        ?: "Could not send message."
                )
                return@launch
            }

            if (!bot.active) {
                _chatRuntime.value = ChatRuntimeState(
                    errorMessage = "This bot is paused. Turn it active to auto-reply."
                )
                return@launch
            }

            val mode = bot.resolvedMode

            // 1. Check keyword rules first for HYBRID & RULES_ONLY
            if (mode == BotMode.HYBRID || mode == BotMode.RULES_ONLY) {
                val match = BotEngine.matchRule(bot.rules, text)
                if (match != null) {
                    repository.appendMessage(
                        botId = bot.id,
                        sender = MessageSender.BOT,
                        text = match.rule.replyText,
                        source = MessageSource.RULE_MATCH,
                        matchedRuleName = "${match.rule.name} (\"${match.matchedKeyword}\")",
                        quickReplies = match.rule.quickReplies
                    )
                    _chatRuntime.value = ChatRuntimeState()
                    return@launch
                }
            }

            // 2. RULES_ONLY fallback
            if (mode == BotMode.RULES_ONLY) {
                val hints = bot.rules
                    .filter { it.enabled }
                    .mapNotNull { it.keywords.firstOrNull() }
                    .distinct()
                    .take(3)
                repository.appendMessage(
                    botId = bot.id,
                    sender = MessageSender.BOT,
                    text = bot.fallbackMessage.ifBlank { "No rule matched. Try one of these keywords:" },
                    source = MessageSource.FALLBACK,
                    quickReplies = hints
                )
                _chatRuntime.value = ChatRuntimeState()
                return@launch
            }

            // 3. HYBRID (no match) or AI_ONLY -> stream real Gemini reply via Firebase AI Logic
            try {
                val reply = aiService.streamBotReply(
                    bot = bot,
                    history = historySnapshot,
                    userMessage = text,
                    onDelta = { partial ->
                        _chatRuntime.value = ChatRuntimeState(
                            isThinking = true,
                            streamingReply = partial
                        )
                    }
                )
                if (reply.isNotBlank()) {
                    val saveReply = repository.appendMessage(
                        botId = bot.id,
                        sender = MessageSender.BOT,
                        text = reply,
                        source = MessageSource.AI_REPLY,
                        quickReplies = emptyList()
                    )
                    _chatRuntime.value = if (saveReply.isFailure) {
                        ChatRuntimeState(errorMessage = "Reply generated but could not be saved.")
                    } else {
                        ChatRuntimeState()
                    }
                } else {
                    _chatRuntime.value = ChatRuntimeState(errorMessage = "AI returned an empty reply.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat reply timed out", e)
                _chatRuntime.value = ChatRuntimeState(
                    errorMessage = "Reply timed out. Please try sending again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat AI reply failed", e)
                _chatRuntime.value = ChatRuntimeState(
                    errorMessage = e.localizedMessage ?: "AI reply failed. Check connection or switch to Rules Only."
                )
            }
        }
    }

    fun dismissChatError() {
        _chatRuntime.update { it.copy(errorMessage = null) }
    }
}
