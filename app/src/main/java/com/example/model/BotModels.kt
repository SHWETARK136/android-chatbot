package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class BotMode(val label: String, val subtitle: String) {
    HYBRID("Hybrid", "Rules first, then AI"),
    RULES_ONLY("Rules Only", "Exact keyword flows"),
    AI_ONLY("AI Persona", "Gemini replies to all");

    companion object {
        fun fromRaw(raw: String?): BotMode =
            entries.firstOrNull { it.name == raw } ?: HYBRID
    }
}

enum class BotTone(val label: String) {
    FRIENDLY("Friendly"),
    PROFESSIONAL("Professional"),
    PLAYFUL("Playful"),
    CONCISE("Concise");

    companion object {
        fun fromRaw(raw: String?): BotTone =
            entries.firstOrNull { it.name == raw } ?: FRIENDLY
    }
}

enum class MatchType(val label: String) {
    CONTAINS("Contains"),
    EXACT("Exact match"),
    STARTS_WITH("Starts with");

    companion object {
        fun fromRaw(raw: String?): MatchType =
            entries.firstOrNull { it.name == raw } ?: CONTAINS
    }
}

enum class MessageSender {
    USER,
    BOT;

    companion object {
        fun fromRaw(raw: String?): MessageSender =
            entries.firstOrNull { it.name == raw } ?: BOT
    }
}

enum class MessageSource(val label: String) {
    USER_INPUT("You"),
    RULE_MATCH("Rule"),
    AI_REPLY("AI Reply"),
    GREETING("Welcome"),
    FALLBACK("Fallback");

    companion object {
        fun fromRaw(raw: String?): MessageSource =
            entries.firstOrNull { it.name == raw } ?: AI_REPLY
    }
}

@Keep
@IgnoreExtraProperties
data class AutoReplyRule(
    val id: String = UUID.randomUUID().toString().take(8),
    val name: String = "",
    val keywords: List<String> = emptyList(),
    val matchType: String = MatchType.CONTAINS.name,
    val replyText: String = "",
    val quickReplies: List<String> = emptyList(),
    val enabled: Boolean = true,
    val priority: Int = 5
) {
    val resolvedMatchType: MatchType
        get() = MatchType.fromRaw(matchType)

    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "id" to id.ifBlank { UUID.randomUUID().toString().take(8) }.take(64),
        "name" to name.trim().take(80),
        "keywords" to keywords.map { it.trim() }.filter { it.isNotEmpty() }.take(12),
        "matchType" to resolvedMatchType.name,
        "replyText" to replyText.trim().take(1500),
        "quickReplies" to quickReplies.map { it.trim() }.filter { it.isNotEmpty() }.take(6),
        "enabled" to enabled,
        "priority" to priority.coerceIn(1, 10)
    )
}

@Keep
@IgnoreExtraProperties
data class Bot(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val avatarEmoji: String = "🤖",
    val colorHex: String = "#00A884",
    val greetingMessage: String = "",
    val fallbackMessage: String = "",
    val systemPrompt: String = "",
    val mode: String = BotMode.HYBRID.name,
    val tone: String = BotTone.FRIENDLY.name,
    val active: Boolean = true,
    val rules: List<AutoReplyRule> = emptyList(),
    val samplePrompts: List<String> = emptyList(),
    val lastMessageText: String = "",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    val messageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedMode: BotMode get() = BotMode.fromRaw(mode)
    val resolvedTone: BotTone get() = BotTone.fromRaw(tone)
    val enabledRuleCount: Int get() = rules.count { it.enabled }
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val botId: String = "",
    val sender: String = MessageSender.BOT.name,
    val text: String = "",
    val source: String = MessageSource.GREETING.name,
    val matchedRuleName: String? = null,
    val quickReplies: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val resolvedSender: MessageSender get() = MessageSender.fromRaw(sender)
    val resolvedSource: MessageSource get() = MessageSource.fromRaw(source)
}

data class RuleMatchResult(
    val rule: AutoReplyRule,
    val matchedKeyword: String
)

object BotEngine {
    private val NON_ALNUM_REGEX = Regex("\\s+")

