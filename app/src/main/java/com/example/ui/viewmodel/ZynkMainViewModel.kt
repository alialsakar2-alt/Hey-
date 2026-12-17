package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ZynkAiRepository
import com.example.core.AppLanguage
import com.example.core.CryptoEngine
import com.example.core.ZynkBackupHelper
import com.example.core.ZynkLocalSettings
import com.example.core.ZynkPreferences
import com.example.data.CallRecord
import com.example.data.CallStatus
import com.example.data.CallType
import com.example.data.Conversation
import com.example.data.MessageType
import com.example.data.PrivacyLevel
import com.example.data.StoryItem
import com.example.data.UiState
import com.example.data.UserContact
import com.example.data.UserProfile
import com.example.data.UserSession
import com.example.data.ZynkDirectoryEntry
import com.example.data.ZynkMessage
import com.example.data.ZynkRepository
import com.example.ui.theme.ChatWallpaper
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AiChatEntry(
    val id: String,
    val fromUser: Boolean,
    val text: String,
    val streaming: Boolean = false
)

class ZynkMainViewModel(
    private val repository: ZynkRepository,
    private val aiRepository: ZynkAiRepository,
    private val prefs: ZynkPreferences,
    val currentUserId: String
) : ViewModel() {

    private fun <T> Flow<T>.toUiStateFlow(tag: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Stream error ($tag)", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $tag"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toUiStateFlow("profile")

    val conversationsState: StateFlow<UiState<List<Conversation>>> =
        repository.observeConversations(currentUserId).toUiStateFlow("conversations")

    val publicChannelsState: StateFlow<UiState<List<Conversation>>> =
        repository.observePublicChannels().toUiStateFlow("channels")

    val contactsState: StateFlow<UiState<List<UserContact>>> =
        repository.observeContacts(currentUserId).toUiStateFlow("contacts")

    val storiesState: StateFlow<UiState<List<StoryItem>>> =
        repository.observeStories(currentUserId).toUiStateFlow("stories")

    val callsState: StateFlow<UiState<List<CallRecord>>> =
        repository.observeCalls(currentUserId).toUiStateFlow("calls")

    val sessionsState: StateFlow<UiState<List<UserSession>>> =
        repository.observeSessions(currentUserId).toUiStateFlow("sessions")

    val localSettings: StateFlow<ZynkLocalSettings> = prefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ZynkLocalSettings())

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    private val _lookupResult = MutableStateFlow<ZynkDirectoryEntry?>(null)
    val lookupResult: StateFlow<ZynkDirectoryEntry?> = _lookupResult.asStateFlow()

    private val _translations = MutableStateFlow<Map<String, String>>(emptyMap())
    val translations: StateFlow<Map<String, String>> = _translations.asStateFlow()

    private val _aiSummary = MutableStateFlow<String?>(null)
    val aiSummary: StateFlow<String?> = _aiSummary.asStateFlow()

    private val _aiEntries = MutableStateFlow<List<AiChatEntry>>(emptyList())
    val aiEntries: StateFlow<List<AiChatEntry>> = _aiEntries.asStateFlow()

    private val _aiLoading = MutableStateFlow(false)
    val aiLoading: StateFlow<Boolean> = _aiLoading.asStateFlow()

    private val aiHistory = mutableListOf<Content>()

    private val _pinUnlocked = MutableStateFlow(false)
    val pinUnlocked: StateFlow<Boolean> = _pinUnlocked.asStateFlow()

    private val _hiddenUnlocked = MutableStateFlow(false)
    val hiddenUnlocked: StateFlow<Boolean> = _hiddenUnlocked.asStateFlow()

    private val _zIdVerifiedSession = MutableStateFlow(false)
    val zIdVerifiedSession: StateFlow<Boolean> = _zIdVerifiedSession.asStateFlow()

    private val _activeCallId = MutableStateFlow<String?>(null)
    val activeCallId: StateFlow<String?> = _activeCallId.asStateFlow()

    fun consumeFeedback() {
        _feedback.value = null
    }

    fun clearAiSummary() {
        _aiSummary.value = null
    }

    fun clearLookup() {
        _lookupResult.value = null
    }

    fun unlockApp() {
        _pinUnlocked.value = true
    }

    fun unlockHiddenChats() {
        _hiddenUnlocked.value = true
    }

    fun lockHiddenChats() {
        _hiddenUnlocked.value = false
    }

    fun verifyPinCode(pin: String, storedHash: String): Boolean {
        val ok = CryptoEngine.verifySecret(pin, storedHash)
        if (ok) _pinUnlocked.value = true
        return ok
    }

    private suspend fun currentOrNewSessionId(): String {
        val existing = prefs.settingsFlow.first().currentSessionId
        if (existing.isNotBlank()) return existing
        val created = "dev_${System.currentTimeMillis()}"
        prefs.setCurrentSessionId(created)
        return created
    }

    fun createZynkAccount(
        context: Context,
        username: String,
        bio: String,
        password: String,
        avatarData: String
    ) {
        viewModelScope.launch {
            _busy.value = true
            val sessId = currentOrNewSessionId()
            val res = repository.createZynkAccount(context, username, bio, password, avatarData, sessId)
            _busy.value = false
            res.onSuccess {
                _zIdVerifiedSession.value = true
                _pinUnlocked.value = true
                _feedback.value = "Zynk ID: ${it.zynkId}"
            }.onFailure {
                _feedback.value = it.localizedMessage ?: "Failed to create account"
            }
        }
    }

    fun verifyZynkIdLogin(zynkIdInput: String, password: String) {
        viewModelScope.launch {
            _busy.value = true
            val sessId = currentOrNewSessionId()
            val res = repository.verifyZynkIdLogin(zynkIdInput, password, sessId)
            _busy.value = false
            res.onSuccess {
                _zIdVerifiedSession.value = true
                _pinUnlocked.value = true
            }.onFailure {
                _feedback.value = it.localizedMessage ?: "Login failed"
            }
        }
    }

    fun updateProfile(zynkId: String, username: String, bio: String, avatarData: String?) {
        viewModelScope.launch {
            _busy.value = true
            val res = repository.updateProfile(zynkId, username, bio, avatarData)
            _busy.value = false
            res.onSuccess {
                _feedback.value = "Profile updated"
            }.onFailure {
                _feedback.value = it.localizedMessage ?: "Failed to update profile"
            }
        }
    }

    fun changePassword(currentPassword: String, newPassword: String, storedHash: String) {
        viewModelScope.launch {
            _busy.value = true
            val res = repository.changePassword(currentPassword, newPassword, storedHash)
            _busy.value = false
            res.onSuccess {
                _feedback.value = "Password updated"
            }.onFailure {
                _feedback.value = it.localizedMessage ?: "Could not change password"
            }
        }
    }

    fun setThemeDark(dark: Boolean) {
        viewModelScope.launch { prefs.setDarkTheme(dark) }
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch { prefs.setLanguage(lang) }
    }

    fun setWallpaper(wallpaper: ChatWallpaper) {
        viewModelScope.launch { prefs.setWallpaper(wallpaper) }
    }

    fun configureAppLock(enabled: Boolean, pin: String?, biometric: Boolean?) {
        viewModelScope.launch {
            val hash = if (!pin.isNullOrBlank()) CryptoEngine.hashSecret(pin) else null
            prefs.setAppLock(enabled, hash, biometric)
            _feedback.value = if (enabled) "App Lock enabled" else "App Lock disabled"
        }
    }

    fun setAutoTranslate(enabled: Boolean, target: String? = null) {
        viewModelScope.launch { prefs.setAutoTranslate(enabled, target) }
    }

    fun setDataSaver(enabled: Boolean, zynkId: String) {
        viewModelScope.launch {
            prefs.setDataSaver(enabled)
            repository.updatePrivacyAndPrefs(dataSaverEnabled = enabled, zynkId = zynkId)
        }
    }

    fun updatePrivacy(
        zynkId: String,
        lastSeen: PrivacyLevel? = null,
        avatar: PrivacyLevel? = null,
        calls: PrivacyLevel? = null,
        readReceipts: Boolean? = null,
        autoReplyEnabled: Boolean? = null,
        autoReplyMsg: String? = null
    ) {
        viewModelScope.launch {
            repository.updatePrivacyAndPrefs(
                lastSeenPrivacy = lastSeen,
                avatarPrivacy = avatar,
                callsPrivacy = calls,
                readReceiptsEnabled = readReceipts,
                autoReplyEnabled = autoReplyEnabled,
                autoReplyMessage = autoReplyMsg,
                zynkId = zynkId
            ).onFailure {
                _feedback.value = it.localizedMessage ?: "Update failed"
            }
        }
    }

    fun acknowledgeSessionAlert(sessionId: String) {
        viewModelScope.launch { repository.acknowledgeSessionAlert(sessionId) }
    }

    fun revokeSession(sessionId: String) {
        viewModelScope.launch {
            repository.revokeSession(sessionId).onSuccess {
                _feedback.value = "Session terminated"
            }
        }
    }

    fun lookupByZynkId(zynkId: String) {
        viewModelScope.launch {
            _busy.value = true
            val res = repository.lookupByZynkId(zynkId)
            _busy.value = false
            res.onSuccess { entry ->
                _lookupResult.value = entry
                if (entry == null) _feedback.value = "No Zynk user found with ID $zynkId"
            }.onFailure {
                _feedback.value = it.localizedMessage ?: "Lookup failed"
            }
        }
    }

    fun addContact(myProfile: UserProfile, entry: ZynkDirectoryEntry, alias: String = "") {
        viewModelScope.launch {
            _busy.value = true
            val res = repository.addContact(myProfile, entry, alias)
            _busy.value = false
            res.onSuccess {
                _lookupResult.value = null
                _feedback.value = "Contact added"
            }.onFailure {
                _feedback.value = it.localizedMessage ?: "Failed to add contact"
            }
        }
    }

    fun setContactVerified(contactUid: String, verified: Boolean) {
        viewModelScope.launch { repository.setContactVerified(contactUid, verified) }
    }

    fun toggleBlock(targetUid: String, currentBlocked: List<String>) {
        viewModelScope.launch {
            repository.toggleBlockUser(targetUid, currentBlocked).onSuccess {
                _feedback.value = if (targetUid in currentBlocked) "Unblocked" else "Blocked"
            }
        }
    }

    fun reportUser(targetUid: String, targetZynkId: String, reason: String, details: String) {
        viewModelScope.launch {
            repository.reportUser(targetUid, targetZynkId, reason, details).onSuccess {
                _feedback.value = "Report submitted"
            }
        }
    }

    fun openDirectOrSecretChat(
        myProfile: UserProfile,
        contact: UserContact,
        secret: Boolean,
        onOpened: (String) -> Unit
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = repository.startOrGetDirectChat(myProfile, contact, secret)
            _busy.value = false
            res.onSuccess(onOpened).onFailure {
                _feedback.value = it.localizedMessage ?: "Failed to open chat"
            }
        }
    }

    fun createGroupOrChannel(
        title: String,
        description: String,
        memberUids: List<String>,
        isChannel: Boolean,
        isPublic: Boolean,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            _busy.value = true
            val res = repository.createGroupOrChannel(title, description, memberUids, isChannel, isPublic)
            _busy.value = false
            res.onSuccess(onCreated).onFailure {
                _feedback.value = it.localizedMessage ?: "Failed to create"
            }
        }
    }

    fun joinChannel(chatId: String, memberUids: List<String>, onJoined: (String) -> Unit) {
        viewModelScope.launch {
            repository.joinPublicChannel(chatId, memberUids)
                .onSuccess { onJoined(chatId) }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to join" }
        }
    }

    fun toggleChatFlag(conversation: Conversation, field: String, list: List<String>) {
        viewModelScope.launch {
            val enable = currentUserId !in list
            repository.updateConversationMembershipFlag(conversation.id, field, list, enable)
        }
    }

    fun setDisappearingTimer(chatId: String, seconds: Long) {
        viewModelScope.launch {
            repository.setDisappearingTimer(chatId, seconds).onSuccess {
                _feedback.value = if (seconds == 0L) "Timer off" else "Disappearing timer updated"
            }
        }
    }

    fun observeMessages(chatId: String, isPublicChannel: Boolean): Flow<UiState<List<ZynkMessage>>> =
        repository.observeMessages(chatId, currentUserId, isPublicChannel)
            .map<List<ZynkMessage>, UiState<List<ZynkMessage>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(UiState.Error(firestoreError?.message ?: error.message ?: "Failed to load messages"))
            }

    fun sendMessage(
        context: Context,
        conversation: Conversation,
        sender: UserProfile,
        type: MessageType,
        body: String,
        peerPublicKeyBase64: String = "",
        mediaPayload: String = "",
        mediaLabel: String = "",
        replyToMsgId: String = "",
        replyPreview: String = "",
        delaySeconds: Long = 0L
    ) {
        viewModelScope.launch {
            val scheduledFor = if (delaySeconds > 0L) {
                System.currentTimeMillis() + delaySeconds * 1000L
            } else 0L
            if (delaySeconds > 0L) {
                _feedback.value = "Scheduled (${delaySeconds}s)"
                delay(delaySeconds * 1000L)
            }
            repository.sendMessage(
                context = context,
                conversation = conversation,
                sender = sender,
                type = type,
                body = body,
                peerPublicKeyBase64 = peerPublicKeyBase64,
                mediaPayload = mediaPayload,
                mediaLabel = mediaLabel,
                replyToMsgId = replyToMsgId,
                replyPreview = replyPreview,
                scheduledForMillis = scheduledFor
            ).onFailure {
                _feedback.value = it.localizedMessage ?: "Send failed"
            }
        }
    }

    fun setTyping(conversation: Conversation, typing: Boolean) {
        if (currentUserId !in conversation.memberUids) return
        viewModelScope.launch {
            repository.setTypingState(conversation.id, conversation.typingUids, typing)
        }
    }

    fun editMessage(chatId: String, messageId: String, newBody: String) {
        viewModelScope.launch { repository.editMessage(chatId, messageId, newBody) }
    }

    fun deleteMessageForAll(chatId: String, messageId: String) {
        viewModelScope.launch { repository.deleteMessageForAll(chatId, messageId) }
    }

    fun toggleReaction(chatId: String, message: ZynkMessage, emoji: String) {
        viewModelScope.launch { repository.toggleReaction(chatId, message, emoji) }
    }

    fun markRead(chatId: String, messages: List<ZynkMessage>, readReceiptsEnabled: Boolean) {
        if (!readReceiptsEnabled) return
        viewModelScope.launch { repository.markMessagesAsRead(chatId, messages) }
    }

    fun publishStory(author: UserProfile, caption: String, mediaPayload: String, bgGradientId: String) {
        viewModelScope.launch {
            val contacts = (contactsState.value as? UiState.Success)?.data.orEmpty().map { it.contactUid }
            repository.publishStory(author, caption, mediaPayload, bgGradientId, contacts)
                .onSuccess { _feedback.value = "Story published (24h)" }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to post story" }
        }
    }

    fun markStoryViewed(story: StoryItem) {
        viewModelScope.launch { repository.markStoryViewed(story) }
    }

    fun startCall(caller: UserProfile, memberUids: List<String>, callType: CallType, onStarted: (String) -> Unit) {
        viewModelScope.launch {
            repository.startCall(caller, memberUids, callType)
                .onSuccess { callId ->
                    _activeCallId.value = callId
                    onStarted(callId)
                }
                .onFailure { _feedback.value = it.localizedMessage ?: "Call failed" }
        }
    }

    fun setActiveCallId(callId: String?) {
        _activeCallId.value = callId
    }

    fun updateCallState(callId: String, status: CallStatus, durationSeconds: Long = 0L, qualityScore: Long = 5L) {
        viewModelScope.launch {
            repository.updateCallState(callId, status, durationSeconds, qualityScore)
            if (status == CallStatus.ENDED || status == CallStatus.DECLINED || status == CallStatus.MISSED) {
                if (_activeCallId.value == callId) _activeCallId.value = null
            }
        }
    }

    // --- Gemini AI Assistant & Auto Translation ---

    fun translateMessage(messageId: String, text: String, targetLanguage: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            aiRepository.translateMessage(text, targetLanguage)
                .onSuccess { translated ->
                    _translations.value = _translations.value + (messageId to translated)
                }
                .onFailure { err ->
                    _feedback.value = err.localizedMessage ?: "Translation unavailable"
                }
        }
    }

    fun summarizeMessages(messages: List<ZynkMessage>) {
        if (messages.isEmpty()) return
        viewModelScope.launch {
            _aiLoading.value = true
            val transcript = messages.takeLast(25).joinToString("\n") { "${it.senderName}: ${it.body}" }
            aiRepository.summarizeConversation(transcript)
                .onSuccess { _aiSummary.value = it }
                .onFailure { _feedback.value = it.localizedMessage ?: "AI summary failed" }
            _aiLoading.value = false
        }
    }

    fun sendAiAssistantPrompt(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty() || _aiLoading.value) return
        viewModelScope.launch {
            val userMsgId = "u_${System.currentTimeMillis()}"
            val aiMsgId = "a_${System.currentTimeMillis() + 1}"
            _aiEntries.value = _aiEntries.value +
                AiChatEntry(userMsgId, true, clean) +
                AiChatEntry(aiMsgId, false, "", streaming = true)
            _aiLoading.value = true
            try {
                var finalReply = ""
                aiRepository.streamAssistantReply(aiHistory.toList(), clean).collect { partial ->
                    finalReply = partial
                    _aiEntries.value = _aiEntries.value.map {
                        if (it.id == aiMsgId) it.copy(text = partial, streaming = true) else it
                    }
                }
                _aiEntries.value = _aiEntries.value.map {
                    if (it.id == aiMsgId) it.copy(text = finalReply, streaming = false) else it
                }
                if (finalReply.isNotBlank()) {
                    aiHistory.add(content("user") { text(clean) })
                    aiHistory.add(content("model") { text(finalReply) })
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI assistant failed", e)
                val rawMsg = e.localizedMessage ?: "AI error"
                val displayMsg = if ("app check" in rawMsg.lowercase() || "403" in rawMsg) {
                    "$rawMsg\n\n(Ensure you are running via AI Studio or a signed Release build with Play Services so Firebase App Check passes.)"
                } else rawMsg
                _aiEntries.value = _aiEntries.value.map {
                    if (it.id == aiMsgId) it.copy(text = "⚠️ $displayMsg", streaming = false) else it
                }
            } finally {
                _aiLoading.value = false
            }
        }
    }

    fun buildBackupJson(zynkId: String): String {
        val convs = (conversationsState.value as? UiState.Success)?.data.orEmpty()
        val syntheticMessages = convs.map {
            ZynkMessage(chatId = it.id, senderName = it.title, body = it.lastMessagePreview, createdAt = it.lastMessageAt)
        }
        return ZynkBackupHelper.exportMessagesJson(zynkId, syntheticMessages)
    }

    suspend fun prepareSignOut(zynkId: String) {
        repository.updateOnlineStatus(zynkId, false)
    }

    fun deleteAccount(zynkId: String, onDone: () -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            repository.deleteAccount(zynkId)
                .onSuccess { onDone() }
                .onFailure { _feedback.value = it.localizedMessage ?: "Delete failed" }
            _busy.value = false
        }
    }

    private companion object {
        const val TAG = "ZynkMainVM"
    }
}
