package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.ZynkAiRepository
import com.example.core.AppLanguage
import com.example.core.ArabicStrings
import com.example.core.EnglishStrings
import com.example.core.LocalZynkStrings
import com.example.core.ZynkLocalSettings
import com.example.core.ZynkNotificationHelper
import com.example.core.ZynkPreferences
import com.example.core.configureAppCheck
import com.example.data.CallRecord
import com.example.data.CallStatus
import com.example.data.Conversation
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.ZynkRepository
import com.example.data.attemptAutoSignIn
import com.example.data.signOutFromZynk
import com.example.ui.screens.ActiveCallScreen
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.CallsTabScreen
import com.example.ui.screens.ChatThreadScreen
import com.example.ui.screens.ChatsHomeScreen
import com.example.ui.screens.CloudSignInWelcomeScreen
import com.example.ui.screens.ContactsTabScreen
import com.example.ui.screens.ProfileAndSettingsScreen
import com.example.ui.screens.ZynkProfileSetupScreen
import com.example.ui.theme.LocalZynkColors
import com.example.ui.theme.ZynkTheme
import com.example.ui.viewmodel.ZynkMainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

enum class ZynkTab { CHATS, CONTACTS, CALLS, PROFILE }

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        ZynkNotificationHelper.ensureChannel(this)

        setContent {
            val prefs = remember { ZynkPreferences(applicationContext) }
            val localSettings by prefs.settingsFlow.collectAsStateWithLifecycle(initialValue = ZynkLocalSettings())
            val strings = if (localSettings.language == AppLanguage.AR) ArabicStrings else EnglishStrings
            val layoutDirection = if (localSettings.language == AppLanguage.AR) LayoutDirection.Rtl else LayoutDirection.Ltr
            val scope = rememberCoroutineScope()
            val credentialManager = remember { CredentialManager.create(applicationContext) }

            var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }
            var autoSignInDone by remember { mutableStateOf(Firebase.auth.currentUser != null) }

            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    currentUser = auth.currentUser
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose { Firebase.auth.removeAuthStateListener(listener) }
            }

            LaunchedEffect(Unit) {
                if (Firebase.auth.currentUser == null) {
                    attemptAutoSignIn(
                        context = this@MainActivity,
                        credentialManager = credentialManager,
                        onAuthSuccess = { autoSignInDone = true },
                        onUnauthenticated = { autoSignInDone = true },
                        scope = scope
                    )
                } else {
                    autoSignInDone = true
                }
            }

            CompositionLocalProvider(
                LocalZynkStrings provides strings,
                LocalLayoutDirection provides layoutDirection
            ) {
                ZynkTheme(darkTheme = localSettings.darkTheme) {
                    val user = currentUser
                    if (!autoSignInDone && user == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    } else if (user == null) {
                        CloudSignInWelcomeScreen(
                            currentLanguage = localSettings.language,
                            onToggleLanguage = {
                                val next = if (localSettings.language == AppLanguage.AR) AppLanguage.EN else AppLanguage.AR
                                scope.launch { prefs.setLanguage(next) }
                            },
                            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
                        )
                    } else {
                        key(user.uid) {
                            val repository = remember(user.uid) { ZynkRepository(applicationContext) }
                            val aiRepository = remember(user.uid) { ZynkAiRepository() }
                            val vm: ZynkMainViewModel = viewModel(
                                key = user.uid,
                                factory = viewModelFactory {
                                    initializer {
                                        ZynkMainViewModel(
                                            repository = repository,
                                            aiRepository = aiRepository,
                                            prefs = prefs,
                                            currentUserId = user.uid
                                        )
                                    }
                                }
                            )
                            ZynkUserSessionGate(
                                vm = vm,
                                repository = repository,
                                localSettings = localSettings,
                                onSignedOut = {
                                    signOutFromZynk(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onBeforeFirebaseSignOut = {
                                            val profile = (vm.profileState.value as? UiState.Success)?.data
                                            if (profile != null) {
                                                vm.prepareSignOut(profile.zynkId)
                                            }
                                        },
                                        onSignOutComplete = { currentUser = null }
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ZynkUserSessionGate(
    vm: ZynkMainViewModel,
    repository: ZynkRepository,
    localSettings: ZynkLocalSettings,
    onSignedOut: () -> Unit
) {
    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val feedback by vm.feedback.collectAsStateWithLifecycle()
    val pinUnlocked by vm.pinUnlocked.collectAsStateWithLifecycle()
    val context = LocalContext.current

    when (val state = profileState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(state.message, color = MaterialTheme.colorScheme.error)
                    Button(onClick = onSignedOut) { Text(LocalZynkStrings.current.signOut) }
                }
            }
        }
        is UiState.Success -> {
            val profile = state.data
            if (profile == null) {
                ZynkProfileSetupScreen(
                    busy = busy,
                    feedback = feedback,
                    onConsumeFeedback = vm::consumeFeedback,
                    onCreateAccount = { username, bio, pass, avatar ->
                        vm.createZynkAccount(context, username, bio, pass, avatar)
                    },
                    onLoginWith8DigitId = { zynkId, pass ->
                        vm.verifyZynkIdLogin(zynkId, pass)
                    },
                    onSwitchCloudAccount = onSignedOut
                )
            } else if (localSettings.appLockEnabled && localSettings.appLockPinHash.isNotBlank() && !pinUnlocked) {
                AppLockScreen(
                    biometricEnabled = localSettings.biometricEnabled,
                    onVerifyPin = { pin -> vm.verifyPinCode(pin, localSettings.appLockPinHash) },
                    onUnlocked = vm::unlockApp
                )
            } else {
                ZynkAuthenticatedShell(
                    vm = vm,
                    repository = repository,
                    profile = profile,
                    localSettings = localSettings,
                    onSignOut = onSignedOut
                )
            }
        }
    }
}

@Composable
private fun ZynkAuthenticatedShell(
    vm: ZynkMainViewModel,
    repository: ZynkRepository,
    profile: UserProfile,
    localSettings: ZynkLocalSettings,
    onSignOut: () -> Unit
) {
    val strings = LocalZynkStrings.current
    val ext = LocalZynkColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val conversationsState by vm.conversationsState.collectAsStateWithLifecycle()
    val publicChannelsState by vm.publicChannelsState.collectAsStateWithLifecycle()
    val contactsState by vm.contactsState.collectAsStateWithLifecycle()
    val storiesState by vm.storiesState.collectAsStateWithLifecycle()
    val callsState by vm.callsState.collectAsStateWithLifecycle()
    val sessionsState by vm.sessionsState.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val feedback by vm.feedback.collectAsStateWithLifecycle()
    val lookupResult by vm.lookupResult.collectAsStateWithLifecycle()
    val translations by vm.translations.collectAsStateWithLifecycle()
    val aiSummary by vm.aiSummary.collectAsStateWithLifecycle()
    val aiEntries by vm.aiEntries.collectAsStateWithLifecycle()
    val aiLoading by vm.aiLoading.collectAsStateWithLifecycle()
    val hiddenUnlocked by vm.hiddenUnlocked.collectAsStateWithLifecycle()
    val activeCallId by vm.activeCallId.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableStateOf(ZynkTab.CHATS) }
    var openChatId by rememberSaveable { mutableStateOf<String?>(null) }
    var openAiAssistant by rememberSaveable { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val shellScope = rememberCoroutineScope()

    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Online presence observer
    DisposableEffect(lifecycleOwner, profile.zynkId) {
        val obs = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> shellScope.launch { repository.updateOnlineStatus(profile.zynkId, true) }
                Lifecycle.Event.ON_STOP -> shellScope.launch { repository.updateOnlineStatus(profile.zynkId, false) }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    // Feedback snackbar
    LaunchedEffect(feedback) {
        val msg = feedback
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.consumeFeedback()
        }
    }

    val conversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val publicChannels = (publicChannelsState as? UiState.Success)?.data.orEmpty()
    val contacts = (contactsState as? UiState.Success)?.data.orEmpty()
    val calls = (callsState as? UiState.Success)?.data.orEmpty()
    val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()

    // Incoming ringing call detection & notification
    var alertedCallIds by remember { mutableStateOf(setOf<String>()) }
    val incomingRingingCall = calls.firstOrNull {
        CallStatus.fromRaw(it.status) == CallStatus.RINGING && it.callerUid != profile.uid
    }
    LaunchedEffect(incomingRingingCall?.id) {
        val c = incomingRingingCall
        if (c != null && c.id !in alertedCallIds) {
            alertedCallIds = alertedCallIds + c.id
            if (localSettings.notificationsEnabled) {
                ZynkNotificationHelper.showIncomingAlert(
                    context = context,
                    title = "${c.callerName} • Zynk",
                    body = strings.callVideo,
                    id = c.id.hashCode()
                )
            }
        }
    }

    val displayedCall: CallRecord? = remember(calls, activeCallId, incomingRingingCall) {
        when {
            activeCallId != null -> calls.firstOrNull { it.id == activeCallId }
            incomingRingingCall != null -> incomingRingingCall
            else -> null
        }
    }

    // Full-screen Active Call Overlay
    if (displayedCall != null) {
        BackHandler {
            vm.setActiveCallId(null)
        }
        ActiveCallScreen(
            call = displayedCall,
            myUid = profile.uid,
            onUpdateCallState = { status, dur, qual -> vm.updateCallState(displayedCall.id, status, dur, qual) },
            onClose = { vm.setActiveCallId(null) }
        )
        return
    }

    // Full-screen Zynk Gemini AI Assistant
    if (openAiAssistant) {
        BackHandler { openAiAssistant = false }
        AiAssistantScreen(
            entries = aiEntries,
            isLoading = aiLoading,
            onSendPrompt = vm::sendAiAssistantPrompt,
            onBack = { openAiAssistant = false }
        )
        return
    }

    // Full-screen Chat Thread
    val currentConversation: Conversation? = remember(openChatId, conversations, publicChannels) {
        val id = openChatId ?: return@remember null
        conversations.firstOrNull { it.id == id } ?: publicChannels.firstOrNull { it.id == id }
    }
    if (currentConversation != null) {
        BackHandler {
            vm.setTyping(currentConversation, false)
            openChatId = null
        }
        val msgFlow = remember(currentConversation.id, currentConversation.publicChannel) {
            vm.observeMessages(currentConversation.id, currentConversation.publicChannel)
        }
        val messagesState by msgFlow.collectAsStateWithLifecycle(initialValue = UiState.Loading)

        ChatThreadScreen(
            profile = profile,
            conversation = currentConversation,
            allConversations = conversations,
            contacts = contacts,
            messagesState = messagesState,
            wallpaper = localSettings.wallpaper,
            dataSaver = localSettings.dataSaverEnabled,
            autoTranslateEnabled = localSettings.autoTranslateEnabled,
            autoTranslateTarget = localSettings.autoTranslateTarget,
            translations = translations,
            aiSummary = aiSummary,
            onClearAiSummary = vm::clearAiSummary,
            onSendMessage = { type, body, peerPubKey, mediaPayload, mediaLabel, replyToId, replyPreview, delaySec ->
                vm.sendMessage(
                    context = context,
                    conversation = currentConversation,
                    sender = profile,
                    type = type,
                    body = body,
                    peerPublicKeyBase64 = peerPubKey,
                    mediaPayload = mediaPayload,
                    mediaLabel = mediaLabel,
                    replyToMsgId = replyToId,
                    replyPreview = replyPreview,
                    delaySeconds = delaySec
                )
            },
            onTypingChanged = { typing -> vm.setTyping(currentConversation, typing) },
            onEditMessage = { msgId, newBody -> vm.editMessage(currentConversation.id, msgId, newBody) },
            onDeleteForAll = { msgId -> vm.deleteMessageForAll(currentConversation.id, msgId) },
            onToggleReaction = { msg, emoji -> vm.toggleReaction(currentConversation.id, msg, emoji) },
            onMarkRead = { msgs -> vm.markRead(currentConversation.id, msgs, profile.readReceiptsEnabled) },
            onSetDisappearingTimer = { sec -> vm.setDisappearingTimer(currentConversation.id, sec) },
            onTranslateMessage = { msgId, text, target -> vm.translateMessage(msgId, text, target) },
            onSummarize = vm::summarizeMessages,
            onToggleContactVerified = vm::setContactVerified,
            onBlockUser = { targetUid -> vm.toggleBlock(targetUid, profile.blockedUids) },
            onReportUser = vm::reportUser,
            onStartCall = { type ->
                vm.startCall(profile, currentConversation.memberUids, type) { callId ->
                    vm.setActiveCallId(callId)
                }
            },
            onBack = {
                vm.setTyping(currentConversation, false)
                openChatId = null
            }
        )
        return
    }

    // Main 4-Tab Adaptive Shell
    val navItems = listOf(
        Triple(ZynkTab.CHATS, strings.tabChats, Icons.AutoMirrored.Filled.Chat),
        Triple(ZynkTab.CONTACTS, strings.tabContacts, Icons.Default.Contacts),
        Triple(ZynkTab.CALLS, strings.tabCalls, Icons.Default.Call),
        Triple(ZynkTab.PROFILE, strings.tabProfile, Icons.Default.Person)
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.navigationBarsPadding()
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        navItems.forEach { (tab, label, icon) ->
                            NavigationBarItem(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = ext.cardAltBackground
                                ),
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .statusBarsPadding()
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.height(16.dp))
                        navItems.forEach { (tab, label, icon) ->
                            NavigationRailItem(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (selectedTab) {
                        ZynkTab.CHATS -> ChatsHomeScreen(
                            profile = profile,
                            conversationsState = conversationsState,
                            publicChannelsState = publicChannelsState,
                            contacts = contacts,
                            storiesState = storiesState,
                            sessions = sessions,
                            hiddenUnlocked = hiddenUnlocked,
                            onUnlockHidden = vm::unlockHiddenChats,
                            onOpenChat = { id -> openChatId = id },
                            onOpenAiAssistant = { openAiAssistant = true },
                            onOpenContactChat = { contact, secret ->
                                vm.openDirectOrSecretChat(profile, contact, secret) { chatId ->
                                    openChatId = chatId
                                }
                            },
                            onCreateGroupOrChannel = { title, desc, members, isChan, isPub ->
                                vm.createGroupOrChannel(title, desc, members, isChan, isPub) { chatId ->
                                    openChatId = chatId
                                }
                            },
                            onJoinPublicChannel = { chan ->
                                vm.joinChannel(chan.id, chan.memberUids) { chatId ->
                                    openChatId = chatId
                                }
                            },
                            onTogglePin = { conv -> vm.toggleChatFlag(conv, "pinnedByUids", conv.pinnedByUids) },
                            onToggleArchive = { conv -> vm.toggleChatFlag(conv, "archivedByUids", conv.archivedByUids) },
                            onToggleHide = { conv -> vm.toggleChatFlag(conv, "hiddenByUids", conv.hiddenByUids) },
                            onPublishStory = { caption, media, grad -> vm.publishStory(profile, caption, media, grad) },
                            onViewStory = vm::markStoryViewed,
                            onAcknowledgeSession = vm::acknowledgeSessionAlert
                        )

                        ZynkTab.CONTACTS -> ContactsTabScreen(
                            profile = profile,
                            contactsState = contactsState,
                            lookupResult = lookupResult,
                            busy = busy,
                            onLookupId = vm::lookupByZynkId,
                            onAddContact = { entry -> vm.addContact(profile, entry) },
                            onOpenChat = { contact, secret ->
                                vm.openDirectOrSecretChat(profile, contact, secret) { chatId ->
                                    openChatId = chatId
                                }
                            },
                            onStartCall = { contact, callType ->
                                vm.startCall(profile, listOf(profile.uid, contact.contactUid), callType) { callId ->
                                    vm.setActiveCallId(callId)
                                }
                            },
                            onToggleVerified = vm::setContactVerified,
                            onBlockUser = { targetUid -> vm.toggleBlock(targetUid, profile.blockedUids) },
                            onReportUser = vm::reportUser,
                            onShareFeedback = { msg -> shellScope.launch { snackbarHostState.showSnackbar(msg) } }
                        )

                        ZynkTab.CALLS -> CallsTabScreen(
                            profile = profile,
                            contacts = contacts,
                            callsState = callsState,
                            onStartGroupCall = { uids, callType ->
                                vm.startCall(profile, (uids + profile.uid).distinct(), callType) { callId ->
                                    vm.setActiveCallId(callId)
                                }
                            },
                            onOpenCall = { callId -> vm.setActiveCallId(callId) }
                        )

                        ZynkTab.PROFILE -> ProfileAndSettingsScreen(
                            profile = profile,
                            localSettings = localSettings,
                            sessions = sessions,
                            onUpdateProfile = { name, bio, avatar ->
                                vm.updateProfile(profile.zynkId, name, bio, avatar)
                            },
                            onChangePassword = { oldP, newP ->
                                vm.changePassword(oldP, newP, profile.passwordHash)
                            },
                            onConfigureAppLock = vm::configureAppLock,
                            onSetDarkTheme = vm::setThemeDark,
                            onSetLanguage = vm::setLanguage,
                            onSetWallpaper = vm::setWallpaper,
                            onSetAutoTranslate = vm::setAutoTranslate,
                            onSetDataSaver = { enabled -> vm.setDataSaver(enabled, profile.zynkId) },
                            onUpdatePrivacy = { lastSeen, av, callsPriv, rr, autoEn, autoMsg ->
                                vm.updatePrivacy(profile.zynkId, lastSeen, av, callsPriv, rr, autoEn, autoMsg)
                            },
                            onRevokeSession = vm::revokeSession,
                            onBuildBackupJson = { vm.buildBackupJson(profile.zynkId) },
                            onShowMessage = { msg -> shellScope.launch { snackbarHostState.showSnackbar(msg) } },
                            onSignOut = onSignOut,
                            onDeleteAccount = {
                                vm.deleteAccount(profile.zynkId, onSignOut)
                            }
                        )
                    }
                }
            }
        }
    }
}
