package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.LocalZynkStrings
import com.example.core.MediaHelper
import com.example.data.Conversation
import com.example.data.ConversationType
import com.example.data.StoryItem
import com.example.data.UiState
import com.example.data.UserContact
import com.example.data.UserProfile
import com.example.data.UserSession
import com.example.ui.components.ZynkAvatar
import com.example.ui.components.ZynkCard
import com.example.ui.theme.LocalZynkColors
import com.example.ui.theme.ZynkCyan
import com.example.ui.theme.ZynkCyanDark
import com.example.ui.theme.ZynkEmerald
import com.example.ui.theme.ZynkIndigo
import com.example.ui.theme.ZynkSecretPurple
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ChatFilter { ALL, GROUPS, CHANNELS, ARCHIVED, HIDDEN }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatsHomeScreen(
    profile: UserProfile,
    conversationsState: UiState<List<Conversation>>,
    publicChannelsState: UiState<List<Conversation>>,
    contacts: List<UserContact>,
    storiesState: UiState<List<StoryItem>>,
    sessions: List<UserSession>,
    hiddenUnlocked: Boolean,
    onUnlockHidden: () -> Unit,
    onOpenChat: (String) -> Unit,
    onOpenAiAssistant: () -> Unit,
    onOpenContactChat: (UserContact, Boolean) -> Unit,
    onCreateGroupOrChannel: (String, String, List<String>, Boolean, Boolean) -> Unit,
    onJoinPublicChannel: (Conversation) -> Unit,
    onTogglePin: (Conversation) -> Unit,
    onToggleArchive: (Conversation) -> Unit,
    onToggleHide: (Conversation) -> Unit,
    onPublishStory: (String, String, String) -> Unit,
    onViewStory: (StoryItem) -> Unit,
    onAcknowledgeSession: (String) -> Unit
) {
    val strings = LocalZynkStrings.current
    val ext = LocalZynkColors.current
    val context = LocalContext.current

    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(ChatFilter.ALL) }
    var showNewChatSheet by remember { mutableStateOf(false) }
    var showGroupDialog by remember { mutableStateOf<Boolean?>(null) } // false=group, true=channel
    var selectedChatOptions by remember { mutableStateOf<Conversation?>(null) }
    var showStoryComposer by remember { mutableStateOf(false) }
    var viewingStory by remember { mutableStateOf<StoryItem?>(null) }

    val unackedSession = sessions.firstOrNull { !it.loginAlertAck }
    val allConversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val publicChannels = (publicChannelsState as? UiState.Success)?.data.orEmpty()
        .filter { profile.uid !in it.memberUids }

    val filteredConversations = remember(allConversations, activeFilter, searchQuery, hiddenUnlocked, profile.uid) {
        allConversations.filter { conv ->
            val isHidden = profile.uid in conv.hiddenByUids
            val isArchived = profile.uid in conv.archivedByUids
            val type = ConversationType.fromRaw(conv.type)
            val matchesFilter = when (activeFilter) {
                ChatFilter.ALL -> !isHidden && !isArchived
                ChatFilter.GROUPS -> !isHidden && !isArchived && type == ConversationType.GROUP
                ChatFilter.CHANNELS -> !isHidden && !isArchived && type == ConversationType.CHANNEL
                ChatFilter.ARCHIVED -> !isHidden && isArchived
                ChatFilter.HIDDEN -> isHidden && hiddenUnlocked
            }
            val matchesQuery = searchQuery.isBlank() ||
                conv.title.contains(searchQuery, ignoreCase = true) ||
                conv.lastMessagePreview.contains(searchQuery, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showNewChatSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("new_chat_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = strings.newDirectChat)
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = strings.tabChats,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "ID: ${com.example.data.formatZynkId(profile.zynkId)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(24.dp))
                            .clickable(onClick = onOpenAiAssistant)
                            .testTag("open_ai_assistant_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.zynkAiAssistant,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            if (unackedSession != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ext.warningAmber.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, ext.warningAmber.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = ext.warningAmber)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "New device login: ${unackedSession.deviceName}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = unackedSession.platform,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = { onAcknowledgeSession(unackedSession.id) }) {
                                Text("OK")
                            }
                        }
                    }
                }
            }

            // Global Search Bar
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(strings.searchPlaceholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ext.cardBackground,
                        unfocusedContainerColor = ext.cardBackground,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = ext.cardBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("global_search_input")
                )
            }

            // 24h Stories Strip
            item {
                val stories = (storiesState as? UiState.Success)?.data.orEmpty()
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clickable { showStoryComposer = true }
                                .testTag("add_story_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(CircleShape)
                                    .background(ext.cardBackground)
                                    .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Add,
                                    contentDescription = strings.addStory,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(strings.addStory, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    items(stories, key = { it.id }) { story ->
                        val seen = profile.uid in story.viewerUids
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable {
                                onViewStory(story)
                                viewingStory = story
                            }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(CircleShape)
                                    .border(
                                        2.5.dp,
                                        if (seen) ext.cardBorder else ZynkCyan,
                                        CircleShape
                                    )
                                    .padding(3.dp)
                            ) {
                                ZynkAvatar(name = story.authorName, size = 50.dp)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = story.authorName,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(60.dp)
                            )
                        }
                    }
                }
            }

            // Folder Filter Chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val chips = listOf(
                        ChatFilter.ALL to strings.filterAll,
                        ChatFilter.GROUPS to strings.filterGroups,
                        ChatFilter.CHANNELS to strings.filterChannels,
                        ChatFilter.ARCHIVED to strings.filterArchived,
                        ChatFilter.HIDDEN to strings.filterHidden
                    )
                    chips.forEach { (filter, label) ->
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = {
                                if (filter == ChatFilter.HIDDEN && !hiddenUnlocked) {
                                    onUnlockHidden()
                                }
                                activeFilter = filter
                            },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }
            }

            if (conversationsState is UiState.Loading) {
                item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            } else if (conversationsState is UiState.Error) {
                item {
                    Text(
                        text = conversationsState.message,
                        color = ext.destructiveRed,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else if (filteredConversations.isEmpty()) {
                item {
                    ZynkCard(modifier = Modifier.padding(16.dp)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Default.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = strings.noChatsEmpty,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredConversations, key = { it.id }) { conv ->
                    ConversationRow(
                        conversation = conv,
                        myUid = profile.uid,
                        onClick = { onOpenChat(conv.id) },
                        onMoreClick = { selectedChatOptions = conv }
                    )
                }
            }

            // Discover Public Channels
            if (publicChannels.isNotEmpty() && activeFilter == ChatFilter.ALL) {
                item {
                    Text(
                        text = strings.publicChannels,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)
                    )
                }
                items(publicChannels, key = { "pub_${it.id}" }) { ch ->
                    ZynkCard(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        onClick = { onJoinPublicChannel(ch) }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ch.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${ch.memberUids.size} members • ${ch.description}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text("Join", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }

    if (showNewChatSheet) {
        ModalBottomSheet(
            onDismissRequest = { showNewChatSheet = false },
            containerColor = ext.cardBackground
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text(strings.newDirectChat, style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            showNewChatSheet = false
                            showGroupDialog = false
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.newGroup, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = {
                            showNewChatSheet = false
                            showGroupDialog = true
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.newChannel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                if (contacts.isEmpty()) {
                    Text(
                        text = strings.noContactsEmpty,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    contacts.forEach { contact ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ZynkAvatar(name = contact.alias.ifBlank { contact.username }, avatarBase64 = contact.avatarData, size = 40.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(contact.alias.ifBlank { contact.username }, style = MaterialTheme.typography.titleSmall)
                                Text(com.example.data.formatZynkId(contact.zynkId), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                            TextButton(onClick = {
                                showNewChatSheet = false
                                onOpenContactChat(contact, false)
                            }) { Text("Chat") }
                            TextButton(onClick = {
                                showNewChatSheet = false
                                onOpenContactChat(contact, true)
                            }) { Text("🔒 E2EE", color = ext.secretBadge) }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showGroupDialog != null) {
        val isChannel = showGroupDialog == true
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var isPublic by remember { mutableStateOf(isChannel) }
        val selectedMembers = remember { mutableStateListOf<String>() }

        AlertDialog(
            onDismissRequest = { showGroupDialog = null },
            containerColor = ext.cardBackground,
            title = { Text(if (isChannel) strings.newChannel else strings.newGroup) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ZynkInputField(value = title, onValueChange = { title = it }, label = "Title")
                    ZynkInputField(value = desc, onValueChange = { desc = it }, label = "Description")
                    if (isChannel) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Public Channel", modifier = Modifier.weight(1f))
                            Switch(checked = isPublic, onCheckedChange = { isPublic = it })
                        }
                    }
                    if (contacts.isNotEmpty()) {
                        Text("Members:", style = MaterialTheme.typography.labelLarge)
                        contacts.take(6).forEach { c ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (c.contactUid in selectedMembers) selectedMembers.remove(c.contactUid)
                                        else selectedMembers.add(c.contactUid)
                                    }
                            ) {
                                Checkbox(
                                    checked = c.contactUid in selectedMembers,
                                    onCheckedChange = {
                                        if (c.contactUid in selectedMembers) selectedMembers.remove(c.contactUid)
                                        else selectedMembers.add(c.contactUid)
                                    }
                                )
                                Text(c.alias.ifBlank { c.username })
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.trim().length >= 2) {
                        onCreateGroupOrChannel(title, desc, selectedMembers.toList(), isChannel, isPublic)
                        showGroupDialog = null
                    }
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showGroupDialog = null }) { Text("Cancel") }
            }
        )
    }

    selectedChatOptions?.let { chat ->
        ModalBottomSheet(
            onDismissRequest = { selectedChatOptions = null },
            containerColor = ext.cardBackground
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(chat.title.ifBlank { "Chat" }, style = MaterialTheme.typography.titleLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            onTogglePin(chat)
                            selectedChatOptions = null
                        }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.PushPin, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(strings.pinChat)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            onToggleArchive(chat)
                            selectedChatOptions = null
                        }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Archive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(strings.archiveChat)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            onToggleHide(chat)
                            selectedChatOptions = null
                        }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.VisibilityOff, contentDescription = null, tint = ext.secretBadge)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(strings.hideChat)
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showStoryComposer) {
        var caption by remember { mutableStateOf("") }
        var mediaB64 by remember { mutableStateOf("") }
        var bgId by remember { mutableStateOf("aurora") }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
            if (uri != null) {
                mediaB64 = MediaHelper.uriToCompressedBase64(context, uri, dataSaver = true).orEmpty()
            }
        }

        AlertDialog(
            onDismissRequest = { showStoryComposer = false },
            containerColor = ext.cardBackground,
            title = { Text("${strings.addStory} (24h)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ZynkInputField(value = caption, onValueChange = { caption = it }, label = "Story text...", singleLine = false)
                    OutlinedButton(
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (mediaB64.isBlank()) "Attach Photo (Optional)" else "Photo Attached ✓")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("aurora" to ZynkCyanDark, "indigo" to ZynkIndigo, "emerald" to ZynkEmerald).forEach { (id, color) ->
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(if (bgId == id) 3.dp else 1.dp, Color.White, CircleShape)
                                    .clickable { bgId = id }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (caption.isNotBlank() || mediaB64.isNotBlank()) {
                        onPublishStory(caption, mediaB64, bgId)
                        showStoryComposer = false
                    }
                }) { Text("Post 24h") }
            },
            dismissButton = { TextButton(onClick = { showStoryComposer = false }) { Text("Cancel") } }
        )
    }

    viewingStory?.let { story ->
        val bmp = remember(story.mediaPayload) { MediaHelper.decodeBase64Bitmap(story.mediaPayload) }
        AlertDialog(
            onDismissRequest = { viewingStory = null },
            containerColor = ext.cardBackground,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ZynkAvatar(name = story.authorName, size = 34.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(story.authorName, style = MaterialTheme.typography.titleSmall)
                        Text("${story.viewerUids.size} views", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = story.caption,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                    }
                    if (story.caption.isNotBlank()) {
                        Text(story.caption, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { viewingStory = null }) { Text("Close") } }
        )
    }
}

@Composable
private fun ConversationRow(
    conversation: Conversation,
    myUid: String,
    onClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    val ext = LocalZynkColors.current
    val type = ConversationType.fromRaw(conversation.type)
    val isPinned = myUid in conversation.pinnedByUids
    val isTyping = conversation.typingUids.any { it != myUid }
    val timeText = remember(conversation.lastMessageAt) {
        conversation.lastMessageAt?.toDate()?.let {
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(it)
        } ?: ""
    }

    ZynkCard(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ZynkAvatar(
                name = conversation.title.ifBlank { "Zynk" },
                size = 50.dp,
                verified = type == ConversationType.SECRET
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (type == ConversationType.SECRET) {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = "Secret Chat",
                            tint = ext.secretBadge,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = conversation.title.ifBlank { "Chat" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (isPinned) {
                        Icon(
                            Icons.Default.PushPin,
                            contentDescription = "Pinned",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = if (isTyping) "typing..." else conversation.lastMessagePreview.ifBlank { "Tap to start messaging" },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isTyping) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onMoreClick) {
                Icon(
                    imageVector = Icons.Default.VisibilityOff,
                    contentDescription = "Chat actions",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
