package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.Bot
import com.example.model.BotMode
import com.example.model.BotPalette
import com.example.model.BotTemplates
import com.example.model.BotTone
import com.example.model.DirectChat
import com.example.model.PublicProfile
import com.example.ui.BuilderUiState
import com.example.ui.UiState
import com.example.ui.components.AccountDialog
import com.example.ui.components.BotAvatar
import com.example.ui.components.ExportBotSheet
import com.example.ui.components.ModeBadge
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.LocalBotCraftColors

enum class HomeTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    PEOPLE(R.string.tab_people, Icons.Rounded.People, Icons.Outlined.People),
    CHATS(R.string.tab_chats, Icons.Rounded.Chat, Icons.Outlined.Chat),
    BUILDER(R.string.tab_builder, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    TEMPLATES(R.string.tab_templates, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard)
}

@Composable
fun HomeScreen(
    myUid: String,
    myProfile: PublicProfile,
    botsState: UiState<List<Bot>>,
    directChatsState: UiState<List<DirectChat>>,
    directoryState: UiState<List<PublicProfile>>,
    builderState: BuilderUiState,
    isSaving: Boolean,
    toastMessage: String?,
    userDisplayName: String,
    userEmail: String,
    onConsumeToast: () -> Unit,
    onOpenAiSupport: () -> Unit,
    onOpenDirectChat: (String) -> Unit,
    onStartChatWithPerson: (PublicProfile) -> Unit,
    onOpenChat: (String) -> Unit,
    onOpenEditor: (String) -> Unit,
    onAutoBuild: (String, BotTone, BotMode) -> Unit,
    onResetBuilder: () -> Unit,
    onSaveBotAndOpen: (Bot) -> Unit,
    onCreateBlankBot: (String, String, String) -> Unit,
    onToggleActive: (Bot) -> Unit,
    onDuplicateBot: (Bot) -> Unit,
    onDeleteBot: (String) -> Unit,
    onSignOut: () -> Unit
) {
    var currentTab by rememberSaveable { mutableIntStateOf(0) }
    var searchVisible by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showAccountDialog by remember { mutableStateOf(false) }
    var showBlankBotDialog by remember { mutableStateOf(false) }
    var showFindPeopleSheet by remember { mutableStateOf(false) }
    var exportTargetBot by remember { mutableStateOf<Bot?>(null) }
    var previewTemplate by remember { mutableStateOf<Bot?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val botColors = LocalBotCraftColors.current

    LaunchedEffect(toastMessage) {
        if (!toastMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(toastMessage)
            onConsumeToast()
        }
    }

    val activeTab = HomeTab.entries.getOrElse(currentTab) { HomeTab.PEOPLE }
    val searchSupported = activeTab == HomeTab.PEOPLE || activeTab == HomeTab.CHATS
    val botsList = (botsState as? UiState.Success)?.data.orEmpty()
    val totalRules = botsList.sumOf { it.rules.size }
    val unreadDirectCount = (directChatsState as? UiState.Success)?.data
        ?.count { it.hasUnread(myUid) } ?: 0

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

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
                                .padding(start = 18.dp, end = 6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineMedium,
                                color = botColors.headerContent
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                color = Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = "${botsList.size} bots",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = botColors.headerContent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            if (searchSupported) {
                                IconButton(
                                    onClick = {
                                        searchVisible = !searchVisible
                                        if (!searchVisible) searchQuery = ""
                                    },
                                    modifier = Modifier.testTag("toggle_search_button")
                                ) {
                                    Icon(
                                        imageVector = if (searchVisible) Icons.Rounded.Close else Icons.Rounded.Search,
                                        contentDescription = if (activeTab == HomeTab.PEOPLE) {
                                            "Search people and chats"
                                        } else {
                                            "Search bots"
                                        },
                                        tint = botColors.headerContent
                                    )
                                }
                            }
                            IconButton(
                                onClick = { showBlankBotDialog = true },
                                modifier = Modifier.testTag("quick_blank_bot_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "New blank bot",
                                    tint = botColors.headerContent
                                )
                            }
                            IconButton(
                                onClick = { showAccountDialog = true },
                                modifier = Modifier.testTag("account_menu_button")
                            ) {
                                val initial = userDisplayName.firstOrNull()?.uppercase()
                                    ?: userEmail.firstOrNull()?.uppercase() ?: "U"
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.24f))
                                ) {
                                    Text(
                                        text = initial,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = searchVisible && searchSupported) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = {
                                    Text(
                                        stringResource(
                                            if (activeTab == HomeTab.PEOPLE) {
                                                R.string.search_people_hint
                                            } else {
                                                R.string.search_bots_hint
                                            }
                                        )
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(999.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                    focusedBorderColor = Color.Transparent,
                                    unfocusedBorderColor = Color.Transparent
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                                    .testTag("search_bots_input")
                            )
                        }
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        HomeTab.entries.forEachIndexed { idx, tab ->
                            val selected = currentTab == idx
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (currentTab != idx) {
                                        searchQuery = ""
                                        searchVisible = false
                                    }
                                    currentTab = idx
                                },
                                icon = {
                                    Box {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                        if (tab == HomeTab.PEOPLE && unreadDirectCount > 0) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(9.dp)
                                                    .clip(CircleShape)
                                                    .background(botColors.onlineDot)
                                            )
                                        }
                                    }
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                when (activeTab) {
                    HomeTab.PEOPLE -> {
                        FloatingActionButton(
                            onClick = { showFindPeopleSheet = true },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .padding(bottom = if (useRail) 12.dp else 0.dp)
                                .testTag("fab_new_dm")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PersonAdd,
                                contentDescription = stringResource(R.string.new_direct_chat)
                            )
                        }
                    }

                    HomeTab.CHATS -> {
                        FloatingActionButton(
                            onClick = { currentTab = HomeTab.BUILDER.ordinal },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .padding(bottom = if (useRail) 12.dp else 0.dp)
                                .testTag("fab_auto_build")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Auto-build a new chatbot"
                            )
                        }
                    }

                    else -> Unit
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        HomeTab.entries.forEachIndexed { idx, tab ->
                            val selected = currentTab == idx
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (currentTab != idx) {
                                        searchQuery = ""
                                        searchVisible = false
                                    }
                                    currentTab = idx
                                },
                                icon = {
                                    Box {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                        if (tab == HomeTab.PEOPLE && unreadDirectCount > 0) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(9.dp)
                                                    .clip(CircleShape)
                                                    .background(botColors.onlineDot)
                                            )
                                        }
                                    }
                                },
                                label = { Text(stringResource(tab.labelRes)) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (activeTab) {
                        HomeTab.PEOPLE -> PeopleTabContent(
                            myUid = myUid,
                            myProfile = myProfile,
                            directChatsState = directChatsState,
                            directoryState = directoryState,
                            searchQuery = searchQuery,
                            onOpenAiSupport = onOpenAiSupport,
                            onOpenDirectChat = onOpenDirectChat,
                            onStartChatWithPerson = onStartChatWithPerson,
                            onOpenNewChatSheet = { showFindPeopleSheet = true }
                        )

                        HomeTab.CHATS -> ChatsTabContent(
                            botsState = botsState,
                            searchQuery = searchQuery,
                            onOpenChat = onOpenChat,
                            onOpenEditor = onOpenEditor,
                            onStartAutoBuild = { currentTab = HomeTab.BUILDER.ordinal },
                            onBrowseTemplates = { currentTab = HomeTab.TEMPLATES.ordinal },
                            onToggleActive = onToggleActive,
                            onDuplicateBot = onDuplicateBot,
                            onExportBot = { exportTargetBot = it },
                            onDeleteBot = onDeleteBot
                        )

                        HomeTab.BUILDER -> AutoBuilderTabContent(
                            builderState = builderState,
                            isSaving = isSaving,
                            onAutoBuild = onAutoBuild,
                            onReset = onResetBuilder,
                            onSaveAndOpen = onSaveBotAndOpen
                        )

                        HomeTab.TEMPLATES -> TemplatesTabContent(
                            isSaving = isSaving,
                            onPreviewTemplate = { previewTemplate = it },
                            onCloneTemplate = onSaveBotAndOpen
                        )
                    }
                }
            }
        }
    }

    if (showAccountDialog) {
        AccountDialog(
            displayName = userDisplayName,
            email = userEmail,
            botCount = botsList.size,
            totalRules = totalRules,
            onSignOut = {
                showAccountDialog = false
                onSignOut()
            },
            onDismiss = { showAccountDialog = false }
        )
    }

    if (showBlankBotDialog) {
        CreateBlankBotDialog(
            onCreate = { name, emoji, colorHex ->
                showBlankBotDialog = false
                onCreateBlankBot(name, emoji, colorHex)
            },
            onDismiss = { showBlankBotDialog = false }
        )
    }

    exportTargetBot?.let { target ->
        ExportBotSheet(
            bot = target,
            onCopied = {},
            onDismiss = { exportTargetBot = null }
        )
    }

    previewTemplate?.let { template ->
        TemplatePreviewSheet(
            template = template,
            isSaving = isSaving,
            onClone = {
                previewTemplate = null
                onSaveBotAndOpen(template)
            },
            onDismiss = { previewTemplate = null }
        )
    }

    if (showFindPeopleSheet) {
        FindPeopleSheet(
            myProfile = myProfile,
            directoryState = directoryState,
            onSelectPerson = { person ->
                showFindPeopleSheet = false
                onStartChatWithPerson(person)
            },
            onDismiss = { showFindPeopleSheet = false }
        )
    }
}

