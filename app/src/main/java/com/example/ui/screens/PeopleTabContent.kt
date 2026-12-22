package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.DirectChat
import com.example.model.PublicProfile
import com.example.ui.UiState
import com.example.ui.components.formatRelativeTime
import com.example.ui.components.parseHexColor
import com.example.ui.theme.LocalBotCraftColors
import com.example.ui.theme.MonoFontFamily

@Composable
fun PersonAvatar(
    name: String,
    colorHex: String,
    sizeDp: Int = 52,
    online: Boolean = false,
    showOnlineDot: Boolean = false
) {
    val botColors = LocalBotCraftColors.current
    val tint = parseHexColor(colorHex)
    val initial = name.trim().firstOrNull()?.uppercase() ?: "U"
    Box(modifier = Modifier.size(sizeDp.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.2f))
                .border(1.5.dp, tint.copy(alpha = 0.4f), CircleShape)
        ) {
            Text(
                text = initial,
                fontSize = (sizeDp * 0.4f).sp,
                fontWeight = FontWeight.Bold,
                color = tint
            )
        }
        if (showOnlineDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(if (online) botColors.onlineDot else MaterialTheme.colorScheme.outline)
            )
        }
    }
}

@Composable
fun PeopleTabContent(
    myUid: String,
    myProfile: PublicProfile,
    directChatsState: UiState<List<DirectChat>>,
    directoryState: UiState<List<PublicProfile>>,
    searchQuery: String,
    onOpenAiSupport: () -> Unit,
    onOpenDirectChat: (String) -> Unit,
    onStartChatWithPerson: (PublicProfile) -> Unit,
    onOpenNewChatSheet: () -> Unit
) {
    val botColors = LocalBotCraftColors.current
    val context = LocalContext.current

    LazyColumn(
        contentPadding = PaddingValues(bottom = 96.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Pinned Google AI Support Assistant row (WhatsApp Meta AI style!)
        item(key = "pinned_google_ai") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (botColors.isDark) 0.35f else 0.45f),
                                Color.Transparent
                            )
                        )
                    )
                    .clickable(onClick = onOpenAiSupport)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("pinned_ai_support_row")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF00A884), Color(0xFF2563EB))
                            )
                        )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.ai_support_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = "Verified AI",
                            tint = Color(0xFF2563EB),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = botColors.aiBadgeBg,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "PINNED",
                                style = MaterialTheme.typography.labelSmall,
                                color = botColors.aiBadgeFg,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.ai_support_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                thickness = 0.6.dp
            )
        }

        // My shareable handle banner
        item(key = "my_handle_card") {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "YOUR CHAT HANDLE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = myProfile.handle,
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cb.setPrimaryClip(ClipData.newPlainText("BotCraft Handle", myProfile.handle))
                        },
                        modifier = Modifier.testTag("copy_handle_button")
                    ) {
                        Icon(
                            Icons.Rounded.ContentCopy,
                            contentDescription = "Copy handle",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "Chat with me on BotCraft! Search my handle: ${myProfile.handle}"
                                )
                            }
                            context.startActivity(Intent.createChooser(intent, "Invite to chat"))
                        }
                    ) {
                        Icon(
                            Icons.Rounded.Share,
                            contentDescription = "Share handle",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }

        // Active Direct Conversations
        when (directChatsState) {
            is UiState.Loading -> {
                item(key = "dm_loading") {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp)
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }

            is UiState.Error -> {
                item(key = "dm_error") {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Text(
                            text = directChatsState.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            is UiState.Success -> {
                val q = searchQuery.trim().lowercase()
                val chats = directChatsState.data.filter { chat ->
                    q.isEmpty() ||
                        chat.otherName(myUid).lowercase().contains(q) ||
                        chat.otherHandle(myUid).lowercase().contains(q) ||
                        chat.lastMessageText.lowercase().contains(q)
                }

                if (chats.isEmpty()) {
                    item(key = "dm_empty") {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 28.dp, vertical = 28.dp)
                        ) {
                            Text(
                                text = "Message real people on BotCraft",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Find friends signed in with Google or share your handle ${myProfile.handle} to start chatting with Google AI reply support.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = onOpenNewChatSheet,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("start_person_chat_button")
                                ) {
                                    Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Find People")
                                }
                                OutlinedButton(
                                    onClick = onOpenAiSupport,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Ask AI")
                                }
                            }
                        }
                    }
                } else {
                    items(chats, key = { it.id }) { chat ->
                        val otherName = chat.otherName(myUid)
                        val unread = chat.hasUnread(myUid)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenDirectChat(chat.id) }
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .testTag("dm_row_${chat.id}")
                        ) {
                            PersonAvatar(
                                name = otherName,
                                colorHex = chat.otherColorHex(myUid),
                                sizeDp = 52
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = otherName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = if (unread) FontWeight.Bold else FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = formatRelativeTime(
                                            chat.lastMessageAt?.toDate()?.time ?: chat.updatedAt?.toDate()?.time
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (unread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (chat.lastMessageSenderId == myUid) {
                                        Icon(
                                            imageVector = Icons.Rounded.DoneAll,
                                            contentDescription = null,
                                            tint = botColors.tickRead,
                                            modifier = Modifier
                                                .size(15.dp)
                                                .padding(end = 4.dp)
                                        )
                                    }
                                    Text(
                                        text = chat.lastMessageText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (unread) FontWeight.Medium else FontWeight.Normal,
                                        color = if (unread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (unread) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary)
                                        )
                                    }
                                }
                            }
                        }
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            thickness = 0.6.dp,
                            modifier = Modifier.padding(start = 80.dp, end = 16.dp)
                        )
                    }
                }
            }
        }

        // Quick directory suggestions right underneath
        val peopleList = (directoryState as? UiState.Success)?.data.orEmpty()
        if (peopleList.isNotEmpty()) {
            item(key = "dir_header") {
                Text(
                    text = "ON BOTCRAFT (${peopleList.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 16.dp, top = 18.dp, bottom = 6.dp)
                )
            }
            items(peopleList.take(5), key = { "dir_${it.userId}" }) { person ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onStartChatWithPerson(person) }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    PersonAvatar(
                        name = person.displayName,
                        colorHex = person.colorHex,
                        sizeDp = 44,
                        online = person.online,
                        showOnlineDot = true
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(person.displayName, style = MaterialTheme.typography.titleSmall)
                        Text(
                            person.handle,
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "Message",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FindPeopleSheet(
    myProfile: PublicProfile,
    directoryState: UiState<List<PublicProfile>>,
    onSelectPerson: (PublicProfile) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text("Start a Direct Chat", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Your handle is ${myProfile.handle}",
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                placeholder = { Text(stringResource(R.string.search_people_hint)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("find_people_input")
            )
            Spacer(modifier = Modifier.height(12.dp))

            when (directoryState) {
                is UiState.Loading -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                    ) {
                        CircularProgressIndicator()
                    }
                }

                is UiState.Error -> {
                    Text(
                        text = directoryState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                }

                is UiState.Success -> {
                    val q = query.trim().lowercase()
                    val matches = directoryState.data.filter { p ->
                        q.isEmpty() ||
                            p.displayName.lowercase().contains(q) ||
                            p.handle.lowercase().contains(q)
                    }
                    if (matches.isEmpty()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp)
                        ) {
                            Text(
                                text = "No other users found yet. Invite a friend to sign in on BotCraft using your handle!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(300.dp)
                        ) {
                            items(matches, key = { it.userId }) { person ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSelectPerson(person) }
                                        .padding(vertical = 10.dp, horizontal = 4.dp)
                                ) {
                                    PersonAvatar(
                                        name = person.displayName,
                                        colorHex = person.colorHex,
                                        sizeDp = 46,
                                        online = person.online,
                                        showOnlineDot = true
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(person.displayName, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${person.handle} • ${person.statusMessage}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
