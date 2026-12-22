package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.auth.signOut
import com.example.data.BotAiService
import com.example.data.BotRepository
import com.example.data.DirectChatRepository
import com.example.ui.BotViewModel
import com.example.ui.DirectChatViewModel
import com.example.ui.UiState
import com.example.ui.screens.AiSupportChatScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BotEditorScreen
import com.example.ui.screens.ChatSimulatorScreen
import com.example.ui.screens.DirectChatScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.BotCraftTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private const val ROUTE_HOME = "home"
private const val ROUTE_CHAT = "chat/{botId}"
private const val ROUTE_EDITOR = "editor/{botId}"
private const val ROUTE_DM = "dm/{chatId}"
private const val ROUTE_AI_SUPPORT = "ai_support"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // CRITICAL: Configure Firebase App Check with launch intent before Compose UI or ViewModels.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            BotCraftTheme {
                BotCraftRoot()
            }
        }
    }
}

@Composable
private fun BotCraftRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        // Key composition & ViewModels by uid so listeners dispose cleanly on account switch/sign-out.
        key(uid) {
            AuthenticatedApp(
                uid = uid,
                displayName = user.displayName.orEmpty(),
                email = user.email.orEmpty(),
                onSignedOut = { currentUser = null }
            )
        }
    }
}

