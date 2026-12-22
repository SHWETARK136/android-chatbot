package com.example.ui.screens

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AiAssistAction
import com.example.model.Bot
import com.example.model.DirectChat
import com.example.model.DirectMessage
import com.example.model.DirectMessageKind
import com.example.ui.DirectAiState
import com.example.ui.UiState
import com.example.ui.components.BotAvatar
import com.example.ui.components.InteractiveQuickChip
import com.example.ui.theme.LocalBotCraftColors

@Composable
fun DirectChatScreen(
    myUid: String,
    chat: DirectChat?,
    messagesState: UiState<List<DirectMessage>>,
    aiState: DirectAiState,
    userBots: List<Bot>,
    onBack: () -> Unit,
    onSendMessage: (String, DirectMessageKind) -> Unit,
    onShareBot: (Bot) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onLoadSmartReplies: (List<DirectMessage>, Boolean) -> Unit,
    onAssistDraft: (AiAssistAction, String, List<DirectMessage>, (String) -> Unit) -> Unit,
    onSummarize: (List<DirectMessage>) -> Unit,
    onDismissSummary: () -> Unit
) {
    val botColors = LocalBotCraftColors.current
    var draftText by rememberSaveable { mutableStateOf("") }
    var lastMessageWasAiAssisted by remember { mutableStateOf(false) }
    var showShareBotSheet by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val messages = (messagesState as? UiState.Success)?.data.orEmpty()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    // Auto-suggest smart replies whenever the other person sends the latest message
    LaunchedEffect(messages.lastOrNull()?.id, chat?.id) {
        val last = messages.lastOrNull()
        if (chat != null && last != null && last.senderId != myUid) {
            onLoadSmartReplies(messages, false)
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
                        modifier = Modifier.testTag("dm_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = botColors.headerContent
                        )
                    }
                    if (chat != null) {
                        PersonAvatar(
                            name = chat.otherName(myUid),
                            colorHex = chat.otherColorHex(myUid),
                            sizeDp = 40
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = chat.otherName(myUid),
                                style = MaterialTheme.typography.titleMedium,
                                color = botColors.headerContent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = chat.otherHandle(myUid),
                                style = MaterialTheme.typography.labelSmall,
                                color = botColors.headerContent.copy(alpha = 0.82f),
                                maxLines = 1
                            )
                        }
                        IconButton(
                            onClick = { onSummarize(messages) },
                            modifier = Modifier.testTag("dm_summarize_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Summarize,
                                contentDescription = "Summarize chat with AI",
                                tint = botColors.headerContent
                            )
                        }
                        if (userBots.isNotEmpty()) {
                            IconButton(
                                onClick = { showShareBotSheet = true },
                                modifier = Modifier.testTag("dm_share_bot_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SmartToy,
                                    contentDescription = "Share a chatbot",
                                    tint = botColors.headerContent
                                )
                            }
                        }
                    } else {
                        Text("Chat", style = MaterialTheme.typography.titleLarge, color = botColors.headerContent)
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

            if (chat == null) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    CircularProgressIndicator()
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    // AI Summary Banner
                    AnimatedVisibility(visible = aiState.isSummarizing || aiState.summaryText != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(14.dp),
                            tonalElevation = 2.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .padding(top = 2.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Google AI Summary",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    if (aiState.isSummarizing) {
                                        Text(
                                            text = "Reading conversation…",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        Text(
                                            text = aiState.summaryText.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                IconButton(onClick = onDismissSummary) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Close summary", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    // Messages List
                    when (messagesState) {
                        is UiState.Loading -> {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) { CircularProgressIndicator() }
                        }

                        is UiState.Error -> {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(24.dp)
                            ) {
                                Text(messagesState.message, color = MaterialTheme.colorScheme.error)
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
                                if (messages.isEmpty()) {
                                    item(key = "empty_dm_hint") {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 24.dp)
                                        ) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Text(
                                                    text = "Say hi to ${chat.otherName(myUid)}! Use ✨ AI below for instant replies & translations.",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                items(messages, key = { it.id.ifBlank { "${it.hashCode()}" } }) { msg ->
                                    DirectMessageBubble(
                                        message = msg,
                                        isMine = msg.senderId == myUid,
                                        onDelete = { onDeleteMessage(msg.id) }
                                    )
                                }
                            }
                        }
                    }

                    // Google AI Smart Replies Strip
                    if (aiState.isLoadingReplies || aiState.smartReplies.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            if (aiState.isLoadingReplies) {
                                Text(
                                    text = "Suggesting replies…",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                aiState.smartReplies.forEach { reply ->
                                    InteractiveQuickChip(
                                        label = reply,
                                        onClick = {
                                            onSendMessage(reply, DirectMessageKind.AI_ASSISTED)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Google AI Composer Rewrite / Draft / Translate Row
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 3.dp)
                    ) {
                        AiAssistAction.entries.forEach { action ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                shape = RoundedCornerShape(999.dp),
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable(enabled = !aiState.isAssistingDraft) {
                                        onAssistDraft(action, draftText, messages) { drafted ->
                                            draftText = drafted
                                            lastMessageWasAiAssisted = true
                                        }
                                    }
                            ) {
                                Text(
                                    text = "✨ ${action.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { onLoadSmartReplies(messages, true) }
                        ) {
                            Text(
                                text = "Replies",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = aiState.errorMessage != null) {
                        Text(
                            text = aiState.errorMessage.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                        )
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    if (draftText.isEmpty()) {
                                        Text(
                                            text = if (aiState.isAssistingDraft) "Google AI is drafting…" else stringResource(R.string.message_hint),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    BasicTextField(
                                        value = draftText,
                                        onValueChange = {
                                            draftText = it
                                            if (it.isEmpty()) lastMessageWasAiAssisted = false
                                        },
                                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        maxLines = 4,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("dm_composer_input")
                                    )
                                }
                                if (aiState.isAssistingDraft) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                }
                            }
                        }
                        Surface(
                            color = if (draftText.isNotBlank()) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            },
                            shape = CircleShape,
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .clickable(enabled = draftText.isNotBlank()) {
                                    val msg = draftText
                                    val kind = if (lastMessageWasAiAssisted) DirectMessageKind.AI_ASSISTED else DirectMessageKind.TEXT
                                    draftText = ""
                                    lastMessageWasAiAssisted = false
                                    onSendMessage(msg, kind)
                                }
                                .testTag("dm_send_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Send",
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

    if (showShareBotSheet) {
        ShareBotInDmSheet(
            bots = userBots,
            onShare = { bot ->
                showShareBotSheet = false
                onShareBot(bot)
            },
            onDismiss = { showShareBotSheet = false }
        )
    }
}

@Composable
private fun DirectMessageBubble(
    message: DirectMessage,
    isMine: Boolean,
    onDelete: () -> Unit
) {
    val botColors = LocalBotCraftColors.current
    var showDelete by remember { mutableStateOf(false) }
    val timeStr = remember(message.createdAt) {
        val ms = message.createdAt?.toDate()?.time
        if (ms != null) DateFormat.format("h:mm a", ms).toString() else ""
    }

    Column(
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            color = if (isMine) botColors.outgoingBubble else botColors.incomingBubble,
            shape = RoundedCornerShape(
                topStart = if (isMine) 16.dp else 4.dp,
                topEnd = if (isMine) 4.dp else 16.dp,
                bottomStart = 16.dp,
                bottomEnd = 16.dp
            ),
            shadowElevation = 0.8.dp,
            modifier = Modifier
                .widthIn(max = 310.dp)
                .clickable(enabled = isMine) { showDelete = !showDelete }
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (message.resolvedKind == DirectMessageKind.AI_ASSISTED) {
                    Surface(
                        color = botColors.aiBadgeBg,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.padding(bottom = 4.dp)
                    ) {
                        Text(
                            text = "✨ Google AI assisted",
                            style = MaterialTheme.typography.labelSmall,
                            color = botColors.aiBadgeFg,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                } else if (message.resolvedKind == DirectMessageKind.BOT_SHARE) {
                    Surface(
                        color = botColors.ruleBadgeBg,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.padding(bottom = 4.dp)
                    ) {
                        Text(
                            text = "🤖 Shared Bot Flow",
                            style = MaterialTheme.typography.labelSmall,
                            color = botColors.ruleBadgeFg,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isMine) botColors.onOutgoingBubble else botColors.onIncomingBubble
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    if (showDelete && isMine) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Delete message",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable { onDelete() }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    if (timeStr.isNotEmpty()) {
                        Text(
                            text = timeStr,
                            style = MaterialTheme.typography.labelSmall,
                            color = (if (isMine) botColors.onOutgoingBubble else botColors.onIncomingBubble)
                                .copy(alpha = 0.58f)
                        )
                    }
                    if (isMine) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.DoneAll,
                            contentDescription = "Delivered",
                            tint = botColors.tickRead,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShareBotInDmSheet(
    bots: List<Bot>,
    onShare: (Bot) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text("Share a Chatbot Flow", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(8.dp))
            bots.forEach { bot ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onShare(bot) }
                        .padding(vertical = 10.dp, horizontal = 4.dp)
                ) {
                    BotAvatar(emoji = bot.avatarEmoji, colorHex = bot.colorHex, size = 44.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(bot.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${bot.rules.size} auto-reply rules",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
