package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AutoReplyRule
import com.example.model.Bot
import com.example.model.BotMode
import com.example.model.BotPalette
import com.example.model.BotTone
import com.example.model.MatchType
import com.example.ui.RuleSuggestState
import com.example.ui.components.BotAvatar
import com.example.ui.components.ExportBotSheet
import com.example.ui.theme.LocalBotCraftColors
import com.example.ui.theme.MonoFontFamily
import java.util.UUID

@Composable
fun BotEditorScreen(
    bot: Bot?,
    ruleSuggestState: RuleSuggestState,
    toastMessage: String?,
    onConsumeToast: () -> Unit,
    onBack: () -> Unit,
    onUpdateBot: (Bot) -> Unit,
    onSaveRule: (AutoReplyRule) -> Unit,
    onToggleRule: (String) -> Unit,
    onDeleteRule: (String) -> Unit,
    onSuggestMoreRules: () -> Unit,
    onClearSuggestError: () -> Unit
) {
    val botColors = LocalBotCraftColors.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var editingRule by remember { mutableStateOf<AutoReplyRule?>(null) }
    var showRuleSheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(toastMessage) {
        if (!toastMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(toastMessage)
            onConsumeToast()
        }
    }

    LaunchedEffect(ruleSuggestState.errorMessage) {
        val err = ruleSuggestState.errorMessage
        if (!err.isNullOrBlank()) {
            snackbarHostState.showSnackbar(err)
            onClearSuggestError()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Surface(
                color = botColors.headerContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(62.dp)
                            .padding(end = 6.dp)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("editor_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = botColors.headerContent
                            )
                        }
                        if (bot != null) {
                            BotAvatar(emoji = bot.avatarEmoji, colorHex = bot.colorHex, size = 36.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = bot?.name ?: "Flow Builder",
                                style = MaterialTheme.typography.titleMedium,
                                color = botColors.headerContent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Flow & AI Brain Editor",
                                style = MaterialTheme.typography.labelSmall,
                                color = botColors.headerContent.copy(alpha = 0.8f)
                            )
                        }
                        if (bot != null) {
                            IconButton(
                                onClick = { showExportSheet = true },
                                modifier = Modifier.testTag("editor_export_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = "Export bot config",
                                    tint = botColors.headerContent
                                )
                            }
                        }
                    }

                    TabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = botColors.headerContainer,
                        contentColor = botColors.headerContent
                    ) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text("Flows (${bot?.rules?.size ?: 0})") },
                            modifier = Modifier.testTag("editor_tab_flows")
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = { Text("Brain & Profile") },
                            modifier = Modifier.testTag("editor_tab_brain")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            if (bot == null) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    CircularProgressIndicator()
                }
            } else {
                when (selectedTab) {
                    0 -> FlowsTabContent(
                        bot = bot,
                        isSuggesting = ruleSuggestState.isSuggesting,
                        onAddRule = {
                            editingRule = null
                            showRuleSheet = true
                        },
                        onEditRule = { rule ->
                            editingRule = rule
                            showRuleSheet = true
                        },
                        onToggleRule = onToggleRule,
                        onDeleteRule = onDeleteRule,
                        onSuggestMoreRules = onSuggestMoreRules
                    )

                    1 -> BrainProfileTabContent(
                        bot = bot,
                        onSave = onUpdateBot
                    )
                }
            }
        }
    }

    if (showRuleSheet && bot != null) {
        RuleEditorSheet(
            initialRule = editingRule,
            onSave = { savedRule ->
                showRuleSheet = false
                onSaveRule(savedRule)
            },
            onDismiss = { showRuleSheet = false }
        )
    }

    if (showExportSheet && bot != null) {
        ExportBotSheet(
            bot = bot,
            onCopied = {},
            onDismiss = { showExportSheet = false }
        )
    }
}

