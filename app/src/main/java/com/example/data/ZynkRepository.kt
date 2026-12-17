package com.example.data

import android.content.Context
import android.os.Build
import com.example.R
import com.example.core.CryptoEngine
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

class ZynkRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val random = SecureRandom()

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing Firestore.")

    // --- Real-time Streams ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        if (uid != userId) return@flow
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error -> handleStreamError(error, OperationType.GET, path, uid) }
        )
    }

    fun observeSessions(userId: String): Flow<List<UserSession>> = flow {
        val uid = requireUserId()
        if (uid != userId) return@flow
        val path = "users/$userId/sessions"
        emitAll(
            db.collection("users").document(userId).collection("sessions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.lastActiveAt?.toDate()?.time ?: 0L }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeContacts(userId: String): Flow<List<UserContact>> = flow {
        val uid = requireUserId()
        if (uid != userId) return@flow
        val path = "users/$userId/contacts"
        emitAll(
            db.collection("users").document(userId).collection("contacts")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserContact::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.alias.ifBlank { it.username }.lowercase() }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeConversations(userId: String): Flow<List<Conversation>> = flow {
        val uid = requireUserId()
        if (uid != userId) return@flow
        val path = "conversations"
        emitAll(
            db.collection("conversations")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<Conversation> { userId in it.pinnedByUids }
                                .thenByDescending { it.lastMessageAt?.toDate()?.time ?: it.updatedAt?.toDate()?.time ?: 0L }
                        )
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    fun observePublicChannels(): Flow<List<Conversation>> = flow {
        val uid = requireUserId()
        val path = "conversations"
        emitAll(
            db.collection("conversations")
                .whereEqualTo("publicChannel", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.memberUids.size }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeMessages(chatId: String, userId: String, isPublicChannel: Boolean): Flow<List<ZynkMessage>> = flow {
        val uid = requireUserId()
        if (uid != userId) return@flow
        val path = "conversations/$chatId/messages"
        val query = if (isPublicChannel) {
            db.collection("conversations").document(chatId).collection("messages")
                .whereEqualTo("publicChannel", true)
        } else {
            db.collection("conversations").document(chatId).collection("messages")
                .whereArrayContains("memberUids", userId)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    val now = System.currentTimeMillis()
                    snap.toObjects(ZynkMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { msg ->
                            (msg.expiresAtMillis == 0L || msg.expiresAtMillis > now) &&
                                (msg.scheduledForMillis == 0L || msg.scheduledForMillis <= now || msg.senderUid == userId)
                        }
                        .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeStories(userId: String): Flow<List<StoryItem>> = flow {
        val uid = requireUserId()
        if (uid != userId) return@flow
        val path = "stories"
        emitAll(
            db.collection("stories")
                .whereArrayContains("visibleToUids", userId)
                .snapshots()
                .map { snap ->
                    val now = System.currentTimeMillis()
                    snap.toObjects(StoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.expiresAtMillis > now }
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeCalls(userId: String): Flow<List<CallRecord>> = flow {
        val uid = requireUserId()
        if (uid != userId) return@flow
        val path = "calls"
        emitAll(
            db.collection("calls")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CallRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    private suspend fun handleStreamError(
        error: Throwable,
        op: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }

    // --- Account & 8-Digit Zynk ID Operations ---

    suspend fun createZynkAccount(
        context: Context,
        username: String,
        bio: String,
        password: String,
        avatarData: String,
        sessionId: String
    ): Result<UserProfile> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val cleanName = username.trim().take(40)
            require(cleanName.length >= 2) { "Username must be at least 2 characters." }
            require(password.length >= 4) { "Password must be at least 4 characters." }

            val pubKeyB64 = CryptoEngine.ensureDeviceIdentityKeys(context, uid)
            val passwordHash = CryptoEngine.hashSecret(password)
            val cleanBio = bio.trim().take(160)
            val cleanAvatar = avatarData.take(245000)

            // Reserve a unique 8-digit Zynk ID
            var reservedZynkId: String? = null
            for (attempt in 0 until 12) {
                val candidate = (10_000_000 + random.nextInt(90_000_000)).toString()
                val dirRef = db.collection("zynkIds").document(candidate)
                val existing = dirRef.get().await()
                if (!existing.exists()) {
                    val dirPayload = mapOf(
                        "uid" to uid,
                        "zynkId" to candidate,
                        "username" to cleanName,
                        "bio" to cleanBio,
                        "avatarData" to cleanAvatar,
                        "publicKeyBase64" to pubKeyB64,
                        "online" to true,
                        "lastSeenPrivacy" to PrivacyLevel.EVERYONE.name,
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null } as Map<String, Any>
                    path = dirRef.path
                    dirRef.set(dirPayload).await()
                    reservedZynkId = candidate
                    break
                }
            }
            val zynkId = reservedZynkId ?: error("Could not allocate unique 8-digit Zynk ID.")

            val userRef = db.collection("users").document(uid)
            path = userRef.path
            val userPayload = mapOf(
                "uid" to uid,
                "zynkId" to zynkId,
                "username" to cleanName,
                "bio" to cleanBio,
                "avatarData" to cleanAvatar,
                "passwordHash" to passwordHash,
                "publicKeyBase64" to pubKeyB64,
                "online" to true,
                "lastSeenPrivacy" to PrivacyLevel.EVERYONE.name,
                "avatarPrivacy" to PrivacyLevel.EVERYONE.name,
                "readReceiptsEnabled" to true,
                "callsPrivacy" to PrivacyLevel.EVERYONE.name,
                "autoReplyEnabled" to false,
                "autoReplyMessage" to "",
                "dataSaverEnabled" to false,
                "blockedUids" to emptyList<String>(),
                "lastSeenAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            userRef.set(userPayload).await()

            registerSession(sessionId, markNewAlert = false)

            val created = userRef.get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: UserProfile(uid = uid, zynkId = zynkId, username = cleanName, bio = cleanBio)
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun verifyZynkIdLogin(
        zynkIdInput: String,
        password: String,
        sessionId: String
    ): Result<UserProfile> {
        val cleanId = zynkIdInput.filter { it.isDigit() }
        var path = "users"
        return try {
            val uid = requireUserId()
            require(cleanId.length == 8) { "Zynk ID must be 8 digits." }
            val userRef = db.collection("users").document(uid)
            path = userRef.path
            val snapshot = userRef.get().await()
            val profile = snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("No Zynk account linked to this cloud session yet. Create an account first."))
            if (profile.zynkId != cleanId) {
                return Result.failure(IllegalArgumentException("The 8-digit Zynk ID does not match this account."))
            }
            if (!CryptoEngine.verifySecret(password, profile.passwordHash)) {
                return Result.failure(IllegalArgumentException("Incorrect password."))
            }
            registerSession(sessionId, markNewAlert = true)
            updateOnlineStatus(profile.zynkId, true)
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun registerSession(sessionId: String, markNewAlert: Boolean): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val safeId = sessionId.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(64).ifBlank { "device_1" }
            val sessRef = db.collection("users").document(uid).collection("sessions").document(safeId)
            path = sessRef.path
            val deviceName = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}".take(80)
            val platform = "Android ${Build.VERSION.RELEASE}".take(40)
            val existing = sessRef.get().await()
            if (existing.exists()) {
                sessRef.update(
                    mapOf(
                        "current" to true,
                        "lastActiveAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                sessRef.set(
                    mapOf(
                        "deviceName" to deviceName,
                        "platform" to platform,
                        "current" to true,
                        "loginAlertAck" to !markNewAlert,
                        "lastActiveAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun acknowledgeSessionAlert(sessionId: String): Result<Unit> =
        updateSessionField(sessionId, mapOf("loginAlertAck" to true))

    suspend fun revokeSession(sessionId: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("sessions").document(sessionId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun updateSessionField(sessionId: String, fields: Map<String, Any>): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("sessions").document(sessionId)
            path = ref.path
            ref.update(fields + ("updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        zynkId: String,
        username: String,
        bio: String,
        avatarData: String? = null
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val cleanName = username.trim().take(40)
            require(cleanName.length >= 2) { "Username must be at least 2 characters." }
            val cleanBio = bio.trim().take(160)
            val updates = mutableMapOf<String, Any>(
                "username" to cleanName,
                "bio" to cleanBio,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (avatarData != null) {
                updates["avatarData"] = avatarData.take(245000)
            }
            val userRef = db.collection("users").document(uid)
            path = userRef.path
            userRef.update(updates).await()

            if (zynkId.length == 8) {
                val dirRef = db.collection("zynkIds").document(zynkId)
                path = dirRef.path
                dirRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun changePassword(currentPassword: String, newPassword: String, storedHash: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            if (!CryptoEngine.verifySecret(currentPassword, storedHash)) {
                return Result.failure(IllegalArgumentException("Current password is incorrect."))
            }
            require(newPassword.length >= 4) { "New password must be at least 4 characters." }
            val userRef = db.collection("users").document(uid)
            path = userRef.path
            userRef.update(
                mapOf(
                    "passwordHash" to CryptoEngine.hashSecret(newPassword),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePrivacyAndPrefs(
        lastSeenPrivacy: PrivacyLevel? = null,
        avatarPrivacy: PrivacyLevel? = null,
        callsPrivacy: PrivacyLevel? = null,
        readReceiptsEnabled: Boolean? = null,
        autoReplyEnabled: Boolean? = null,
        autoReplyMessage: String? = null,
        dataSaverEnabled: Boolean? = null,
        zynkId: String? = null
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            lastSeenPrivacy?.let { updates["lastSeenPrivacy"] = it.name }
            avatarPrivacy?.let { updates["avatarPrivacy"] = it.name }
            callsPrivacy?.let { updates["callsPrivacy"] = it.name }
            readReceiptsEnabled?.let { updates["readReceiptsEnabled"] = it }
            autoReplyEnabled?.let { updates["autoReplyEnabled"] = it }
            autoReplyMessage?.let { updates["autoReplyMessage"] = it.take(200) }
            dataSaverEnabled?.let { updates["dataSaverEnabled"] = it }

            val userRef = db.collection("users").document(uid)
            path = userRef.path
            userRef.update(updates).await()

            if (lastSeenPrivacy != null && zynkId != null && zynkId.length == 8) {
                db.collection("zynkIds").document(zynkId).update(
                    mapOf(
                        "lastSeenPrivacy" to lastSeenPrivacy.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateOnlineStatus(zynkId: String, online: Boolean): Result<Unit> {
        var path = "users"
        return try {
            val uid = auth.currentUser?.uid ?: return Result.success(Unit)
            val updates = mapOf(
                "online" to online,
                "lastSeenAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val userRef = db.collection("users").document(uid)
            path = userRef.path
            userRef.update(updates).await()
            if (zynkId.length == 8) {
                db.collection("zynkIds").document(zynkId).update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAccount(zynkId: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            if (zynkId.length == 8) {
                db.collection("zynkIds").document(zynkId).delete().await()
            }
            val ref = db.collection("users").document(uid)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Contacts, Lookup by 8-Digit ID, Block & Report ---

    suspend fun lookupByZynkId(zynkIdInput: String): Result<ZynkDirectoryEntry?> {
        val cleanId = zynkIdInput.filter { it.isDigit() }
        var path = "zynkIds/$cleanId"
        return try {
            requireUserId()
            require(cleanId.length == 8) { "Please enter an 8-digit Zynk ID." }
            val ref = db.collection("zynkIds").document(cleanId)
            path = ref.path
            val snap = ref.get().await()
            val entry = if (snap.exists()) {
                snap.toObject(ZynkDirectoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            Result.success(entry)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun addContact(myProfile: UserProfile, entry: ZynkDirectoryEntry, alias: String = ""): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            require(entry.uid != uid) { "You cannot add your own Zynk ID as a contact." }
            val safety = CryptoEngine.computeSafetyNumber(
                myProfile.publicKeyBase64,
                entry.publicKeyBase64,
                myProfile.zynkId,
                entry.zynkId
            )
            val ref = db.collection("users").document(uid).collection("contacts").document(entry.uid)
            path = ref.path
            ref.set(
                mapOf(
                    "contactUid" to entry.uid,
                    "zynkId" to entry.zynkId,
                    "username" to entry.username,
                    "alias" to alias.trim().take(40),
                    "avatarData" to entry.avatarData.take(245000),
                    "publicKeyBase64" to entry.publicKeyBase64,
                    "verified" to false,
                    "safetyNumber" to safety,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun setContactVerified(contactUid: String, verified: Boolean): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("contacts").document(contactUid)
            path = ref.path
            ref.update(
                mapOf(
                    "verified" to verified,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleBlockUser(targetUid: String, currentBlocked: List<String>): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val updated = if (targetUid in currentBlocked) {
                currentBlocked - targetUid
            } else {
                (currentBlocked + targetUid).distinct().take(200)
            }
            val ref = db.collection("users").document(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "blockedUids" to updated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun reportUser(targetUid: String, targetZynkId: String, reason: String, details: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("reports").document()
            path = ref.path
            val safeReason = reason.trim().take(80).let { if (it.length < 2) "Spam" else it }
            ref.set(
                mapOf(
                    "reportedUid" to targetUid,
                    "reportedZynkId" to targetZynkId,
                    "reason" to safeReason,
                    "details" to details.trim().take(400),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Conversations, Groups, Channels & Messaging ---

    suspend fun startOrGetDirectChat(
        myProfile: UserProfile,
        peer: UserContact,
        secretChat: Boolean
    ): Result<String> {
        var path = "conversations"
        return try {
            val uid = requireUserId()
            val sortedUids = listOf(uid, peer.contactUid).sorted()
            val prefix = if (secretChat) "sec" else "dm"
            val chatId = "${prefix}_${sortedUids[0]}_${sortedUids[1]}".replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(120)
            val ref = db.collection("conversations").document(chatId)
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val type = if (secretChat) ConversationType.SECRET else ConversationType.DIRECT
                val title = peer.alias.ifBlank { peer.username }
                ref.set(
                    mapOf(
                        "type" to type.name,
                        "title" to title.take(80),
                        "description" to if (secretChat) "End-to-End Encrypted Secret Chat" else "",
                        "creatorUid" to uid,
                        "memberUids" to sortedUids,
                        "adminUids" to sortedUids,
                        "pinnedByUids" to emptyList<String>(),
                        "archivedByUids" to emptyList<String>(),
                        "hiddenByUids" to emptyList<String>(),
                        "typingUids" to emptyList<String>(),
                        "disappearingSeconds" to if (secretChat) 3600 else 0,
                        "publicChannel" to false,
                        "lastMessagePreview" to if (secretChat) "🔒 E2EE Secret Session" else "",
                        "lastMessageSenderUid" to uid,
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createGroupOrChannel(
        title: String,
        description: String,
        memberUids: List<String>,
        isChannel: Boolean,
        isPublicChannel: Boolean
    ): Result<String> {
        var path = "conversations"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(80)
            require(cleanTitle.length >= 2) { "Title must be at least 2 characters." }
            val ref = db.collection("conversations").document()
            path = ref.path
            val members = (listOf(uid) + memberUids).distinct().take(50)
            val type = if (isChannel) ConversationType.CHANNEL else ConversationType.GROUP
            ref.set(
                mapOf(
                    "type" to type.name,
                    "title" to cleanTitle,
                    "description" to description.trim().take(240),
                    "creatorUid" to uid,
                    "memberUids" to members,
                    "adminUids" to listOf(uid),
                    "pinnedByUids" to emptyList<String>(),
                    "archivedByUids" to emptyList<String>(),
                    "hiddenByUids" to emptyList<String>(),
                    "typingUids" to emptyList<String>(),
                    "disappearingSeconds" to 0,
                    "publicChannel" to (isChannel && isPublicChannel),
                    "lastMessagePreview" to cleanTitle,
                    "lastMessageSenderUid" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinPublicChannel(chatId: String, currentMembers: List<String>): Result<Unit> {
        var path = "conversations/$chatId"
        return try {
            val uid = requireUserId()
            if (uid in currentMembers) return Result.success(Unit)
            val updated = (currentMembers + uid).distinct().take(50)
            db.collection("conversations").document(chatId).update(
                mapOf(
                    "memberUids" to updated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateConversationMembershipFlag(
        chatId: String,
        field: String,
        currentList: List<String>,
        enable: Boolean
    ): Result<Unit> {
        var path = "conversations/$chatId"
        return try {
            val uid = requireUserId()
            val updated = if (enable) (currentList + uid).distinct().take(50) else currentList - uid
            db.collection("conversations").document(chatId).update(
                mapOf(
                    field to updated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setDisappearingTimer(chatId: String, seconds: Long): Result<Unit> {
        var path = "conversations/$chatId"
        return try {
            requireUserId()
            db.collection("conversations").document(chatId).update(
                mapOf(
                    "disappearingSeconds" to seconds.coerceIn(0L, 2592000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setTypingState(chatId: String, currentTyping: List<String>, typing: Boolean): Result<Unit> {
        var path = "conversations/$chatId"
        return try {
            val uid = requireUserId()
            val updated = if (typing) {
                (currentTyping + uid).distinct().take(20)
            } else {
                currentTyping - uid
            }
            if (updated == currentTyping) return Result.success(Unit)
            db.collection("conversations").document(chatId).update(
                mapOf(
                    "typingUids" to updated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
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
        scheduledForMillis: Long = 0L
    ): Result<Unit> {
        var path = "conversations/${conversation.id}/messages"
        return try {
            val uid = requireUserId()
            val isSecret = ConversationType.fromRaw(conversation.type) == ConversationType.SECRET
            val finalType = if (isSecret && type == MessageType.TEXT) MessageType.ENCRYPTED else type
            var finalBody = body.take(4000)
            var ciphertext = ""
            var iv = ""
            if (finalType == MessageType.ENCRYPTED) {
                val (ct, ivVal) = CryptoEngine.encryptMessage(context, uid, peerPublicKeyBase64, conversation.id, finalBody)
                ciphertext = ct.take(8000)
                iv = ivVal.take(128)
                finalBody = ""
            }

            val expiresAtMillis = if (conversation.disappearingSeconds > 0L) {
                System.currentTimeMillis() + conversation.disappearingSeconds * 1000L
            } else 0L

            val msgRef = db.collection("conversations").document(conversation.id)
                .collection("messages").document()
            path = msgRef.path
            val payload = mapOf(
                "chatId" to conversation.id,
                "senderUid" to uid,
                "senderZynkId" to sender.zynkId,
                "senderName" to sender.username.trim().take(40).ifBlank { "Zynk User" },
                "memberUids" to (conversation.memberUids + uid).distinct().take(50),
                "publicChannel" to conversation.publicChannel,
                "type" to finalType.name,
                "body" to finalBody,
                "ciphertext" to ciphertext,
                "iv" to iv,
                "mediaPayload" to mediaPayload.take(245000),
                "mediaLabel" to mediaLabel.take(160),
                "replyToMsgId" to replyToMsgId.take(128),
                "replyPreview" to replyPreview.take(200),
                "reactions" to emptyMap<String, String>(),
                "status" to DeliveryStatus.SENT.name,
                "edited" to false,
                "deletedForAll" to false,
                "expiresAtMillis" to expiresAtMillis,
                "scheduledForMillis" to scheduledForMillis,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            msgRef.set(payload).await()

            val preview = when (finalType) {
                MessageType.ENCRYPTED -> "🔒 Encrypted message"
                MessageType.IMAGE -> "📷 Photo"
                MessageType.VOICE -> "🎤 Voice message"
                MessageType.FILE -> "📎 ${mediaLabel.ifBlank { "Document" }}"
                MessageType.LOCATION -> "📍 Live location"
                MessageType.CONTACT -> "👤 Contact card"
                MessageType.STICKER -> body
                MessageType.TEXT -> body.take(160)
            }
            val convRef = db.collection("conversations").document(conversation.id)
            path = convRef.path
            convRef.update(
                mapOf(
                    "lastMessagePreview" to preview.take(200),
                    "lastMessageSenderUid" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "typingUids" to (conversation.typingUids - uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun editMessage(chatId: String, messageId: String, newBody: String): Result<Unit> {
        var path = "conversations/$chatId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("conversations").document(chatId)
                .collection("messages").document(messageId)
                .update(
                    mapOf(
                        "body" to newBody.trim().take(4000),
                        "edited" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessageForAll(chatId: String, messageId: String): Result<Unit> {
        var path = "conversations/$chatId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("conversations").document(chatId)
                .collection("messages").document(messageId)
                .update(
                    mapOf(
                        "body" to "",
                        "ciphertext" to "",
                        "deletedForAll" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleReaction(chatId: String, message: ZynkMessage, emoji: String): Result<Unit> {
        var path = "conversations/$chatId/messages/${message.id}"
        return try {
            val uid = requireUserId()
            val updated = message.reactions.toMutableMap()
            if (updated[uid] == emoji) updated.remove(uid) else updated[uid] = emoji
            db.collection("conversations").document(chatId)
                .collection("messages").document(message.id)
                .update(
                    mapOf(
                        "reactions" to updated,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markMessagesAsRead(chatId: String, messages: List<ZynkMessage>): Result<Unit> {
        var path = "conversations/$chatId/messages"
        return try {
            val uid = requireUserId()
            val unread = messages.filter { it.senderUid != uid && it.status != DeliveryStatus.READ.name }.take(20)
            if (unread.isEmpty()) return Result.success(Unit)
            val batch = db.batch()
            unread.forEach { msg ->
                val ref = db.collection("conversations").document(chatId).collection("messages").document(msg.id)
                batch.update(ref, mapOf("status" to DeliveryStatus.READ.name, "updatedAt" to FieldValue.serverTimestamp()))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- 24h Stories ---

    suspend fun publishStory(
        author: UserProfile,
        caption: String,
        mediaPayload: String,
        bgGradientId: String,
        contactUids: List<String>
    ): Result<Unit> {
        var path = "stories"
        return try {
            val uid = requireUserId()
            val ref = db.collection("stories").document()
            path = ref.path
            val visible = (listOf(uid) + contactUids).distinct().take(100)
            val expires = System.currentTimeMillis() + 24L * 60L * 60L * 1000L
            ref.set(
                mapOf(
                    "authorUid" to uid,
                    "authorName" to author.username.take(40),
                    "authorZynkId" to author.zynkId,
                    "caption" to caption.trim().take(280),
                    "mediaPayload" to mediaPayload.take(245000),
                    "bgGradientId" to bgGradientId.take(32),
                    "visibleToUids" to visible,
                    "viewerUids" to emptyList<String>(),
                    "expiresAtMillis" to expires,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markStoryViewed(story: StoryItem): Result<Unit> {
        var path = "stories/${story.id}"
        return try {
            val uid = requireUserId()
            if (uid in story.viewerUids) return Result.success(Unit)
            val updated = (story.viewerUids + uid).distinct().take(100)
            db.collection("stories").document(story.id).update(
                mapOf(
                    "viewerUids" to updated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Calls Signaling & Logs ---

    suspend fun startCall(
        caller: UserProfile,
        memberUids: List<String>,
        callType: CallType
    ): Result<String> {
        var path = "calls"
        return try {
            val uid = requireUserId()
            val ref = db.collection("calls").document()
            path = ref.path
            val members = (listOf(uid) + memberUids).distinct().take(20)
            ref.set(
                mapOf(
                    "callerUid" to uid,
                    "callerName" to caller.username.take(40),
                    "callerZynkId" to caller.zynkId,
                    "memberUids" to members,
                    "callType" to callType.name,
                    "status" to CallStatus.RINGING.name,
                    "offerSdp" to "v=0\r\no=zynk-${uid.take(8)} 1 1 IN IP4 0.0.0.0\r\ns=ZynkCall",
                    "durationSeconds" to 0,
                    "qualityScore" to 5,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCallState(
        callId: String,
        status: CallStatus,
        durationSeconds: Long = 0L,
        qualityScore: Long = 5L
    ): Result<Unit> {
        var path = "calls/$callId"
        return try {
            val uid = requireUserId()
            val callRef = db.collection("calls").document(callId)
            val snap = callRef.get().await()
            if (!snap.exists()) return Result.success(Unit)
            val currentStatus = snap.getString("status")
            if (currentStatus in listOf(CallStatus.ENDED.name, CallStatus.DECLINED.name, CallStatus.MISSED.name)) {
                return Result.success(Unit)
            }
            val updates = mutableMapOf<String, Any>(
                "status" to status.name,
                "durationSeconds" to durationSeconds.coerceIn(0L, 86400L),
                "qualityScore" to qualityScore.coerceIn(1L, 5L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (status == CallStatus.ACTIVE) {
                updates["answerSdp"] = "v=0\r\no=zynk-ans-${uid.take(8)} 1 1 IN IP4 0.0.0.0\r\ns=ZynkAnswer"
            }
            callRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