@Composable
private fun ChatsTabContent(
    botsState: UiState<List<Bot>>,
    searchQuery: String,
    onOpenChat: (String) -> Unit,
    onOpenEditor: (String) -> Unit,
    onStartAutoBuild: () -> Unit,
    onBrowseTemplates: () -> Unit,
    onToggleActive: (Bot) -> Unit,
    onDuplicateBot: (Bot) -> Unit,
    onExportBot: (Bot) -> Unit,
    onDeleteBot: (String) -> Unit
) {
    var statusFilter by rememberSaveable { mutableIntStateOf(0) } // 0=All, 1=Active, 2=Paused

    when (botsState) {
        is UiState.Loading -> {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                CircularProgressIndicator()
            }
        }

        is UiState.Error -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        text = botsState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }

        is UiState.Success -> {
            val allBots = botsState.data
            if (allBots.isEmpty()) {
                EmptyBotsView(
                    onStartAutoBuild = onStartAutoBuild,
                    onBrowseTemplates = onBrowseTemplates
                )
            } else {
                val filtered = allBots.filter { bot ->
                    val matchesFilter = when (statusFilter) {
                        1 -> bot.active
                        2 -> !bot.active
                        else -> true
                    }
                    val q = searchQuery.trim().lowercase()
                    val matchesSearch = q.isEmpty() ||
                        bot.name.lowercase().contains(q) ||
                        bot.description.lowercase().contains(q) ||
                        bot.rules.any { r -> r.keywords.any { it.lowercase().contains(q) } }
                    matchesFilter && matchesSearch
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    // WhatsApp-style pill filter bar
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        FilterChip(
                            selected = statusFilter == 0,
                            onClick = { statusFilter = 0 },
                            label = { Text("All (${allBots.size})") },
                            modifier = Modifier.testTag("filter_all")
                        )
                        FilterChip(
                            selected = statusFilter == 1,
                            onClick = { statusFilter = 1 },
                            label = { Text("Active (${allBots.count { it.active }})") },
                            modifier = Modifier.testTag("filter_active")
                        )
                        FilterChip(
                            selected = statusFilter == 2,
                            onClick = { statusFilter = 2 },
                            label = { Text("Paused (${allBots.count { !it.active }})") },
                            modifier = Modifier.testTag("filter_paused")
                        )
                    }

                    if (filtered.isEmpty()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp)
                        ) {
                            Text(
                                text = "No matching chatbots found.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 96.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filtered, key = { it.id }) { bot ->
                                BotChatListRow(
                                    bot = bot,
                                    onClick = { onOpenChat(bot.id) },
                                    onEdit = { onOpenEditor(bot.id) },
                                    onToggleActive = { onToggleActive(bot) },
                                    onDuplicate = { onDuplicateBot(bot) },
                                    onExport = { onExportBot(bot) },
                                    onDelete = { onDeleteBot(bot.id) }
                                )
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                    thickness = 0.6.dp,
                                    modifier = Modifier.padding(start = 82.dp, end = 16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BotChatListRow(
    bot: Bot,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onToggleActive: () -> Unit,
    onDuplicate: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp)
            .testTag("bot_row_${bot.id}")
    ) {
        BotAvatar(
            emoji = bot.avatarEmoji,
            colorHex = bot.colorHex,
            size = 54.dp,
            showOnlineDot = true,
            online = bot.active
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = bot.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = formatRelativeTime(bot.lastMessageAt?.toDate()?.time ?: bot.updatedAt?.toDate()?.time),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (bot.active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = bot.lastMessageText.ifBlank { bot.greetingMessage },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ModeBadge(mode = bot.resolvedMode)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = "${bot.enabledRuleCount} rules",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!bot.active) {
                    Text(
                        text = "• Paused",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
        Box {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier.testTag("bot_menu_${bot.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Bot options",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Edit Flow & Rules") },
                    leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onEdit()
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
                    text = { Text("Duplicate") },
                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onDuplicate()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Export Config") },
                    leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onExport()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onDelete()
                    }
                )
            }
        }
    }
}

@Composable
private fun EmptyBotsView(
    onStartAutoBuild: () -> Unit,
    onBrowseTemplates: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp, vertical = 24.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 2.dp,
            modifier = Modifier
                .widthIn(max = 320.dp)
                .fillMaxWidth()
                .height(210.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_bots_1797962903692),
                contentDescription = "Build your first chatbot illustration",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = stringResource(R.string.empty_bots_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.empty_bots_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(modifier = Modifier.height(22.dp))
        Button(
            onClick = onStartAutoBuild,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 320.dp)
                .height(52.dp)
                .testTag("empty_auto_build_button")
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.auto_build_cta))
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onBrowseTemplates,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 320.dp)
                .height(48.dp)
                .testTag("empty_templates_button")
        ) {
            Text("Explore Ready Templates")
        }
    }
}