@Composable
private fun AuthenticatedApp(
    uid: String,
    displayName: String,
    email: String,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val botViewModel: BotViewModel = viewModel(
        key = "bots_$uid",
        factory = viewModelFactory {
            initializer {
                BotViewModel(
                    repository = BotRepository(context.applicationContext),
                    aiService = BotAiService()
                )
            }
        }
    )

    val directViewModel: DirectChatViewModel = viewModel(
        key = "dm_$uid",
        factory = viewModelFactory {
            initializer {
                DirectChatViewModel(
                    myUid = uid,
                    userDisplayName = displayName,
                    userEmail = email,
                    repository = DirectChatRepository(context.applicationContext),
                    aiService = BotAiService()
                )
            }
        }
    )

    val navController = rememberNavController()
    val botsState by botViewModel.botsState.collectAsStateWithLifecycle()
    val messagesState by botViewModel.messagesState.collectAsStateWithLifecycle()
    val builderState by botViewModel.builderState.collectAsStateWithLifecycle()
    val chatRuntime by botViewModel.chatRuntime.collectAsStateWithLifecycle()
    val ruleSuggestState by botViewModel.ruleSuggestState.collectAsStateWithLifecycle()
    val botToast by botViewModel.toastMessage.collectAsStateWithLifecycle()
    val isSaving by botViewModel.isSaving.collectAsStateWithLifecycle()

    val myProfile by directViewModel.myProfile.collectAsStateWithLifecycle()
    val directChatsState by directViewModel.directChatsState.collectAsStateWithLifecycle()
    val directoryState by directViewModel.directoryState.collectAsStateWithLifecycle()
    val directMessagesState by directViewModel.directMessagesState.collectAsStateWithLifecycle()
    val directAiState by directViewModel.directAiState.collectAsStateWithLifecycle()
    val aiSupportMessagesState by directViewModel.aiSupportMessagesState.collectAsStateWithLifecycle()
    val aiSupportRuntime by directViewModel.aiSupportRuntime.collectAsStateWithLifecycle()
    val dmToast by directViewModel.toastMessage.collectAsStateWithLifecycle()

    val userBots = (botsState as? UiState.Success)?.data.orEmpty()

    NavHost(
        navController = navController,
        startDestination = ROUTE_HOME
    ) {
        composable(ROUTE_HOME) {
            HomeScreen(
                myUid = uid,
                myProfile = myProfile,
                botsState = botsState,
                directChatsState = directChatsState,
                directoryState = directoryState,
                builderState = builderState,
                isSaving = isSaving,
                toastMessage = botToast ?: dmToast,
                userDisplayName = displayName,
                userEmail = email,
                onConsumeToast = {
                    botViewModel.consumeToast()
                    directViewModel.consumeToast()
                },
                onOpenAiSupport = {
                    navController.navigate(ROUTE_AI_SUPPORT)
                },
                onOpenDirectChat = { chatId ->
                    directViewModel.selectDirectChat(chatId)
                    navController.navigate("dm/$chatId")
                },
                onStartChatWithPerson = { person ->
                    directViewModel.startChatWith(person) { chatId ->
                        navController.navigate("dm/$chatId")
                    }
                },
                onOpenChat = { botId ->
                    botViewModel.selectBot(botId)
                    navController.navigate("chat/$botId")
                },
                onOpenEditor = { botId ->
                    navController.navigate("editor/$botId")
                },
                onAutoBuild = botViewModel::autoBuildBot,
                onResetBuilder = botViewModel::resetBuilder,
                onSaveBotAndOpen = { bot ->
                    botViewModel.saveBotAndOpen(bot) { newId ->
                        botViewModel.selectBot(newId)
                        navController.navigate("chat/$newId")
                    }
                },
                onCreateBlankBot = { name, emoji, colorHex ->
                    botViewModel.createBlankBot(name, emoji, colorHex) { newId ->
                        navController.navigate("editor/$newId")
                    }
                },
                onToggleActive = botViewModel::toggleBotActive,
                onDuplicateBot = { bot -> botViewModel.duplicateBot(bot) },
                onDeleteBot = { botId -> botViewModel.deleteBot(botId) },
                onSignOut = {
                    signOut(
                        credentialManager = credentialManager,
                        scope = scope,
                        onSignOutComplete = onSignedOut
                    )
                }
            )
        }

        composable(
            route = ROUTE_DM,
            arguments = listOf(navArgument("chatId") { type = NavType.StringType })
        ) { backStackEntry ->
            val chatId = backStackEntry.arguments?.getString("chatId").orEmpty()
            val chat = (directChatsState as? UiState.Success)?.data?.firstOrNull { it.id == chatId }
            LaunchedEffect(chatId) {
                directViewModel.selectDirectChat(chatId)
            }
            LaunchedEffect(chat?.id, chat?.unreadFor) {
                if (chat != null) directViewModel.markChatReadIfNeeded(chat)
            }

            DirectChatScreen(
                myUid = uid,
                chat = chat,
                messagesState = directMessagesState,
                aiState = directAiState,
                userBots = userBots,
                onBack = { navController.popBackStack() },
                onSendMessage = { text, kind ->
                    if (chat != null) directViewModel.sendDirectMessage(chat, text, kind)
                },
                onShareBot = { bot ->
                    if (chat != null) directViewModel.shareBotInDirectChat(chat, bot)
                },
                onDeleteMessage = { msgId ->
                    if (chat != null) directViewModel.deleteDirectMessage(chat.id, msgId)
                },
                onLoadSmartReplies = { msgs, force ->
                    if (chat != null) directViewModel.loadSmartReplies(chat, msgs, force)
                },
                onAssistDraft = { action, draft, msgs, onResult ->
                    if (chat != null) directViewModel.assistDraft(action, draft, chat, msgs, onResult)
                },
                onSummarize = { msgs ->
                    if (chat != null) directViewModel.summarizeChat(chat, msgs)
                },
                onDismissSummary = directViewModel::dismissDirectSummary
            )
        }

        composable(ROUTE_AI_SUPPORT) {
            AiSupportChatScreen(
                messagesState = aiSupportMessagesState,
                runtimeState = aiSupportRuntime,
                onBack = { navController.popBackStack() },
                onSendMessage = { text ->
                    directViewModel.sendAiSupportMessage(text, userBots.map { it.name })
                },
                onClearChat = directViewModel::clearAiSupportChat,
                onDismissError = directViewModel::dismissAiSupportError
            )
        }

        composable(
            route = ROUTE_CHAT,
            arguments = listOf(navArgument("botId") { type = NavType.StringType })
        ) { backStackEntry ->
            val botId = backStackEntry.arguments?.getString("botId").orEmpty()
            LaunchedEffect(botId) {
                botViewModel.selectBot(botId)
            }
            val bot = userBots.firstOrNull { it.id == botId }

            ChatSimulatorScreen(
                bot = bot,
                messagesState = messagesState,
                runtimeState = chatRuntime,
                onBack = { navController.popBackStack() },
                onOpenEditor = {
                    if (bot != null) navController.navigate("editor/${bot.id}")
                },
                onSendMessage = { text ->
                    if (bot != null) botViewModel.sendMessage(bot, text)
                },
                onDismissError = botViewModel::dismissChatError,
                onChangeMode = { mode ->
                    if (bot != null) botViewModel.setBotMode(bot, mode)
                },
                onToggleActive = {
                    if (bot != null) botViewModel.toggleBotActive(bot)
                },
                onClearChat = {
                    if (bot != null) botViewModel.clearChat(bot)
                },
                onDeleteBot = {
                    if (bot != null) {
                        botViewModel.deleteBot(bot.id) {
                            navController.popBackStack(ROUTE_HOME, inclusive = false)
                        }
                    }
                }
            )
        }

        composable(
            route = ROUTE_EDITOR,
            arguments = listOf(navArgument("botId") { type = NavType.StringType })
        ) { backStackEntry ->
            val botId = backStackEntry.arguments?.getString("botId").orEmpty()
            val bot = userBots.firstOrNull { it.id == botId }

            BotEditorScreen(
                bot = bot,
                ruleSuggestState = ruleSuggestState,
                toastMessage = botToast,
                onConsumeToast = botViewModel::consumeToast,
                onBack = { navController.popBackStack() },
                onUpdateBot = botViewModel::updateBot,
                onSaveRule = { rule ->
                    if (bot != null) botViewModel.saveRule(bot, rule)
                },
                onToggleRule = { ruleId ->
                    if (bot != null) botViewModel.toggleRule(bot, ruleId)
                },
                onDeleteRule = { ruleId ->
                    if (bot != null) botViewModel.deleteRule(bot, ruleId)
                },
                onSuggestMoreRules = {
                    if (bot != null) botViewModel.suggestMoreRules(bot)
                },
                onClearSuggestError = botViewModel::clearRuleSuggestError
            )
        }
    }
}
