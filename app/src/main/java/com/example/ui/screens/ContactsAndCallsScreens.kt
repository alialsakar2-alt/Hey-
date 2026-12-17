package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.CallMade
import androidx.compose.material.icons.filled.CallMissed
import androidx.compose.material.icons.filled.CallReceived
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.LocalZynkStrings
import com.example.data.CallRecord
import com.example.data.CallStatus
import com.example.data.CallType
import com.example.data.UiState
import com.example.data.UserContact
import com.example.data.UserProfile
import com.example.data.ZynkDirectoryEntry
import com.example.data.formatZynkId
import com.example.ui.components.SafetyNumberDialog
import com.example.ui.components.ShareZynkIdDialog
import com.example.ui.components.ZynkAvatar
import com.example.ui.components.ZynkCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZynkColors
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun ContactsTabScreen(
    profile: UserProfile,
    contactsState: UiState<List<UserContact>>,
    lookupResult: ZynkDirectoryEntry?,
    busy: Boolean,
    onLookupId: (String) -> Unit,
    onAddContact: (ZynkDirectoryEntry) -> Unit,
    onOpenChat: (UserContact, Boolean) -> Unit,
    onStartCall: (UserContact, CallType) -> Unit,
    onToggleVerified: (String, Boolean) -> Unit,
    onBlockUser: (String) -> Unit,
    onReportUser: (String, String, String, String) -> Unit,
    onShareFeedback: (String) -> Unit
) {
    val strings = LocalZynkStrings.current
    val ext = LocalZynkColors.current
    var searchId by remember { mutableStateOf("") }
    var showShareId by remember { mutableStateOf(false) }
    var verifyingContact by remember { mutableStateOf<UserContact?>(null) }
    var reportingContact by remember { mutableStateOf<UserContact?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.tabContacts, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = { showShareId = true }) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(formatZynkId(profile.zynkId), fontFamily = JetBrainsMonoFontFamily)
                }
            }
        }

        // Add by 8-Digit ID card
        item {
            ZynkCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.addBy8DigitId, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ZynkInputField(
                            value = searchId,
                            onValueChange = { searchId = it.filter { c -> c.isDigit() }.take(8) },
                            label = strings.enter8DigitId,
                            keyboardType = KeyboardType.Number,
                            modifier = Modifier.weight(1f),
                            testTag = "lookup_8digit_input"
                        )
                        Button(
                            onClick = { if (searchId.length == 8) onLookupId(searchId) },
                            enabled = searchId.length == 8 && !busy,
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("lookup_8digit_button")
                        ) {
                            Icon(Icons.Default.Search, contentDescription = "Lookup")
                        }
                    }

                    lookupResult?.let { entry ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ext.cardAltBackground,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ZynkAvatar(name = entry.username, avatarBase64 = entry.avatarData, size = 44.dp, online = entry.online)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.username, style = MaterialTheme.typography.titleSmall)
                                    Text(formatZynkId(entry.zynkId), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                }
                                Button(onClick = { onAddContact(entry) }) {
                                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Add")
                                }
                            }
                        }
                    }
                }
            }
        }

        when (contactsState) {
            is UiState.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> item {
                Text(contactsState.message, color = ext.destructiveRed)
            }
            is UiState.Success -> {
                val contacts = contactsState.data
                if (contacts.isEmpty()) {
                    item {
                        ZynkCard {
                            Text(
                                text = strings.noContactsEmpty,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(contacts, key = { it.contactUid }) { contact ->
                        val isBlocked = contact.contactUid in profile.blockedUids
                        ZynkCard {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    ZynkAvatar(
                                        name = contact.alias.ifBlank { contact.username },
                                        avatarBase64 = contact.avatarData,
                                        size = 48.dp,
                                        verified = contact.verified
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = contact.alias.ifBlank { contact.username },
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = formatZynkId(contact.zynkId) + if (isBlocked) " • Blocked" else "",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isBlocked) ext.destructiveRed else MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(onClick = { onOpenChat(contact, false) }) {
                                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "Chat", tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(onClick = { onOpenChat(contact, true) }) {
                                        Icon(Icons.Default.Lock, contentDescription = "Secret Chat", tint = ext.secretBadge)
                                    }
                                    IconButton(onClick = { onStartCall(contact, CallType.AUDIO) }) {
                                        Icon(Icons.Default.Call, contentDescription = strings.callAudio, tint = ext.onlineDot)
                                    }
                                    IconButton(onClick = { onStartCall(contact, CallType.VIDEO) }) {
                                        Icon(Icons.Default.Videocam, contentDescription = strings.callVideo, tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(onClick = { verifyingContact = contact }) {
                                        Icon(Icons.Default.VerifiedUser, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (contact.verified) "Verified" else "Verify")
                                    }
                                    TextButton(onClick = { onBlockUser(contact.contactUid) }) {
                                        Icon(Icons.Default.Block, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isBlocked) strings.unblockUser else strings.blockUser)
                                    }
                                    TextButton(onClick = { reportingContact = contact }) {
                                        Icon(Icons.Default.Report, null, tint = ext.destructiveRed, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(strings.reportUser, color = ext.destructiveRed)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showShareId) {
        ShareZynkIdDialog(
            username = profile.username,
            zynkId = profile.zynkId,
            onCopied = onShareFeedback,
            onDismiss = { showShareId = false }
        )
    }

    verifyingContact?.let { c ->
        SafetyNumberDialog(
            contact = c,
            onToggleVerified = { onToggleVerified(c.contactUid, it) },
            onDismiss = { verifyingContact = null }
        )
    }

    reportingContact?.let { c ->
        var reason by remember { mutableStateOf("Spam") }
        var details by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { reportingContact = null },
            containerColor = ext.cardBackground,
            title = { Text("${strings.reportUser}: ${c.username}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ZynkInputField(value = reason, onValueChange = { reason = it }, label = "Reason")
                    ZynkInputField(value = details, onValueChange = { details = it }, label = "Details", singleLine = false)
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = ext.destructiveRed),
                    onClick = {
                        onReportUser(c.contactUid, c.zynkId, reason, details)
                        reportingContact = null
                    }
                ) { Text("Submit") }
            },
            dismissButton = { TextButton(onClick = { reportingContact = null }) { Text("Cancel") } }
        )
    }
}

@Composable
fun CallsTabScreen(
    profile: UserProfile,
    contacts: List<UserContact>,
    callsState: UiState<List<CallRecord>>,
    onStartGroupCall: (List<String>, CallType) -> Unit,
    onOpenCall: (String) -> Unit
) {
    val strings = LocalZynkStrings.current
    val ext = LocalZynkColors.current
    var showGroupCallPicker by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.tabCalls, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Button(onClick = { showGroupCallPicker = true }) {
                    Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.callGroupAudio)
                }
            }
        }

        when (callsState) {
            is UiState.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> item { Text(callsState.message, color = ext.destructiveRed) }
            is UiState.Success -> {
                val calls = callsState.data
                if (calls.isEmpty()) {
                    item {
                        ZynkCard {
                            Text(
                                text = strings.noCallsEmpty,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(calls, key = { it.id }) { call ->
                        val outgoing = call.callerUid == profile.uid
                        val status = CallStatus.fromRaw(call.status)
                        val type = CallType.fromRaw(call.callType)
                        val timeStr = remember(call.createdAt) {
                            call.createdAt?.toDate()?.let { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(it) } ?: ""
                        }
                        ZynkCard(onClick = {
                            if (status == CallStatus.RINGING || status == CallStatus.ACTIVE) {
                                onOpenCall(call.id)
                            }
                        }) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = when {
                                        status == CallStatus.MISSED || status == CallStatus.DECLINED -> Icons.Default.CallMissed
                                        outgoing -> Icons.Default.CallMade
                                        else -> Icons.Default.CallReceived
                                    },
                                    contentDescription = status.name,
                                    tint = if (status == CallStatus.MISSED || status == CallStatus.DECLINED) ext.destructiveRed else ext.onlineDot
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (outgoing) "Outgoing ${type.name.lowercase()}" else call.callerName,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "$timeStr • ${status.name} (${call.durationSeconds}s)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = if (type == CallType.VIDEO || type == CallType.GROUP_VIDEO) Icons.Default.Videocam else Icons.Default.Call,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showGroupCallPicker) {
        AlertDialog(
            onDismissRequest = { showGroupCallPicker = false },
            containerColor = ext.cardBackground,
            title = { Text(strings.callGroupAudio) },
            text = {
                Column {
                    if (contacts.isEmpty()) Text(strings.noContactsEmpty)
                    else {
                        Text("Start encrypted group call with all saved contacts (${contacts.size})?")
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = contacts.isNotEmpty(),
                    onClick = {
                        onStartGroupCall(contacts.map { it.contactUid }, CallType.GROUP_VIDEO)
                        showGroupCallPicker = false
                    }
                ) { Text("Start Video") }
            },
            dismissButton = {
                TextButton(onClick = { showGroupCallPicker = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun ActiveCallScreen(
    call: CallRecord,
    myUid: String,
    onUpdateCallState: (CallStatus, Long, Long) -> Unit,
    onClose: () -> Unit
) {
    val strings = LocalZynkStrings.current
    val ext = LocalZynkColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val callType = CallType.fromRaw(call.callType)
    val callStatus = CallStatus.fromRaw(call.status)
    val isVideo = callType == CallType.VIDEO || callType == CallType.GROUP_VIDEO
    val isIncomingRinging = callStatus == CallStatus.RINGING && call.callerUid != myUid

    var muted by remember { mutableStateOf(false) }
    var speakerOn by remember { mutableStateOf(isVideo) }
    var useFrontCamera by remember { mutableStateOf(true) }
    var screenSharing by remember { mutableStateOf(false) }
    var elapsedSec by remember { mutableLongStateOf(0L) }
    var hasAudioPerm by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    var hasCameraPerm by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { map ->
        hasAudioPerm = map[Manifest.permission.RECORD_AUDIO] ?: hasAudioPerm
        hasCameraPerm = map[Manifest.permission.CAMERA] ?: hasCameraPerm
    }

    LaunchedEffect(Unit) {
        val needed = buildList {
            if (!hasAudioPerm) add(Manifest.permission.RECORD_AUDIO)
            if (isVideo && !hasCameraPerm) add(Manifest.permission.CAMERA)
        }
        if (needed.isNotEmpty()) permLauncher.launch(needed.toTypedArray())
    }

    LaunchedEffect(callStatus) {
        if (callStatus == CallStatus.ACTIVE) {
            while (true) {
                delay(1000L)
                elapsedSec += 1L
            }
        }
    }

    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    DisposableEffect(speakerOn, muted) {
        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        audioManager.isSpeakerphoneOn = speakerOn
        audioManager.isMicrophoneMute = muted
        onDispose {
            audioManager.isMicrophoneMute = false
            audioManager.isSpeakerphoneOn = false
            audioManager.mode = AudioManager.MODE_NORMAL
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0A1626), Color(0xFF050A12))))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        if (isVideo && hasCameraPerm && !screenSharing) {
            AndroidView(
                factory = { ctx ->
                    PreviewView(ctx)
                },
                update = { previewView ->
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                    cameraProviderFuture.addListener({
                        try {
                            val provider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }
                            val selector = if (useFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                            provider.unbindAll()
                            provider.bindToLifecycle(lifecycleOwner, selector, preview)
                        } catch (_: Exception) {
                        }
                    }, ContextCompat.getMainExecutor(context))
                },
                modifier = Modifier.fillMaxSize()
            )
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Black.copy(alpha = 0.45f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.SignalCellularAlt, contentDescription = null, tint = ext.onlineDot, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (screenSharing) "Screen Share Active • E2EE" else "HD Adaptive • E2EE",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
                ZynkAvatar(name = call.callerName, size = 92.dp, online = true)
                Spacer(Modifier.height(14.dp))
                Text(call.callerName, style = MaterialTheme.typography.headlineSmall, color = Color.White)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = when (callStatus) {
                        CallStatus.RINGING -> if (isIncomingRinging) "Incoming ${callType.name}..." else "Ringing..."
                        CallStatus.ACTIVE -> String.format(Locale.getDefault(), "%02d:%02d", elapsedSec / 60, elapsedSec % 60)
                        else -> callStatus.name
                    },
                    fontFamily = JetBrainsMonoFontFamily,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    CallControlPill(
                        icon = if (muted) Icons.Default.MicOff else Icons.Default.Mic,
                        label = strings.muteMic,
                        active = muted,
                        onClick = { muted = !muted }
                    )
                    CallControlPill(
                        icon = Icons.Default.VolumeUp,
                        label = strings.speakerOn,
                        active = speakerOn,
                        onClick = { speakerOn = !speakerOn }
                    )
                    if (isVideo) {
                        CallControlPill(
                            icon = Icons.Default.Cameraswitch,
                            label = strings.flipCamera,
                            active = !useFrontCamera,
                            onClick = { useFrontCamera = !useFrontCamera }
                        )
                    }
                    CallControlPill(
                        icon = Icons.Default.ScreenShare,
                        label = strings.shareScreen,
                        active = screenSharing,
                        onClick = { screenSharing = !screenSharing }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    if (isIncomingRinging) {
                        Surface(
                            shape = CircleShape,
                            color = ext.onlineDot,
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .clickable { onUpdateCallState(CallStatus.ACTIVE, 0L, 5L) }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Call, contentDescription = strings.answerCall, tint = Color.White, modifier = Modifier.size(30.dp))
                            }
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = ext.destructiveRed,
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .clickable {
                                val nextStatus = if (isIncomingRinging) CallStatus.DECLINED else CallStatus.ENDED
                                onUpdateCallState(nextStatus, elapsedSec, 5L)
                                onClose()
                            }
                            .testTag("end_call_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.CallEnd, contentDescription = strings.endCall, tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CallControlPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            shape = CircleShape,
            color = if (active) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.14f),
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .clickable(onClick = onClick)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = label, tint = Color.White)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
    }
}