@Composable
private fun AutoBuilderTabContent(
    builderState: BuilderUiState,
    isSaving: Boolean,
    onAutoBuild: (String, BotTone, BotMode) -> Unit,
    onReset: () -> Unit,
    onSaveAndOpen: (Bot) -> Unit
) {
    var idea by rememberSaveable { mutableStateOf("") }
    var selectedTone by rememberSaveable { mutableStateOf(BotTone.FRIENDLY.name) }
    var selectedMode by rememberSaveable { mutableStateOf(BotMode.HYBRID.name) }

    val quickIdeas = remember {
        listOf(
            "Home bakery taking cake orders, delivery fees, and pickup timings",
            "Local barber shop booking cuts, beard trims, and weekend slots",
            "Handmade jewelry store answering shipping, care tips, and returns",
            "Neighborhood pet grooming salon with prices and vaccination rules"
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            text = stringResource(R.string.auto_build_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Type what your bot should do. Gemini generates a full greeting, keyword rules, quick-reply buttons, and AI persona.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))

        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp),
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                OutlinedTextField(
                    value = idea,
                    onValueChange = { idea = it },
                    label = { Text("Describe your WhatsApp bot") },
                    placeholder = { Text("e.g. Coffee shop bot with menu, preorder pickup & loyalty rewards") },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("builder_prompt_input")
                )

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Quick ideas",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    quickIdeas.forEach { preset ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { idea = preset }
                        ) {
                            Text(
                                text = preset.split(" ").take(4).joinToString(" ") + "…",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Reply engine",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    BotMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedMode == mode.name,
                            onClick = { selectedMode = mode.name },
                            label = { Text(mode.label) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Voice & tone",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    BotTone.entries.forEach { tone ->
                        FilterChip(
                            selected = selectedTone == tone.name,
                            onClick = { selectedTone = tone.name },
                            label = { Text(tone.label) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                val isBuilding = builderState is BuilderUiState.Building
                Button(
                    onClick = {
                        onAutoBuild(
                            idea,
                            BotTone.fromRaw(selectedTone),
                            BotMode.fromRaw(selectedMode)
                        )
                    },
                    enabled = !isBuilding,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("auto_build_submit_button")
                ) {
                    if (isBuilding) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        val chars = (builderState as BuilderUiState.Building).progressChars
                        Text(if (chars > 0) "Crafting flow ($chars chars)…" else "Designing your bot…")
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.auto_build_cta))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        when (builderState) {
            is BuilderUiState.Error -> {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = builderState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            is BuilderUiState.Ready -> {
                GeneratedBotPreviewCard(
                    draft = builderState.draft,
                    isSaving = isSaving,
                    onSaveAndOpen = { onSaveAndOpen(builderState.draft) },
                    onDiscard = onReset
                )
            }

            else -> Unit
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun GeneratedBotPreviewCard(
    draft: Bot,
    isSaving: Boolean,
    onSaveAndOpen: () -> Unit,
    onDiscard: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BotAvatar(emoji = draft.avatarEmoji, colorHex = draft.colorHex, size = 50.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = draft.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = draft.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModeBadge(mode = draft.resolvedMode)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = "${draft.rules.size} auto-replies",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = draft.resolvedTone.label,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "WELCOME MESSAGE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = draft.greetingMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Generated Flows",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            draft.rules.forEach { rule ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = rule.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "Triggers: ${rule.keywords.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = rule.replyText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onDiscard,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Text("Rebuild")
                }
                Button(
                    onClick = onSaveAndOpen,
                    enabled = !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.6f)
                        .height(50.dp)
                        .testTag("save_generated_bot_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(stringResource(R.string.save_and_chat))
                    }
                }
            }
        }
    }
}

@Composable
private fun TemplatesTabContent(
    isSaving: Boolean,
    onPreviewTemplate: (Bot) -> Unit,
    onCloneTemplate: (Bot) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Column(modifier = Modifier.padding(bottom = 4.dp)) {
                Text(
                    text = "Ready-Made Blueprints",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Clone any WhatsApp-style template in one tap, test it live, and customize every auto-reply.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(BotTemplates.presets, key = { it.id }) { tpl ->
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(20.dp),
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onPreviewTemplate(tpl) }
                    .testTag("template_card_${tpl.id}")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BotAvatar(emoji = tpl.avatarEmoji, colorHex = tpl.colorHex, size = 50.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tpl.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = tpl.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ModeBadge(mode = tpl.resolvedMode)
                            Text(
                                text = "${tpl.rules.size} starter rules",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = { onCloneTemplate(tpl) },
                            enabled = !isSaving,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("clone_template_${tpl.id}")
                        ) {
                            Text("Use Template")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TemplatePreviewSheet(
    template: Bot,
    isSaving: Boolean,
    onClone: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BotAvatar(emoji = template.avatarEmoji, colorHex = template.colorHex, size = 54.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(template.name, style = MaterialTheme.typography.titleLarge)
                    Text(
                        template.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = template.greetingMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(14.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text("Included Auto-Reply Flows", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(8.dp))
            template.rules.forEach { rule ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(rule.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Keywords: ${rule.keywords.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(rule.replyText, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onClone,
                enabled = !isSaving,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text("Clone & Open Chat")
            }
        }
    }
}

@Composable
private fun CreateBlankBotDialog(
    onCreate: (String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("💬") }
    var colorHex by remember { mutableStateOf(BotPalette.hexSwatches.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Blank Chatbot") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Bot name") },
                    placeholder = { Text("e.g. Support Helper") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("blank_bot_name_input")
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    BotPalette.emojis.take(8).forEach { e ->
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (emoji == e) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable { emoji = e }
                        ) {
                            Text(e, fontSize = 22.sp)
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    BotPalette.hexSwatches.take(6).forEach { hex ->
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
                                    width = if (colorHex == hex) 3.dp else 0.dp,
                                    color = if (colorHex == hex) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { colorHex = hex }
                        )
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name, emoji, colorHex) },
                enabled = name.trim().isNotEmpty(),
                modifier = Modifier.testTag("create_blank_bot_confirm")
            ) {
                Text("Create")
            }
        }
    )
}
