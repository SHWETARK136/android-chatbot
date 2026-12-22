package com.example.ui.screens

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.Bot
import com.example.model.BotMode
import com.example.model.ChatMessage
import com.example.model.MessageSender
import com.example.model.MessageSource
import com.example.ui.ChatRuntimeState
import com.example.ui.UiState
import com.example.ui.components.BotAvatar
import com.example.ui.components.ExportBotSheet
import com.example.ui.components.InteractiveQuickChip
import com.example.ui.theme.LocalBotCraftColors

@Composable
fun ChatSimulatorScreen(
    bot: Bot?,
    messagesState: UiState<List<ChatMessage>>,
    runtimeState: ChatRuntimeState,
    onBack: () -> Unit,
    onOpenEditor: () -> Unit,
    onSendMessage: (String) -> Unit,
    onDismissError: () -> Unit,
    onChangeMode: (BotMode) -> Unit,
    onToggleActive: () -> Unit,
    onClearChat: () -> Unit,
    onDeleteBot: () -> Unit
) {
    val botColors = LocalBotCraftColors.current
    var draftText by rememberSaveable { mutableStateOf("") }
    var menuExpanded by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val messages = (messagesState as? UiState.Success)?.data.orEmpty()

    LaunchedEffect(messages.size, runtimeState.isThinking, runtimeState.streamingReply.length) {
        val total = messages.size + (if (runtimeState.isThinking) 1 else 0)
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Scaffold(
        containerColor = botColors.chatWallpaper,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Surface(
                color = botColors.headerContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .height(62.dp)
                        .padding(end = 4.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("chat_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = botColors.headerContent
                        )
                    }
                    if (bot != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .clickable(onClick = onOpenEditor)
                                .padding(vertical = 4.dp)
                        ) {
                            BotAvatar(
                                emoji = bot.avatarEmoji,
                                colorHex = bot.colorHex,
                                size = 40.dp,
                                showOnlineDot = true,
                                online = bot.active
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bot.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = botColors.headerContent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val statusText = when {
                                    runtimeState.isThinking -> "typing…"
                                    !bot.active -> "paused • tap to edit"
                                    else -> "online • ${bot.resolvedMode.label} • ${bot.enabledRuleCount} rules"
                                }
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = botColors.headerContent.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(
                            onClick = onOpenEditor,
                            modifier = Modifier.testTag("chat_edit_flow_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Edit flow and rules",
                                tint = botColors.headerContent
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier.testTag("chat_more_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "More options",
                                    tint = botColors.headerContent
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                BotMode.entries.forEach { mode ->
                                    val isSelected = bot.resolvedMode == mode
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = if (isSelected) "✓ ${mode.label}" else "Mode: ${mode.label}",
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            onChangeMode(mode)
                                        }
                                    )
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Edit Flow & Rules") },
                                    leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenEditor()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (bot.active) "Pause Bot" else "Activate Bot") },
                                    leadingIcon = {
                                        Icon(
                                            if (bot.active) Icons.Rounded.PauseCircle else Icons.Rounded.PlayCircle,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onToggleActive()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Reset Chat") },
                                    leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onClearChat()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Export Config") },
                                    leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        showExportSheet = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete Bot", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.Delete,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onDeleteBot()
                                    }
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Chat",
                            style = MaterialTheme.typography.titleLarge,
                            color = botColors.headerContent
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
                .imePadding()
        ) {
            // Subtle WhatsApp-inspired doodle wallpaper in light mode
            if (!botColors.isDark) {
                Image(
                    painter = painterResource(id = R.drawable.img_chat_wallpaper_light_1797962903692),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(0.72f)
                )
            }

            if (bot == null) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    CircularProgressIndicator()
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Conversation list
                    when (messagesState) {
                        is UiState.Loading -> {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                CircularProgressIndicator()
                            }
                        }

                        is UiState.Error -> {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(24.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text(
                                        text = messagesState.message,
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        }

                        is UiState.Success -> {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                item(key = "header_pill") {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 6.dp)
                                    ) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                                            shape = RoundedCornerShape(10.dp),
                                            tonalElevation = 1.dp
                                        ) {
                                            Text(
                                                text = "Live simulator • ${bot.resolvedMode.subtitle}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }

                                items(messages, key = { it.id.ifBlank { "${it.hashCode()}" } }) { msg ->
                                    ChatBubbleItem(
                                        message = msg,
                                        onQuickReplyTap = { label -> onSendMessage(label) }
                                    )
                                }

                                if (runtimeState.isThinking) {
                                    item(key = "typing_or_stream") {
                                        if (runtimeState.streamingReply.isNotEmpty()) {
                                            StreamingBotBubble(text = runtimeState.streamingReply)
                                        } else {
                                            TypingIndicatorBubble()
                                        }
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = runtimeState.errorMessage != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                                .clickable { onDismissError() }
                        ) {
                            Text(
                                text = "${runtimeState.errorMessage.orEmpty()} (tap to dismiss)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    // Sample test prompts strip for instant testing
                    val testPrompts = remember(bot.samplePrompts, bot.rules) {
                        bot.samplePrompts.ifEmpty {
                            bot.rules.filter { it.enabled }.mapNotNull { it.keywords.firstOrNull() }.take(4)
                        }
                    }
                    if (testPrompts.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            testPrompts.forEach { prompt ->
                                InteractiveQuickChip(
                                    label = prompt,
                                    onClick = { onSendMessage(prompt) }
                                )
                            }
                        }
                    }

                    // WhatsApp-style Composer Bar
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(26.dp),
                            tonalElevation = 2.dp,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 13.dp)
                            ) {
                                if (draftText.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.message_hint),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                BasicTextField(
                                    value = draftText,
                                    onValueChange = { draftText = it },
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    maxLines = 4,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("chat_composer_input")
                                )
                            }
                        }
                        Surface(
                            color = if (draftText.isNotBlank() && !runtimeState.isThinking) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            },
                            shape = CircleShape,
                            tonalElevation = 2.dp,
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .clickable(
                                    enabled = draftText.isNotBlank() && !runtimeState.isThinking
                                ) {
                                    val toSend = draftText
                                    draftText = ""
                                    onSendMessage(toSend)
                                }
                                .testTag("chat_send_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Send message",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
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
private fun ChatBubbleItem(
    message: ChatMessage,
    onQuickReplyTap: (String) -> Unit
) {
    val botColors = LocalBotCraftColors.current
    val isUser = message.resolvedSender == MessageSender.USER
    val timeStr = remember(message.createdAt) {
        val ms = message.createdAt?.toDate()?.time
        if (ms != null) DateFormat.format("h:mm a", ms).toString() else ""
    }

    Column(
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            color = if (isUser) botColors.outgoingBubble else botColors.incomingBubble,
            shape = RoundedCornerShape(
                topStart = if (isUser) 16.dp else 4.dp,
                topEnd = if (isUser) 4.dp else 16.dp,
                bottomStart = 16.dp,
                bottomEnd = 16.dp
            ),
            shadowElevation = 0.8.dp,
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (!isUser && message.resolvedSource != MessageSource.GREETING) {
                    val isRule = message.resolvedSource == MessageSource.RULE_MATCH
                    val isAi = message.resolvedSource == MessageSource.AI_REPLY
                    val badgeBg = when {
                        isRule -> botColors.ruleBadgeBg
                        isAi -> botColors.aiBadgeBg
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    }
                    val badgeFg = when {
                        isRule -> botColors.ruleBadgeFg
                        isAi -> botColors.aiBadgeFg
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val badgeLabel = when {
                        isRule && !message.matchedRuleName.isNullOrBlank() -> "Rule: ${message.matchedRuleName}"
                        else -> message.resolvedSource.label
                    }
                    Surface(
                        color = badgeBg,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.padding(bottom = 5.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = if (isRule) Icons.Rounded.Bolt else Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = badgeFg,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = badgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeFg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isUser) botColors.onOutgoingBubble else botColors.onIncomingBubble
                )

                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    if (timeStr.isNotEmpty()) {
                        Text(
                            text = timeStr,
                            style = MaterialTheme.typography.labelSmall,
                            color = (if (isUser) botColors.onOutgoingBubble else botColors.onIncomingBubble)
                                .copy(alpha = 0.58f)
                        )
                    }
                    if (isUser) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.DoneAll,
                            contentDescription = "Read",
                            tint = botColors.tickRead,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }

        // WhatsApp Business interactive quick-reply buttons below bot bubble
        if (!isUser && message.quickReplies.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .horizontalScroll(rememberScrollState())
            ) {
                message.quickReplies.forEach { replyLabel ->
                    InteractiveQuickChip(
                        label = replyLabel,
                        onClick = { onQuickReplyTap(replyLabel) }
                    )
                }
            }
        }
    }
}

@Composable
private fun StreamingBotBubble(text: String) {
    val botColors = LocalBotCraftColors.current
    Surface(
        color = botColors.incomingBubble,
        shape = RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 16.dp),
        shadowElevation = 0.8.dp,
        modifier = Modifier.widthIn(max = 310.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Surface(
                color = botColors.aiBadgeBg,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.padding(bottom = 5.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = botColors.aiBadgeFg,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = "AI replying…",
                        style = MaterialTheme.typography.labelSmall,
                        color = botColors.aiBadgeFg
                    )
                }
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = botColors.onIncomingBubble
            )
        }
    }
}

@Composable
private fun TypingIndicatorBubble() {
    val botColors = LocalBotCraftColors.current
    val transition = rememberInfiniteTransition(label = "typing")
    val a1 by transition.animateFloat(
        initialValue = 0.3f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(450), RepeatMode.Reverse), label = "d1"
    )
    val a2 by transition.animateFloat(
        initialValue = 0.3f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(450, delayMillis = 150), RepeatMode.Reverse), label = "d2"
    )
    val a3 by transition.animateFloat(
        initialValue = 0.3f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(450, delayMillis = 300), RepeatMode.Reverse), label = "d3"
    )

    Surface(
        color = botColors.incomingBubble,
        shape = RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 16.dp),
        shadowElevation = 0.8.dp
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            listOf(a1, a2, a3).forEach { alpha ->
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = alpha))
                )
            }
        }
    }
}
