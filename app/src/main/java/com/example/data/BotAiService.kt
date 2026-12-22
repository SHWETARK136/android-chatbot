package com.example.data

import android.util.Log
import com.example.model.AutoReplyRule
import com.example.model.Bot
import com.example.model.BotMode
import com.example.model.BotPalette
import com.example.model.BotTone
import com.example.model.ChatMessage
import com.example.model.MatchType
import com.example.model.MessageSender
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private const val TAG = "BotAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class BotAiService {

    private val ruleSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Short rule title like Menu & Pricing"),
            "keywords" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 lowercase single-word or short-phrase trigger keywords"
            ),
            "matchType" to Schema.enumeration(
                values = listOf("CONTAINS", "EXACT", "STARTS_WITH"),
                description = "Matching strategy for triggers"
            ),
            "replyText" to Schema.string(description = "Warm, WhatsApp-friendly reply text (under 320 chars)"),
            "quickReplies" to Schema.array(
                items = Schema.string(),
                description = "2 to 3 short interactive button labels (max 20 chars each)"
            ),
            "priority" to Schema.integer(description = "Priority from 1 (low) to 10 (highest)")
        )
    )

    private val botBlueprintSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Catchy chatbot name (2-4 words)"),
            "description" to Schema.string(description = "Concise one-line description under 120 chars"),
            "avatarEmoji" to Schema.string(description = "Single emoji representing the business or bot"),
            "colorHex" to Schema.enumeration(
                values = BotPalette.hexSwatches,
                description = "Accent hex color"
            ),
            "greetingMessage" to Schema.string(description = "Friendly WhatsApp-style opening greeting"),
            "fallbackMessage" to Schema.string(description = "Helpful message when no rule matches"),
            "systemPrompt" to Schema.string(description = "Concise AI persona instructions with business facts"),
            "samplePrompts" to Schema.array(
                items = Schema.string(),
                description = "3 realistic user test messages to tap in the simulator"
            ),
            "rules" to Schema.array(
                items = ruleSchema,
                description = "5 to 7 practical auto-reply rules covering common intents"
            )
        )
    )

    private val suggestRulesSchema = Schema.obj(
        properties = mapOf(
            "rules" to Schema.array(
                items = ruleSchema,
                description = "3 new auto-reply rules that do not duplicate existing rules"
            )
        )
    )

    private fun buildJsonConfig(schema: Schema, level: ThinkingLevel, maxTokens: Int) =
        generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }

    private val primaryBuilderModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = buildJsonConfig(botBlueprintSchema, ThinkingLevel.LOW, 8192)
        )
    }

    private val fallbackBuilderModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = buildJsonConfig(botBlueprintSchema, ThinkingLevel.MINIMAL, 8192)
        )
    }

    private val primaryRulesModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = buildJsonConfig(suggestRulesSchema, ThinkingLevel.LOW, 4096)
        )
    }

    private val fallbackRulesModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = buildJsonConfig(suggestRulesSchema, ThinkingLevel.MINIMAL, 4096)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun autoBuildBot(
        idea: String,
        tone: BotTone,
        mode: BotMode,
        onProgressCharCount: (Int) -> Unit = {}
    ): Bot {
        val prompt = """
            You are an expert WhatsApp Business chatbot architect.
            Design a complete, ready-to-launch DIY chatbot based on this user request:
            "$idea"

            Requirements:
            - Tone: ${tone.label}
            - Reply Engine Mode: ${mode.label} (${mode.subtitle})
            - Write crisp, natural WhatsApp-style messages (short paragraphs, light emoji use).
            - Create 5 to 7 distinct, genuinely useful keyword auto-reply rules covering greetings, core offering/pricing, booking/orders, hours/location, or support/FAQ relevant to the user's request.
            - Include 2 to 3 short tappable quickReplies on each rule (like WhatsApp interactive buttons).
            - Include 3 realistic samplePrompts users can tap to test the bot right away.
        """.trimIndent()

        val rawJson = runWithFallback(primaryBuilderModel, fallbackBuilderModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onProgressCharCount(buffer.length)
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("AI returned an empty chatbot blueprint. Please try again.")
        }

        val json = JSONObject(rawJson)
        val rules = parseRulesArray(json.optJSONArray("rules"))
        val samplePrompts = parseStringList(json.optJSONArray("samplePrompts")).take(6)

        return Bot(
            name = json.optString("name", "Custom Assistant").trim().take(80),
            description = json.optString("description", idea.trim()).trim().take(300),
            avatarEmoji = json.optString("avatarEmoji", "🤖").trim().ifBlank { "🤖" }.take(16),
            colorHex = json.optString("colorHex", "#00A884")
                .takeIf { it.matches(Regex("^#[0-9A-Fa-f]{6}$")) } ?: "#00A884",
            greetingMessage = json.optString("greetingMessage", "Hi! How can I help you today?").trim().take(1000),
            fallbackMessage = json.optString(
                "fallbackMessage",
                "Sorry, I didn't catch that. Try one of the quick options!"
            ).trim().take(1000),
            systemPrompt = json.optString("systemPrompt", "You are a helpful WhatsApp assistant.").trim().take(2500),
            mode = mode.name,
            tone = tone.name,
            active = true,
            rules = rules.take(40),
            samplePrompts = samplePrompts
        )
    }

    suspend fun suggestMoreRules(bot: Bot): List<AutoReplyRule> {
        val existingRuleSummary = if (bot.rules.isEmpty()) {
            "None yet."
        } else {
            bot.rules.joinToString("\n") { "- ${it.name}: [${it.keywords.joinToString(", ")}]" }
        }

        val prompt = """
            You are optimizing a WhatsApp-style chatbot.
            Bot Name: ${bot.name}
            Description: ${bot.description}
            Tone: ${bot.resolvedTone.label}
            Existing rules (DO NOT duplicate these topics or keywords):
            $existingRuleSummary

            Generate 3 fresh, high-value auto-reply rules that fill missing customer intents.
        """.trimIndent()

        val rawJson = runWithFallback(primaryRulesModel, fallbackRulesModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("AI returned no suggested rules. Please try again.")
        }

        return parseRulesArray(JSONObject(rawJson).optJSONArray("rules")).take(5)
    }

    suspend fun streamBotReply(
        bot: Bot,
        history: List<ChatMessage>,
        userMessage: String,
        onDelta: (String) -> Unit
    ): String {
        val knowledgeBase = if (bot.rules.isEmpty()) {
            "No custom keyword rules configured yet."
        } else {
            bot.rules.filter { it.enabled }.joinToString("\n") { rule ->
                "- ${rule.name} (keywords: ${rule.keywords.joinToString(", ")}): ${rule.replyText}"
            }
        }

        val systemInstructionText = """
            You are "${bot.name}", a WhatsApp chatbot.
            Description: ${bot.description}
            Tone: ${bot.resolvedTone.label}
            Persona instructions: ${bot.systemPrompt}

            Business facts & configured auto-replies:
            $knowledgeBase

            Formatting rules:
            - Respond like a real, helpful WhatsApp message: concise, friendly, scannable (under 110 words).
            - Avoid markdown tables or long walls of text.
            - Stay strictly in character as ${bot.name}.
        """.trimIndent()

        val chatHistory = history.takeLast(14).map { msg ->
            val role = if (msg.resolvedSender == MessageSender.USER) "user" else "model"
            content(role) { text(msg.text) }
        }

        fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
            Firebase.ai.generativeModel(
                modelName = modelName,
                systemInstruction = content { text(systemInstructionText) },
                generationConfig = generationConfig {
                    maxOutputTokens = 1024
                    thinkingConfig = thinkingConfig {
                        thinkingLevel = level
                    }
                }
            )

        val primary = createChatModel(PRIMARY_MODEL, ThinkingLevel.LOW)
        val fallback = createChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)

        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = chatHistory)
            val accumulated = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onDelta(accumulated.toString())
                }
            }
            accumulated.toString().trim()
        }
    }

    // --- Google AI Support for Person-to-Person Messaging ---

    private val smartRepliesSchema = Schema.obj(
        properties = mapOf(
            "replies" to Schema.array(
                items = Schema.string(),
                description = "Exactly 3 short natural WhatsApp-style quick reply options (under 8 words each)"
            )
        )
    )

    private val smartRepliesModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = buildJsonConfig(smartRepliesSchema, ThinkingLevel.MINIMAL, 1024)
        )
    }

    suspend fun generateSmartReplies(
        otherPersonName: String,
        recentMessages: List<com.example.model.DirectMessage>,
        myUid: String
    ): List<String> {
        if (recentMessages.isEmpty()) {
            return listOf("Hey! How's it going?", "Got a quick minute?", "Check out my new bot!")
        }
        val transcript = recentMessages.takeLast(8).joinToString("\n") { msg ->
            val speaker = if (msg.senderId == myUid) "Me" else otherPersonName
            "$speaker: ${msg.text.take(200)}"
        }
        val prompt = """
            Based on this WhatsApp-style chat, suggest 3 short, natural, helpful quick replies I could send next.
            Keep each under 8 words. Avoid quotation marks.
            Conversation:
            $transcript
        """.trimIndent()

        val rawJson = withTimeout(PRIMARY_TIMEOUT_MS) {
            val buffer = StringBuilder()
            smartRepliesModel.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (rawJson.isBlank()) return emptyList()
        return parseStringList(JSONObject(rawJson).optJSONArray("replies")).take(3)
    }

    suspend fun assistMessageDraft(
        action: com.example.model.AiAssistAction,
        currentDraft: String,
        recentMessages: List<com.example.model.DirectMessage>,
        myUid: String,
        otherPersonName: String
    ): String {
        val transcript = recentMessages.takeLast(6).joinToString("\n") { msg ->
            val speaker = if (msg.senderId == myUid) "Me" else otherPersonName
            "$speaker: ${msg.text.take(180)}"
        }
        val instruction = when (action) {
            com.example.model.AiAssistAction.DRAFT ->
                "Draft one natural, ready-to-send reply to the conversation below. If the user gave rough notes, polish them into a clean message."
            com.example.model.AiAssistAction.FRIENDLY ->
                "Rewrite the draft message to sound warm, friendly, and natural like a great WhatsApp message."
            com.example.model.AiAssistAction.PROFESSIONAL ->
                "Rewrite the draft message to sound polished, polite, and professional while staying concise."
            com.example.model.AiAssistAction.SHORT ->
                "Shorten the draft message so it is super crisp and quick to read on mobile."
            com.example.model.AiAssistAction.TRANSLATE_ES ->
                "Translate the draft message cleanly into natural Spanish."
            com.example.model.AiAssistAction.TRANSLATE_HI ->
                "Translate the draft message cleanly into natural Hindi (Devanagari script)."
        }

        val prompt = """
            $instruction
            Output ONLY the final message text with no quotes or preamble.

            Draft / notes: ${currentDraft.ifBlank { "(none — reply based on recent chat)" }}
            Recent chat context:
            $transcript
        """.trimIndent()

        fun model(name: String, level: ThinkingLevel) = Firebase.ai.generativeModel(
            modelName = name,
            generationConfig = generationConfig {
                maxOutputTokens = 512
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

        return runWithFallback(
            primary = model(PRIMARY_MODEL, ThinkingLevel.LOW),
            fallback = model(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
        ) { m ->
            val buffer = StringBuilder()
            m.generateContentStream(prompt).collect { chunk ->
                chunk.text?.let { buffer.append(it) }
            }
            buffer.toString().trim()
        }
    }

    suspend fun summarizeConversation(
        otherPersonName: String,
        messages: List<com.example.model.DirectMessage>,
        myUid: String
    ): String {
        if (messages.isEmpty()) return "No messages to summarize yet."
        val transcript = messages.takeLast(25).joinToString("\n") { msg ->
            val speaker = if (msg.senderId == myUid) "Me" else otherPersonName
            "$speaker: ${msg.text.take(250)}"
        }
        val prompt = """
            Summarize this WhatsApp conversation in 3 short bullet points covering key topics, decisions, or next steps.
            Conversation:
            $transcript
        """.trimIndent()

        fun model(name: String, level: ThinkingLevel) = Firebase.ai.generativeModel(
            modelName = name,
            generationConfig = generationConfig {
                maxOutputTokens = 768
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

        return runWithFallback(
            primary = model(PRIMARY_MODEL, ThinkingLevel.LOW),
            fallback = model(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
        ) { m ->
            val buffer = StringBuilder()
            m.generateContentStream(prompt).collect { chunk ->
                chunk.text?.let { buffer.append(it) }
            }
            buffer.toString().trim()
        }
    }

    suspend fun streamAiSupportReply(
        history: List<com.example.model.AiSupportMessage>,
        userMessage: String,
        userBotNames: List<String>,
        onDelta: (String) -> Unit
    ): String {
        val botContext = if (userBotNames.isEmpty()) {
            "The user hasn't created any chatbots yet."
        } else {
            "The user's saved chatbots: ${userBotNames.joinToString(", ")}."
        }
        val systemText = """
            You are Google AI Support inside BotCraft, a WhatsApp-style messaging and DIY chatbot builder app.
            Help users with:
            - Drafting, polishing, translating, or replying to WhatsApp/direct messages
            - Designing chatbot auto-reply flows, trigger keywords, and quick-reply button scripts
            - Answering everyday questions concisely like a super smart messaging assistant
            $botContext
            Keep replies crisp, friendly, and easy to read in a chat bubble (usually under 130 words unless asked for more).
        """.trimIndent()

        val chatHistory = history.takeLast(14).map { msg ->
            val role = if (msg.resolvedSender == com.example.model.AiSupportSender.USER) "user" else "model"
            content(role) { text(msg.text) }
        }

        fun supportModel(name: String, level: ThinkingLevel) = Firebase.ai.generativeModel(
            modelName = name,
            systemInstruction = content { text(systemText) },
            generationConfig = generationConfig {
                maxOutputTokens = 1280
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        )

        return runWithFallback(
            primary = supportModel(PRIMARY_MODEL, ThinkingLevel.LOW),
            fallback = supportModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
        ) { model ->
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onDelta(buffer.toString())
                }
            }
            buffer.toString().trim()
        }
    }

    private fun parseRulesArray(array: JSONArray?): List<AutoReplyRule> {
        if (array == null) return emptyList()
        val list = mutableListOf<AutoReplyRule>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val name = obj.optString("name", "").trim()
            val reply = obj.optString("replyText", "").trim()
            val keywords = parseStringList(obj.optJSONArray("keywords"))
            if (name.isBlank() || reply.isBlank() || keywords.isEmpty()) continue
            list.add(
                AutoReplyRule(
                    id = "r_${UUID.randomUUID().toString().take(8)}",
                    name = name.take(80),
                    keywords = keywords.take(10),
                    matchType = MatchType.fromRaw(obj.optString("matchType", "CONTAINS")).name,
                    replyText = reply.take(1500),
                    quickReplies = parseStringList(obj.optJSONArray("quickReplies")).take(3),
                    enabled = true,
                    priority = obj.optInt("priority", 6).coerceIn(1, 10)
                )
            )
        }
        return list
    }

    private fun parseStringList(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.optString(i, "").trim()
                if (item.isNotEmpty()) add(item)
            }
        }
    }
}