@Composable
private fun FlowsTabContent(
    bot: Bot,
    isSuggesting: Boolean,
    onAddRule: () -> Unit,
    onEditRule: (AutoReplyRule) -> Unit,
    onToggleRule: (String) -> Unit,
    onDeleteRule: (String) -> Unit,
    onSuggestMoreRules: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Action buttons row
        item(key = "flow_actions") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onAddRule,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("add_rule_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.add_rule))
                }
                OutlinedButton(
                    onClick = onSuggestMoreRules,
                    enabled = !isSuggesting,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.15f)
                        .height(48.dp)
                        .testTag("ai_suggest_rules_button")
                ) {
                    if (isSuggesting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Thinking…")
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("AI Suggest")
                    }
                }
            }
        }

        // Start Node (Welcome Message)
        item(key = "start_node") {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "START • WELCOME MESSAGE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = bot.greetingMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                FlowConnectorArrow()
            }
        }

        if (bot.rules.isEmpty()) {
            item(key = "empty_rules") {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Text("No keyword auto-replies yet", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Tap Add Rule or let AI Suggest smart triggers tailored to ${bot.name}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(bot.rules, key = { it.id }) { rule ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    RuleFlowNodeCard(
                        rule = rule,
                        onEdit = { onEditRule(rule) },
                        onToggle = { onToggleRule(rule.id) },
                        onDelete = { onDeleteRule(rule.id) }
                    )
                    FlowConnectorArrow()
                }
            }
        }

        // End/Fallback Node
        item(key = "fallback_node") {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = if (bot.resolvedMode == BotMode.RULES_ONLY) {
                            "WHEN NO KEYWORD MATCHES • FALLBACK"
                        } else {
                            "WHEN NO KEYWORD MATCHES • GEMINI AI HANDOFF"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (bot.resolvedMode == BotMode.RULES_ONLY) {
                            bot.fallbackMessage
                        } else {
                            "Replies dynamically using your AI Persona & all active rules as knowledge."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun FlowConnectorArrow() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(vertical = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .width(2.dp)
                .height(10.dp)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
        )
        Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun RuleFlowNodeCard(
    rule: AutoReplyRule,
    onEdit: () -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val botColors = LocalBotCraftColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (rule.enabled) MaterialTheme.colorScheme.outlineVariant else Color.Transparent,
                shape = RoundedCornerShape(18.dp)
            )
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onEdit)
            .testTag("rule_card_${rule.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = botColors.ruleBadgeBg,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = botColors.ruleBadgeFg,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "P${rule.priority}",
                            style = MaterialTheme.typography.labelSmall,
                            color = botColors.ruleBadgeFg,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = rule.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = rule.enabled,
                    onCheckedChange = { onToggle() }
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "IF ${rule.resolvedMatchType.label.uppercase()}:",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                rule.keywords.forEach { kw ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = kw,
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                color = botColors.outgoingBubble.copy(alpha = if (botColors.isDark) 0.55f else 0.65f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = rule.replyText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = botColors.onOutgoingBubble,
                    modifier = Modifier.padding(10.dp)
                )
            }

            if (rule.quickReplies.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    rule.quickReplies.forEach { btn ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.border(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                RoundedCornerShape(999.dp)
                            )
                        ) {
                            Text(
                                text = btn,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit rule", modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = "Delete rule",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BrainProfileTabContent(
    bot: Bot,
    onSave: (Bot) -> Unit
) {
    var name by remember(bot.id) { mutableStateOf(bot.name) }
    var description by remember(bot.id) { mutableStateOf(bot.description) }
    var avatarEmoji by remember(bot.id) { mutableStateOf(bot.avatarEmoji) }
    var colorHex by remember(bot.id) { mutableStateOf(bot.colorHex) }
    var greeting by remember(bot.id) { mutableStateOf(bot.greetingMessage) }
    var fallback by remember(bot.id) { mutableStateOf(bot.fallbackMessage) }
    var systemPrompt by remember(bot.id) { mutableStateOf(bot.systemPrompt) }
    var mode by remember(bot.id) { mutableStateOf(bot.resolvedMode) }
    var tone by remember(bot.id) { mutableStateOf(bot.resolvedTone) }
    var active by remember(bot.id) { mutableStateOf(bot.active) }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .imePadding()
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(14.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Bot Auto-Replies Active", style = MaterialTheme.typography.titleSmall)
                    Text(
                        if (active) "Responding automatically in chat" else "Paused — no automatic replies",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = active, onCheckedChange = { active = it })
            }
        }

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Bot name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Short description") },
            maxLines = 2,
            modifier = Modifier.fillMaxWidth()
        )

        Text("Avatar & Color", style = MaterialTheme.typography.labelLarge)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            BotPalette.emojis.forEach { e ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (avatarEmoji == e) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .clickable { avatarEmoji = e }
                ) {
                    Text(e, fontSize = 22.sp)
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            BotPalette.hexSwatches.forEach { hex ->
                val parsed = try {
                    Color(android.graphics.Color.parseColor(hex))
                } catch (_: Exception) {
                    Color(0xFF00A884)
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(parsed)
                        .border(
                            width = if (colorHex.equals(hex, ignoreCase = true)) 3.dp else 0.dp,
                            color = if (colorHex.equals(hex, ignoreCase = true)) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                            shape = CircleShape
                        )
                        .clickable { colorHex = hex }
                )
            }
        }

        Text("Reply Engine Mode", style = MaterialTheme.typography.labelLarge)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            BotMode.entries.forEach { m ->
                FilterChip(
                    selected = mode == m,
                    onClick = { mode = m },
                    label = { Text(m.label) }
                )
            }
        }

        Text("Tone", style = MaterialTheme.typography.labelLarge)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            BotTone.entries.forEach { t ->
                FilterChip(
                    selected = tone == t,
                    onClick = { tone = t },
                    label = { Text(t.label) }
                )
            }
        }

        OutlinedTextField(
            value = greeting,
            onValueChange = { greeting = it },
            label = { Text("Welcome greeting message") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = fallback,
            onValueChange = { fallback = it },
            label = { Text("Fallback message (Rules Only mode)") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = systemPrompt,
            onValueChange = { systemPrompt = it },
            label = { Text("AI persona & business knowledge prompt") },
            minLines = 3,
            maxLines = 6,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(6.dp))
        Button(
            onClick = {
                onSave(
                    bot.copy(
                        name = name.trim().ifBlank { bot.name },
                        description = description.trim(),
                        avatarEmoji = avatarEmoji,
                        colorHex = colorHex,
                        greetingMessage = greeting.trim().ifBlank { bot.greetingMessage },
                        fallbackMessage = fallback.trim().ifBlank { bot.fallbackMessage },
                        systemPrompt = systemPrompt.trim(),
                        mode = mode.name,
                        tone = tone.name,
                        active = active
                    )
                )
            },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("save_bot_profile_button")
        ) {
            Text("Save Bot Settings")
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RuleEditorSheet(
    initialRule: AutoReplyRule?,
    onSave: (AutoReplyRule) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(initialRule?.name.orEmpty()) }
    var keywordsText by remember { mutableStateOf(initialRule?.keywords?.joinToString(", ").orEmpty()) }
    var matchType by remember { mutableStateOf(initialRule?.resolvedMatchType ?: MatchType.CONTAINS) }
    var replyText by remember { mutableStateOf(initialRule?.replyText.orEmpty()) }
    var quickRepliesText by remember { mutableStateOf(initialRule?.quickReplies?.joinToString(", ").orEmpty()) }
    var priority by remember { mutableFloatStateOf((initialRule?.priority ?: 7).toFloat()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = if (initialRule == null) "New Auto-Reply Rule" else "Edit Rule",
                style = MaterialTheme.typography.titleLarge
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Rule name") },
                placeholder = { Text("e.g. Pricing & Menu") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rule_name_input")
            )
            OutlinedTextField(
                value = keywordsText,
                onValueChange = { keywordsText = it },
                label = { Text("Trigger keywords (comma-separated)") },
                placeholder = { Text("price, cost, menu, fees") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rule_keywords_input")
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                MatchType.entries.forEach { mt ->
                    FilterChip(
                        selected = matchType == mt,
                        onClick = { matchType = mt },
                        label = { Text(mt.label) }
                    )
                }
            }
            OutlinedTextField(
                value = replyText,
                onValueChange = { replyText = it },
                label = { Text("Auto-reply message") },
                placeholder = { Text("Write the WhatsApp reply customers will receive…") },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rule_reply_input")
            )
            OutlinedTextField(
                value = quickRepliesText,
                onValueChange = { quickRepliesText = it },
                label = { Text("Quick-reply buttons (optional, comma-separated)") },
                placeholder = { Text("Order Now, Opening Hours") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Column {
                Text(
                    text = "Priority: ${priority.toInt()} / 10 (higher runs first)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = priority,
                    onValueChange = { priority = it },
                    valueRange = 1f..10f,
                    steps = 8
                )
            }
            val parsedKeywords = keywordsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            Button(
                onClick = {
                    val quickButtons = quickRepliesText.split(",")
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .take(4)
                    onSave(
                        AutoReplyRule(
                            id = initialRule?.id ?: "r_${UUID.randomUUID().toString().take(8)}",
                            name = name.trim().ifBlank { "Auto-Reply" }.take(80),
                            keywords = parsedKeywords.take(12),
                            matchType = matchType.name,
                            replyText = replyText.trim().take(1500),
                            quickReplies = quickButtons,
                            enabled = initialRule?.enabled ?: true,
                            priority = priority.toInt().coerceIn(1, 10)
                        )
                    )
                },
                enabled = parsedKeywords.isNotEmpty() && replyText.trim().isNotEmpty(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_rule_button")
            ) {
                Text(if (initialRule == null) "Add Rule" else "Save Rule")
            }
        }
    }
}