    fun matchRule(rules: List<AutoReplyRule>, input: String): RuleMatchResult? {
        val normalizedInput = input.trim().lowercase().replace(NON_ALNUM_REGEX, " ")
        if (normalizedInput.isBlank()) return null

        val sorted = rules
            .filter { it.enabled && it.keywords.isNotEmpty() && it.replyText.isNotBlank() }
            .sortedByDescending { it.priority }

        for (rule in sorted) {
            for (rawKw in rule.keywords) {
                val kw = rawKw.trim().lowercase().replace(NON_ALNUM_REGEX, " ")
                if (kw.isBlank()) continue
                val matched = when (rule.resolvedMatchType) {
                    MatchType.EXACT -> normalizedInput == kw
                    MatchType.STARTS_WITH -> normalizedInput.startsWith(kw)
                    MatchType.CONTAINS -> normalizedInput.contains(kw)
                }
                if (matched) return RuleMatchResult(rule = rule, matchedKeyword = rawKw.trim())
            }
        }
        return null
    }
}

object BotExporter {
    fun toJson(bot: Bot): String {
        val rulesJson = JSONArray()
        bot.rules.forEach { rule ->
            rulesJson.put(
                JSONObject().apply {
                    put("name", rule.name)
                    put("matchType", rule.resolvedMatchType.name)
                    put("keywords", JSONArray(rule.keywords))
                    put("replyText", rule.replyText)
                    put("quickReplies", JSONArray(rule.quickReplies))
                    put("priority", rule.priority)
                    put("enabled", rule.enabled)
                }
            )
        }
        return JSONObject().apply {
            put("name", bot.name)
            put("description", bot.description)
            put("avatarEmoji", bot.avatarEmoji)
            put("colorHex", bot.colorHex)
            put("mode", bot.resolvedMode.name)
            put("tone", bot.resolvedTone.name)
            put("greetingMessage", bot.greetingMessage)
            put("fallbackMessage", bot.fallbackMessage)
            put("systemPrompt", bot.systemPrompt)
            put("samplePrompts", JSONArray(bot.samplePrompts))
            put("rules", rulesJson)
        }.toString(2)
    }

    fun toReadableScript(bot: Bot): String = buildString {
        appendLine("${bot.avatarEmoji} ${bot.name} (${bot.resolvedMode.label})")
        if (bot.description.isNotBlank()) appendLine(bot.description)
        appendLine()
        appendLine("Welcome: ${bot.greetingMessage}")
        appendLine()
        appendLine("Auto-Reply Flows (${bot.rules.size}):")
        bot.rules.forEachIndexed { idx, rule ->
            val status = if (rule.enabled) "ON" else "OFF"
            appendLine("${idx + 1}. [${status}] ${rule.name} — ${rule.resolvedMatchType.label}: ${rule.keywords.joinToString(", ")}")
            appendLine("   Reply: ${rule.replyText}")
            if (rule.quickReplies.isNotEmpty()) {
                appendLine("   Buttons: ${rule.quickReplies.joinToString(" | ")}")
            }
        }
    }
}

object BotPalette {
    val hexSwatches = listOf(
        "#00A884",
        "#075E54",
        "#128C7E",
        "#2563EB",
        "#7C3AED",
        "#D97706",
        "#DB2777",
        "#DC2626"
    )

    val emojis = listOf(
        "🤖", "🧁", "💇", "🛍️", "💪", "🏡", "🦷", "🍕",
        "☕", "🚗", "✈️", "📚", "🎧", "🐾", "💬", "⚡"
    )
}

