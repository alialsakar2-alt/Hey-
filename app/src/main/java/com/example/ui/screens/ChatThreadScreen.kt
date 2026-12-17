package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Forward
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.core.CryptoEngine
import com.example.core.LocalZynkStrings
import com.example.core.MediaHelper
import com.example.core.VoiceNotePlayer
import com.example.core.VoiceNoteRecorder
import com.example.data.CallType
import com.example.data.Conversation
import com.example.data.ConversationType
import com.example.data.DeliveryStatus
import com.example.data.MessageType
import com.example.data.UiState
import com.example.data.UserContact
import com.example.data.UserProfile
import com.example.data.ZynkMessage
import com.example.data.formatZynkId
import com.example.ui.components.SafetyNumberDialog
import com.example.ui.components.ZynkAvatar
import com.example.ui.theme.ChatWallpaper
import com.example.ui.theme.LocalZynkColors
import com.example.ui.theme.ZynkCyan
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatThreadScreen(
    profile: UserProfile,
    conversation: Conversation,
    allConversations: List<Conversation>,
    contacts: List<UserContact>,
    messagesState: UiState<List<ZynkMessage>>,
    wallpaper: ChatWallpaper,
    dataSaver: Boolean,
    autoTranslateEnabled: Boolean,
    autoTranslateTarget: String,
    translations: Map<String, String>,
    aiSummary: String?,
    onClearAiSummary: () -> Unit,
    onSendMessage: (
        type: MessageType,
        body: String,
        peerPubKey: String,
        mediaPayload: String,
        mediaLabel: String,
        replyToId: String,
        replyPreview: String,
        delaySeconds: Long
    ) -> Unit,
    onTypingChanged: (Boolean) -> Unit,
    onEditMessage: (String, String) -> Unit,
    onDeleteForAll: (String) -> Unit,
    onToggleReaction: (ZynkMessage, String) -> Unit,
    onMarkRead: (List<ZynkMessage>) -> Unit,
    onSetDisappearingTimer: (Long) -> Unit,
    onTranslateMessage: (String, String, String) -> Unit,
    onSummarize: (List<ZynkMessage>) -> Unit,
    onToggleContactVerified: (String, Boolean) -> Unit,
    onBlockUser: (String) -> Unit,
    onReportUser: (String, String, String, String) -> Unit,
    onStartCall: (CallType) -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalZynkStrings.current
    val ext = LocalZynkColors.current
    val context = LocalContext.current
    val listState = rememberLazyListState()

    val convType = ConversationType.fromRaw(conversation.type)
    val isSecret = convType == ConversationType.SECRET
    val peerUid = conversation.memberUids.firstOrNull { it != profile.uid }.orEmpty()
    val peerContact = contacts.firstOrNull { it.contactUid == peerUid }
    val peerPubKey = peerContact?.publicKeyBase64.orEmpty()

    var inputText by remember { mutableStateOf("") }
    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showMenu by remember { mutableStateOf(false) }
    var showAttachSheet by remember { mutableStateOf(false) }
    var showStickerBar by remember { mutableStateOf(false) }
    var showTimerDialog by remember { mutableStateOf(false) }
    var showSafetyDialog by remember { mutableStateOf(false) }
    var showContactShareDialog by remember { mutableStateOf(false) }
    var scheduledDelaySec by remember { mutableStateOf(0L) }
    var replyTarget by remember { mutableStateOf<ZynkMessage?>(null) }
    var editingMessage by remember { mutableStateOf<ZynkMessage?>(null) }
    var actionMessage by remember { mutableStateOf<ZynkMessage?>(null) }
    var forwardingMessage by remember { mutableStateOf<ZynkMessage?>(null) }

    val voiceRecorder = remember { VoiceNoteRecorder(context) }
    var isRecording by remember { mutableStateOf(false) }
    var playingMsgId by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            voiceRecorder.stopAndDiscard()
            VoiceNotePlayer.stop()
            onTypingChanged(false)
        }
    }

    LaunchedEffect(inputText) {
        if (inputText.isNotBlank()) {
            onTypingChanged(true)
            delay(1800L)
            onTypingChanged(false)
        } else {
            onTypingChanged(false)
        }
    }

    val rawMessages = (messagesState as? UiState.Success)?.data.orEmpty()
    val resolvedMessages = remember(rawMessages, peerPubKey, profile.uid) {
        rawMessages.map { msg ->
            if (msg.type == MessageType.ENCRYPTED.name && msg.ciphertext.isNotBlank()) {
                val decoded = CryptoEngine.decryptMessage(
                    context = context,
                    myUid = profile.uid,
                    peerPublicKeyBase64 = peerPubKey,
                    chatId = conversation.id,
                    ciphertextB64 = msg.ciphertext,
                    ivB64 = msg.iv
                )
                msg.copy(body = decoded)
            } else msg
        }
    }

    val visibleMessages = remember(resolvedMessages, searchQuery) {
        if (searchQuery.isBlank()) resolvedMessages
        else resolvedMessages.filter { it.body.contains(searchQuery, ignoreCase = true) }
    }

    LaunchedEffect(rawMessages.size) {
        if (rawMessages.isNotEmpty()) {
            if (profile.uid in conversation.memberUids) {
                onMarkRead(rawMessages)
            }
            listState.animateScrollToItem((visibleMessages.size - 1).coerceAtLeast(0))
        }
    }

    LaunchedEffect(rawMessages.size, autoTranslateEnabled) {
        if (autoTranslateEnabled) {
            resolvedMessages.takeLast(5).forEach { m ->
                if (m.senderUid != profile.uid && m.body.isNotBlank() && m.id !in translations) {
                    onTranslateMessage(m.id, m.body, autoTranslateTarget)
                }
            }
        }
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            val b64 = MediaHelper.uriToCompressedBase64(context, uri, dataSaver)
            if (b64 != null) {
                onSendMessage(MessageType.IMAGE, "", peerPubKey, b64, "Photo", "", "", 0L)
            }
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val pair = MediaHelper.readSmallFileAsBase64(context, uri)
            if (pair != null) {
                onSendMessage(MessageType.FILE, pair.first, peerPubKey, pair.second, pair.first, "", "", 0L)
            }
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            isRecording = voiceRecorder.startRecording()
        }
    }

    @SuppressLint("MissingPermission")
    fun sendCurrentLocation() {
        val client = LocationServices.getFusedLocationProviderClient(context)
        client.lastLocation.addOnSuccessListener { loc ->
            val coords = if (loc != null) {
                "Lat ${"%.5f".format(loc.latitude)}, Lng ${"%.5f".format(loc.longitude)}"
            } else {
                "Location pinned via Zynk GPS"
            }
            onSendMessage(MessageType.LOCATION, coords, peerPubKey, "", "Live Location", "", "", 0L)
        }.addOnFailureListener {
            onSendMessage(MessageType.LOCATION, "Location pinned via Zynk", peerPubKey, "", "Live Location", "", "", 0L)
        }
    }

    val locationPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) sendCurrentLocation()
    }

    val isTyping = conversation.typingUids.any { it != profile.uid }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ext.cardBorder),
                modifier = Modifier.statusBarsPadding()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.primary)
                        }
                        ZynkAvatar(
                            name = conversation.title.ifBlank { "Chat" },
                            avatarBase64 = peerContact?.avatarData.orEmpty(),
                            size = 40.dp,
                            verified = peerContact?.verified == true || isSecret
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (isSecret) {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = ext.secretBadge, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                Text(
                                    text = conversation.title.ifBlank { "Chat" },
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = when {
                                    isTyping -> strings.typingIndicator
                                    conversation.disappearingSeconds > 0 -> "⏱ ${conversation.disappearingSeconds}s • ${strings.onlineNow}"
                                    else -> "${conversation.memberUids.size} members"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isTyping) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onStartCall(if (convType == ConversationType.GROUP) CallType.GROUP_AUDIO else CallType.AUDIO) }) {
                            Icon(Icons.Default.Call, contentDescription = strings.callAudio, tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { onStartCall(if (convType == ConversationType.GROUP) CallType.GROUP_VIDEO else CallType.VIDEO) }) {
                            Icon(Icons.Default.Videocam, contentDescription = strings.callVideo, tint = MaterialTheme.colorScheme.primary)
                        }
                        Box {
                            IconButton(onClick = { showMenu = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "More")
                            }
                            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Search in chat") },
                                    leadingIcon = { Icon(Icons.Default.Search, null) },
                                    onClick = {
                                        searchVisible = !searchVisible
                                        showMenu = false
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.aiSummarize) },
                                    leadingIcon = { Icon(Icons.Default.AutoAwesome, null) },
                                    onClick = {
                                        onSummarize(resolvedMessages)
                                        showMenu = false
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.disappearingMessages) },
                                    leadingIcon = { Icon(Icons.Default.Timer, null) },
                                    onClick = {
                                        showTimerDialog = true
                                        showMenu = false
                                    }
                                )
                                if (peerContact != null) {
                                    DropdownMenuItem(
                                        text = { Text(strings.verifySafetyNumber) },
                                        leadingIcon = { Icon(Icons.Default.VerifiedUser, null) },
                                        onClick = {
                                            showSafetyDialog = true
                                            showMenu = false
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (peerUid in profile.blockedUids) strings.unblockUser else strings.blockUser) },
                                        leadingIcon = { Icon(Icons.Default.Block, null) },
                                        onClick = {
                                            onBlockUser(peerUid)
                                            showMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = searchVisible) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search messages...") },
                            singleLine = true,
                            trailingIcon = {
                                IconButton(onClick = { searchQuery = ""; searchVisible = false }) {
                                    Icon(Icons.Default.Close, contentDescription = "Close search")
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }

                    if (isSecret) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ext.secretBadge.copy(alpha = 0.14f))
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "🔒 ${strings.secretChatBanner}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.secretBadge
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ext.cardBorder),
                modifier = Modifier.navigationBarsPadding()
            ) {
                Column {
                    if (replyTarget != null || editingMessage != null || scheduledDelaySec > 0L) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ext.cardBackground)
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when {
                                    editingMessage != null -> "✏️ Editing: ${editingMessage!!.body.take(40)}"
                                    replyTarget != null -> "↩️ ${replyTarget!!.senderName}: ${replyTarget!!.body.take(40)}"
                                    else -> "⏰ Scheduled send in ${scheduledDelaySec}s"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = {
                                replyTarget = null
                                editingMessage = null
                                scheduledDelaySec = 0L
                            }) {
                                Icon(Icons.Default.Close, contentDescription = "Cancel", modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    AnimatedVisibility(visible = showStickerBar) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            listOf("🚀", "🔒", "🔥", "❤️", "😂", "👏", "✨", "🛡️", "👋", "🎉").forEach { sticker ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = ext.cardBackground,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            onSendMessage(MessageType.STICKER, sticker, peerPubKey, "", "Sticker", "", "", 0L)
                                            showStickerBar = false
                                        }
                                ) {
                                    Text(sticker, fontSize = 26.sp, modifier = Modifier.padding(10.dp))
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { showAttachSheet = true }) {
                            Icon(Icons.Default.AttachFile, contentDescription = "Attach", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { showStickerBar = !showStickerBar }) {
                            Icon(Icons.Default.EmojiEmotions, contentDescription = strings.sendSticker, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = {
                                Text(
                                    text = if (isRecording) "Recording voice..." else strings.typeMessageHint,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            singleLine = false,
                            maxLines = 4,
                            shape = RoundedCornerShape(22.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = ext.cardBackground,
                                unfocusedContainerColor = ext.cardBackground,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = ext.cardBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_message_input")
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        if (inputText.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    val txt = inputText.trim()
                                    if (editingMessage != null) {
                                        onEditMessage(editingMessage!!.id, txt)
                                        editingMessage = null
                                    } else {
                                        onSendMessage(
                                            MessageType.TEXT,
                                            txt,
                                            peerPubKey,
                                            "",
                                            "",
                                            replyTarget?.id.orEmpty(),
                                            replyTarget?.body?.take(60).orEmpty(),
                                            scheduledDelaySec
                                        )
                                        replyTarget = null
                                        scheduledDelaySec = 0L
                                    }
                                    inputText = ""
                                },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .testTag("chat_send_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = MaterialTheme.colorScheme.onPrimary)
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    if (isRecording) {
                                        isRecording = false
                                        val b64 = voiceRecorder.stopAndEncodeBase64()
                                        if (b64 != null) {
                                            onSendMessage(MessageType.VOICE, "Voice message", peerPubKey, b64, "Voice note", "", "", 0L)
                                        }
                                    } else {
                                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            isRecording = voiceRecorder.startRecording()
                                        } else {
                                            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (isRecording) ext.destructiveRed else ext.cardAltBackground)
                                    .testTag("voice_record_button")
                            ) {
                                Icon(
                                    imageVector = if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                                    contentDescription = strings.voiceNoteHold,
                                    tint = if (isRecording) Color.White else MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(wallpaper.gradientTop, wallpaper.gradientBottom)))
                .padding(innerPadding)
        ) {
            when (messagesState) {
                is UiState.Loading -> {
                    CircularProgressIndicator(Modifier.align(Alignment.Center))
                }
                is UiState.Error -> {
                    Text(
                        text = messagesState.message,
                        color = ext.destructiveRed,
                        modifier = Modifier.align(Alignment.Center).padding(16.dp)
                    )
                }
                is UiState.Success -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(visibleMessages, key = { it.id }) { msg ->
                            val isMine = msg.senderUid == profile.uid
                            MessageBubble(
                                message = msg,
                                isMine = isMine,
                                translatedText = translations[msg.id],
                                isPlayingVoice = playingMsgId == msg.id,
                                onPlayVoice = {
                                    if (playingMsgId == msg.id) {
                                        VoiceNotePlayer.stop()
                                        playingMsgId = null
                                    } else {
                                        playingMsgId = msg.id
                                        VoiceNotePlayer.playBase64(context, msg.mediaPayload) {
                                            playingMsgId = null
                                        }
                                    }
                                },
                                onLongPress = { actionMessage = msg }
                            )
                        }
                    }
                }
            }
        }
    }

    // Attachment Sheet
    if (showAttachSheet) {
        ModalBottomSheet(onDismissRequest = { showAttachSheet = false }, containerColor = ext.cardBackground) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AttachOptionRow(Icons.Default.Image, strings.shareImage) {
                    showAttachSheet = false
                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                AttachOptionRow(Icons.Default.AttachFile, strings.shareFile) {
                    showAttachSheet = false
                    filePicker.launch(arrayOf("*/*"))
                }
                AttachOptionRow(Icons.Default.LocationOn, strings.shareLocation) {
                    showAttachSheet = false
                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    if (granted) sendCurrentLocation()
                    else locationPermLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                }
                AttachOptionRow(Icons.Default.Person, strings.shareContact) {
                    showAttachSheet = false
                    showContactShareDialog = true
                }
                AttachOptionRow(Icons.Default.Schedule, "${strings.scheduleMessage} (+15s)") {
                    showAttachSheet = false
                    scheduledDelaySec = 15L
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    // Message Action Sheet (Reply, Edit, React, Translate, Forward, Delete)
    actionMessage?.let { msg ->
        ModalBottomSheet(onDismissRequest = { actionMessage = null }, containerColor = ext.cardBackground) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    listOf("❤️", "👍", "🔥", "😂", "😮", "🙏").forEach { emoji ->
                        Text(
                            text = emoji,
                            fontSize = 26.sp,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    onToggleReaction(msg, emoji)
                                    actionMessage = null
                                }
                                .padding(8.dp)
                        )
                    }
                }
                AttachOptionRow(Icons.AutoMirrored.Filled.Reply, strings.replyAction) {
                    replyTarget = msg
                    actionMessage = null
                }
                if (msg.body.isNotBlank()) {
                    AttachOptionRow(Icons.Default.Translate, strings.translateMessage) {
                        onTranslateMessage(msg.id, msg.body, autoTranslateTarget)
                        actionMessage = null
                    }
                }
                AttachOptionRow(Icons.Default.Forward, strings.forwardAction) {
                    forwardingMessage = msg
                    actionMessage = null
                }
                if (msg.senderUid == profile.uid && !msg.deletedForAll && msg.type == MessageType.TEXT.name) {
                    AttachOptionRow(Icons.Default.Edit, strings.editAction) {
                        editingMessage = msg
                        inputText = msg.body
                        actionMessage = null
                    }
                }
                if (msg.senderUid == profile.uid && !msg.deletedForAll) {
                    AttachOptionRow(Icons.Default.Delete, strings.deleteForAllAction, tint = ext.destructiveRed) {
                        onDeleteForAll(msg.id)
                        actionMessage = null
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    // Forward Dialog
    forwardingMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { forwardingMessage = null },
            containerColor = ext.cardBackground,
            title = { Text(strings.forwardAction) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    allConversations.filter { it.id != conversation.id }.take(6).forEach { target ->
                        TextButton(
                            onClick = {
                                onSendMessage(MessageType.TEXT, "↪️ ${msg.body}", peerPubKey, "", "", "", "", 0L)
                                forwardingMessage = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(target.title.ifBlank { "Chat" })
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { forwardingMessage = null }) { Text("Close") } }
        )
    }

    // Contact Share Picker
    if (showContactShareDialog) {
        AlertDialog(
            onDismissRequest = { showContactShareDialog = false },
            containerColor = ext.cardBackground,
            title = { Text(strings.shareContact) },
            text = {
                Column {
                    if (contacts.isEmpty()) Text(strings.noContactsEmpty)
                    contacts.forEach { c ->
                        TextButton(onClick = {
                            onSendMessage(
                                MessageType.CONTACT,
                                "${c.username} • ID: ${formatZynkId(c.zynkId)}",
                                peerPubKey,
                                "",
                                c.username,
                                "",
                                "",
                                0L
                            )
                            showContactShareDialog = false
                        }) {
                            Text("${c.username} (${formatZynkId(c.zynkId)})")
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showContactShareDialog = false }) { Text("Close") } }
        )
    }

    // Disappearing Messages Timer Dialog
    if (showTimerDialog) {
        AlertDialog(
            onDismissRequest = { showTimerDialog = false },
            containerColor = ext.cardBackground,
            title = { Text(strings.disappearingMessages) },
            text = {
                Column {
                    listOf(0L to "Off", 30L to "30 seconds", 300L to "5 minutes", 3600L to "1 hour", 86400L to "24 hours").forEach { (sec, label) ->
                        TextButton(
                            onClick = {
                                onSetDisappearingTimer(sec)
                                showTimerDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showTimerDialog = false }) { Text("Close") } }
        )
    }

    // AI Summary Dialog
    aiSummary?.let { summary ->
        AlertDialog(
            onDismissRequest = onClearAiSummary,
            containerColor = ext.cardBackground,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.aiSummarize)
                }
            },
            text = { Text(summary, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = { TextButton(onClick = onClearAiSummary) { Text("OK") } }
        )
    }

    if (showSafetyDialog && peerContact != null) {
        SafetyNumberDialog(
            contact = peerContact,
            onToggleVerified = { onToggleContactVerified(peerContact.contactUid, it) },
            onDismiss = { showSafetyDialog = false }
        )
    }
}

@Composable
private fun AttachOptionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint)
        Spacer(modifier = Modifier.width(12.dp))
        Text(label, color = if (tint == MaterialTheme.colorScheme.primary) MaterialTheme.colorScheme.onSurface else tint)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: ZynkMessage,
    isMine: Boolean,
    translatedText: String?,
    isPlayingVoice: Boolean,
    onPlayVoice: () -> Unit,
    onLongPress: () -> Unit
) {
    val ext = LocalZynkColors.current
    val strings = LocalZynkStrings.current
    val msgType = MessageType.fromRaw(message.type)
    val timeText = remember(message.createdAt) {
        message.createdAt?.toDate()?.let { SimpleDateFormat("HH:mm", Locale.getDefault()).format(it) } ?: ""
    }
    val bubbleColor = if (isMine) ext.outgoingBubble else ext.incomingBubble
    val contentColor = if (isMine || ext.isDark) Color.White else MaterialTheme.colorScheme.onSurface

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        if (msgType == MessageType.STICKER && !message.deletedForAll) {
            Text(
                text = message.body,
                fontSize = 44.sp,
                modifier = Modifier
                    .combinedClickable(onClick = {}, onLongClick = onLongPress)
                    .padding(4.dp)
            )
        } else {
            Surface(
                shape = RoundedCornerShape(
                    topStart = 18.dp,
                    topEnd = 18.dp,
                    bottomStart = if (isMine) 18.dp else 4.dp,
                    bottomEnd = if (isMine) 4.dp else 18.dp
                ),
                color = bubbleColor,
                border = if (!isMine) BorderStroke(1.dp, ext.cardBorder) else null,
                modifier = Modifier
                    .widthIn(max = 300.dp)
                    .combinedClickable(onClick = {}, onLongClick = onLongPress)
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    if (!isMine) {
                        Text(
                            text = message.senderName,
                            style = MaterialTheme.typography.labelSmall,
                            color = ZynkCyan,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (message.replyPreview.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.Black.copy(alpha = 0.22f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Text(
                                text = "↩️ ${message.replyPreview}",
                                style = MaterialTheme.typography.bodySmall,
                                color = contentColor.copy(alpha = 0.85f),
                                modifier = Modifier.padding(6.dp)
                            )
                        }
                    }

                    if (message.deletedForAll) {
                        Text(
                            text = "🚫 Message deleted",
                            style = MaterialTheme.typography.bodyMedium,
                            fontStyle = FontStyle.Italic,
                            color = contentColor.copy(alpha = 0.7f)
                        )
                    } else {
                        when (msgType) {
                            MessageType.IMAGE -> {
                                val bmp = remember(message.mediaPayload) { MediaHelper.decodeBase64Bitmap(message.mediaPayload) }
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(190.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                }
                            }
                            MessageType.VOICE -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(onClick = onPlayVoice)
                                        .padding(vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isPlayingVoice) Icons.Default.Stop else Icons.Default.PlayArrow,
                                        contentDescription = "Play voice",
                                        tint = ZynkCyan
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("ılıllı Voice Note", color = contentColor, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            MessageType.FILE -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.AttachFile, contentDescription = null, tint = ZynkCyan)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(message.mediaLabel.ifBlank { message.body }, color = contentColor)
                                }
                            }
                            MessageType.LOCATION -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = ZynkCyan)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(message.body, color = contentColor)
                                }
                            }
                            MessageType.CONTACT -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Person, contentDescription = null, tint = ZynkCyan)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(message.body, color = contentColor)
                                }
                            }
                            else -> {
                                Text(
                                    text = message.body,
                                    color = contentColor,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }

                        if (!translatedText.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.Black.copy(alpha = 0.22f)
                            ) {
                                Text(
                                    text = "${strings.translatedLabel} $translatedText",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ZynkCyan,
                                    modifier = Modifier.padding(6.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.End)
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (msgType == MessageType.ENCRYPTED) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = ext.secretBadge, modifier = Modifier.size(11.dp))
                        }
                        if (message.edited) {
                            Text("edited", style = MaterialTheme.typography.labelSmall, color = contentColor.copy(alpha = 0.65f))
                        }
                        Text(timeText, style = MaterialTheme.typography.labelSmall, color = contentColor.copy(alpha = 0.7f))
                        if (isMine) {
                            val isRead = message.status == DeliveryStatus.READ.name
                            Icon(
                                imageVector = Icons.Default.DoneAll,
                                contentDescription = message.status,
                                tint = if (isRead) ZynkCyan else contentColor.copy(alpha = 0.65f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }

        if (message.reactions.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(top = 2.dp, start = 6.dp, end = 6.dp)
            ) {
                message.reactions.values.groupingBy { it }.eachCount().forEach { (emoji, count) ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ext.cardBackground,
                        border = BorderStroke(1.dp, ext.cardBorder)
                    ) {
                        Text(
                            text = if (count > 1) "$emoji $count" else emoji,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}