object BotTemplates {
    val presets: List<Bot> = listOf(
        Bot(
            id = "tpl_bakery",
            name = "Sweet Crumb Bakery",
            description = "Takes cake orders, shares daily menu, delivery zones, and custom quotes.",
            avatarEmoji = "🧁",
            colorHex = "#D97706",
            greetingMessage = "Hey there! Welcome to Sweet Crumb Bakery 🧁 Tap a button below or ask about our menu, hours, or custom cakes!",
            fallbackMessage = "I didn't quite catch that. Try asking about 'menu', 'hours', 'delivery', or 'custom cake'.",
            systemPrompt = "You are the warm, cheerful WhatsApp assistant for Sweet Crumb Bakery. Help customers choose cakes, estimate pickup times, and suggest pairing notes. Keep replies concise and messenger-friendly.",
            mode = BotMode.HYBRID.name,
            tone = BotTone.FRIENDLY.name,
            samplePrompts = listOf("Show me the menu", "When are you open?", "Custom birthday cake"),
            rules = listOf(
                AutoReplyRule(
                    id = "b1", name = "Daily Menu",
                    keywords = listOf("menu", "price", "cakes", "flavors"),
                    matchType = MatchType.CONTAINS.name,
                    replyText = "Today's fresh bakes:\n• Chocolate Truffle Cake — \$38\n• Strawberry Cream — \$42\n• Lemon Curd Tart — \$26\n• Box of 6 Cupcakes — \$18",
                    quickReplies = listOf("Order Now", "Delivery Info", "Custom Cake"),
                    priority = 9
                ),
                AutoReplyRule(
                    id = "b2", name = "Opening Hours",
                    keywords = listOf("hours", "open", "timing", "close"),
                    matchType = MatchType.CONTAINS.name,
                    replyText = "We're open Tue–Sun from 8:00 AM to 7:30 PM! Closed Mondays for fresh prep.",
                    quickReplies = listOf("Menu", "Location"),
                    priority = 8
                ),
                AutoReplyRule(
                    id = "b3", name = "Delivery Info",
                    keywords = listOf("delivery", "deliver", "shipping", "fee"),
                    matchType = MatchType.CONTAINS.name,
                    replyText = "Same-day delivery within 8 km (\$5 flat fee, free over \$50). Order before 2 PM for evening drop-off!",
                    quickReplies = listOf("Order Now", "Opening Hours"),
                    priority = 8
                ),
                AutoReplyRule(
                    id = "b4", name = "Custom Cakes",
                    keywords = listOf("custom", "birthday", "wedding", "order"),
                    matchType = MatchType.CONTAINS.name,
                    replyText = "We'd love to bake it! Share:\n1. Event date\n2. Guest count\n3. Flavor & theme\nWe need 48 hours notice for custom designs.",
                    quickReplies = listOf("Chocolate", "Vanilla Berry", "Delivery Info"),
                    priority = 7
                )
            )
        ),
        Bot(
            id = "tpl_salon",
            name = "Glow Studio Booking",
            description = "Automates salon service pricing, appointment booking, and stylist availability.",
            avatarEmoji = "💇",
            colorHex = "#DB2777",
            greetingMessage = "Hi gorgeous! Welcome to Glow Studio ✨ Ready to book a haircut, color, or spa session?",
            fallbackMessage = "Please reply with 'services', 'book', 'cancel', or 'address'.",
            systemPrompt = "You are a polished salon concierge for Glow Studio. Answer styling questions, suggest treatments, and guide guests to book an appointment smoothly in short WhatsApp-style replies.",
            mode = BotMode.HYBRID.name,
            tone = BotTone.FRIENDLY.name,
            samplePrompts = listOf("Haircut prices", "Book for Saturday", "Cancel booking"),
            rules = listOf(
                AutoReplyRule(
                    id = "s1", name = "Service Menu",
                    keywords = listOf("services", "price", "prices", "haircut", "color"),
                    matchType = MatchType.CONTAINS.name,
                    replyText = "Popular services:\n• Precision Haircut & Style — \$55\n• Balayage / Color — \$140+\n• Express Blowout — \$35\n• Hydration Spa Treatment — \$45",
                    quickReplies = listOf("Book Slot", "Location", "Cancellation"),
                    priority = 9
                ),
                AutoReplyRule(
                    id = "s2", name = "Book Appointment",
                    keywords = listOf("book", "appointment", "slot", "saturday", "reserve"),
                    matchType = MatchType.CONTAINS.name,
                    replyText = "To lock in your chair, tell us your preferred day, time window (Morning/Afternoon), and stylist if you have a favorite!",
                    quickReplies = listOf("Morning", "Afternoon", "Service Menu"),
                    priority = 8
                ),
                AutoReplyRule(
                    id = "s3", name = "Cancellation Policy",
                    keywords = listOf("cancel", "reschedule", "refund"),
                    matchType = MatchType.CONTAINS.name,
                    replyText = "Free rescheduling or cancellation up to 24 hours before your appointment. Just drop us your name and booking time.",
                    quickReplies = listOf("Book Slot", "Service Menu"),
                    priority = 7
                )
            )
        ),
        Bot(
            id = "tpl_shop",
            name = "SwiftCart Support",
            description = "Handles order tracking, returns, warranty claims, and promo codes 24/7.",
            avatarEmoji = "🛍️",
            colorHex = "#2563EB",
            greetingMessage = "Hello! I'm SwiftCart's instant support bot 🛍️ Need help tracking an order, starting a return, or grabbing a promo code?",
            fallbackMessage = "I can help with: track order, returns, promo, or shipping.",
            systemPrompt = "You are a crisp, empathetic e-commerce support specialist for SwiftCart. Resolve customer questions quickly and clearly with step-by-step next actions.",
            mode = BotMode.HYBRID.name,
            tone = BotTone.PROFESSIONAL.name,
            samplePrompts = listOf("Track my order", "Return policy", "Any promo codes?"),
            rules = listOf(
                AutoReplyRule(
                    id = "e1", name = "Track Order",
                    keywords = listOf("track", "where is", "order status", "shipment"),
                    matchType = MatchType.CONTAINS.name,
                    replyText = "Drop your 6-digit order number (e.g. #SC4821) and we'll pull your live courier scan right away!",
                    quickReplies = listOf("Return Policy", "Shipping Time"),
                    priority = 10
                ),
                AutoReplyRule(
                    id = "e2", name = "Return Policy",
                    keywords = listOf("return", "refund", "exchange", "damaged"),
                    matchType = MatchType.CONTAINS.name,
                    replyText = "Returns are easy within 30 days of delivery! Keep items unworn with tags, and refunds process in 3–5 business days.",
                    quickReplies = listOf("Track Order", "Promo Code"),
                    priority = 9
                ),
                AutoReplyRule(
                    id = "e3", name = "Promo Code",
                    keywords = listOf("promo", "discount", "coupon", "code"),
                    matchType = MatchType.CONTAINS.name,
                    replyText = "Use code WELCOME10 at checkout for 10% off your first order over \$40 🎉",
                    quickReplies = listOf("Shipping Time", "Track Order"),
                    priority = 8
                )
            )
        ),
        Bot(
            id = "tpl_gym",
            name = "PulseFit Coach",
            description = "Answers membership tiers, class timetables, personal training, and trial passes.",
            avatarEmoji = "💪",
            colorHex = "#00A884",
            greetingMessage = "Let's get moving! 💪 Welcome to PulseFit. Ask about memberships, class schedules, or grab a free 3-day pass!",
            fallbackMessage = "Try typing 'membership', 'classes', 'trial', or 'trainer'.",
            systemPrompt = "You are an encouraging fitness club concierge for PulseFit. Help members pick classes, explain membership benefits, and motivate beginners concisely.",
            mode = BotMode.HYBRID.name,
            tone = BotTone.PLAYFUL.name,
            samplePrompts = listOf("Membership prices", "Free trial pass", "HIIT class times"),
            rules = listOf(
                AutoReplyRule(
                    id = "g1", name = "Memberships",
                    keywords = listOf("membership", "plan", "price", "cost", "join"),
                    matchType = MatchType.CONTAINS.name,
                    replyText = "Flexible monthly plans (no lock-in):\n• Basic Gym — \$29/mo\n• Studio All-Access — \$49/mo\n• Pro + Recovery Lounge — \$79/mo",
                    quickReplies = listOf("Free Trial", "Class Schedule"),
                    priority = 9
                ),
                AutoReplyRule(
                    id = "g2", name = "Free Trial Pass",
                    keywords = listOf("trial", "free", "pass", "guest"),
                    matchType = MatchType.CONTAINS.name,
                    replyText = "Awesome! Your 3-day VIP pass includes full floor access plus 1 group class. Show this chat at the front desk to activate.",
                    quickReplies = listOf("Class Schedule", "Memberships"),
                    priority = 9
                ),
                AutoReplyRule(
                    id = "g3", name = "Class Schedule",
                    keywords = listOf("class", "classes", "hiit", "yoga", "schedule"),
                    matchType = MatchType.CONTAINS.name,
                    replyText = "Daily favorites:\n• 6:30 AM — Sunrise HIIT\n• 12:15 PM — Power Flow Yoga\n• 6:00 PM — Spin Burn\n• 7:15 PM — Strength Lab",
                    quickReplies = listOf("Free Trial", "Memberships"),
                    priority = 8
                )
            )
        ),
        Bot(
            id = "tpl_clinic",
            name = "BrightSmile Reception",
            description = "Quick dental booking, insurance FAQ, emergency triage, and clinic directions.",
            avatarEmoji = "🦷",
            colorHex = "#128C7E",
            greetingMessage = "Welcome to BrightSmile Dental 🦷 I can help you book a checkup, check insurance coverage, or handle urgent tooth pain.",
            fallbackMessage = "Please reply with 'appointment', 'insurance', 'emergency', or 'hours'.",
            systemPrompt = "You are a calm, reassuring dental clinic receptionist for BrightSmile Dental. Never diagnose conditions; guide patients clearly to book an exam or seek urgent care.",
            mode = BotMode.HYBRID.name,
            tone = BotTone.PROFESSIONAL.name,
            samplePrompts = listOf("Book a cleaning", "Do you take insurance?", "Emergency toothache"),
            rules = listOf(
                AutoReplyRule(
                    id = "c1", name = "Emergency Care",
                    keywords = listOf("emergency", "pain", "swelling", "toothache", "broken"),
                    matchType = MatchType.CONTAINS.name,
                    replyText = "We hold same-day emergency slots every morning. Reply with your phone number for a callback, or seek urgent care if you have fever or difficulty swallowing.",
                    quickReplies = listOf("Clinic Hours", "Insurance"),
                    priority = 10
                ),
                AutoReplyRule(
                    id = "c2", name = "Insurance Info",
                    keywords = listOf("insurance", "plan", "coverage", "delta", "cigna"),
                    matchType = MatchType.CONTAINS.name,
                    replyText = "We accept most major PPO plans including Delta, Cigna, MetLife, and Aetna. No insurance? Ask about our \$199/yr Wellness Plan!",
                    quickReplies = listOf("Book Checkup", "Clinic Hours"),
                    priority = 8
                ),
                AutoReplyRule(
                    id = "c3", name = "Book Checkup",
                    keywords = listOf("appointment", "book", "cleaning", "checkup"),
                    matchType = MatchType.CONTAINS.name,
                    replyText = "Our next routine cleaning openings are Tuesday 10:30 AM and Thursday 3:00 PM. Which works better for you?",
                    quickReplies = listOf("Tue 10:30 AM", "Thu 3:00 PM"),
                    priority = 8
                )
            )
        ),
        Bot(
            id = "tpl_realestate",
            name = "Keystone Realty Bot",
            description = "Qualifies buyers & renters, shares open houses, and books property viewings.",
            avatarEmoji = "🏡",
            colorHex = "#7C3AED",
            greetingMessage = "Hi! I'm your Keystone Realty guide 🏡 Looking to buy, rent, or tour an open house this weekend?",
            fallbackMessage = "Reply with 'buy', 'rent', 'tour', or 'sell' to get started.",
            systemPrompt = "You are a sharp, helpful real estate assistant for Keystone Realty. Qualify property interest (beds, budget, area) naturally in brief chat messages.",
            mode = BotMode.HYBRID.name,
            tone = BotTone.CONCISE.name,
            samplePrompts = listOf("2-bed rentals", "Weekend open houses", "Book a viewing"),
            rules = listOf(
                AutoReplyRule(
                    id = "r1", name = "Rentals Search",
                    keywords = listOf("rent", "rental", "lease", "apartment"),
                    matchType = MatchType.CONTAINS.name,
                    replyText = "Awesome! What's your ideal neighborhood, bedroom count, and monthly budget? We'll send 3 matching listings right over.",
                    quickReplies = listOf("1 Bed", "2 Beds", "Book Tour"),
                    priority = 9
                ),
                AutoReplyRule(
                    id = "r2", name = "Open Houses",
                    keywords = listOf("open house", "weekend", "tour", "viewing"),
                    matchType = MatchType.CONTAINS.name,
                    replyText = "This weekend's open houses run Sat & Sun from 1:00–4:00 PM. Tell us which listing caught your eye to RSVP!",
                    quickReplies = listOf("Rentals", "Buy a Home"),
                    priority = 8
                )
            )
        )
    )
}
