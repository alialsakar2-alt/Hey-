package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DataSaverOn
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.AppLanguage
import com.example.core.LocalZynkStrings
import com.example.core.MediaHelper
import com.example.core.ZynkBackupHelper
import com.example.core.ZynkLocalSettings
import com.example.data.PrivacyLevel
import com.example.data.UserProfile
import com.example.data.UserSession
import com.example.data.formatZynkId
import com.example.ui.components.ShareZynkIdDialog
import com.example.ui.components.ZynkAvatar
import com.example.ui.components.ZynkCard
import com.example.ui.components.ZynkHelperCaption
import com.example.ui.components.ZynkSettingsRow
import com.example.ui.theme.ChatWallpaper
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZynkColors
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun ProfileAndSettingsScreen(
    profile: UserProfile,
    localSettings: ZynkLocalSettings,
    sessions: List<UserSession>,
    onUpdateProfile: (String, String, String?) -> Unit,
    onChangePassword: (String, String) -> Unit,
    onConfigureAppLock: (Boolean, String?, Boolean?) -> Unit,
    onSetDarkTheme: (Boolean) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetWallpaper: (ChatWallpaper) -> Unit,
    onSetAutoTranslate: (Boolean, String?) -> Unit,
    onSetDataSaver: (Boolean) -> Unit,
    onUpdatePrivacy: (PrivacyLevel?, PrivacyLevel?, PrivacyLevel?, Boolean?, Boolean?, String?) -> Unit,
    onRevokeSession: (String) -> Unit,
    onBuildBackupJson: () -> String,
    onShowMessage: (String) -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit
) {
    val strings = LocalZynkStrings.current
    val ext = LocalZynkColors.current
    val context = LocalContext.current

    var showEditProfile by remember { mutableStateOf(false) }
    var showShareId by remember { mutableStateOf(false) }
    var showChangePass by remember { mutableStateOf(false) }
    var showAppLockDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showSessionsDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showAutoReplyDialog by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val json = onBuildBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                onShowMessage("Backup exported")
            } catch (e: Exception) {
                onShowMessage(e.localizedMessage ?: "Export failed")
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                val count = ZynkBackupHelper.countImportedMessages(text)
                if (count >= 0) {
                    onShowMessage("Verified backup ($count records)")
                } else {
                    onShowMessage("Invalid backup file")
                }
            } catch (e: Exception) {
                onShowMessage(e.localizedMessage ?: "Restore failed")
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top bar matching Zangi dark navy aesthetic
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.profileTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = ext.cardBackground,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(22.dp))
                            .clickable { showEditProfile = true }
                            .testTag("edit_profile_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = strings.editProfile,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = strings.editProfile,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Profile Identity Hero Card (Avatar + Username + 8-digit Zynk ID)
            item {
                ZynkCard(onClick = { showShareId = true }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ZynkAvatar(
                            name = profile.username,
                            avatarBase64 = profile.avatarData,
                            size = 76.dp,
                            online = profile.online
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile.username.ifBlank { "Zynk User" },
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = formatZynkId(profile.zynkId),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("profile_8digit_id")
                            )
                        }
                    }
                }
            }

            // Bio Card + caption
            item {
                val remainingChars = (128 - profile.bio.length).coerceAtLeast(0)
                ZynkCard(onClick = { showEditProfile = true }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.bioLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (profile.bio.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = profile.bio,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = remainingChars.toString(),
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                ZynkHelperCaption(strings.bioHint)
            }

            // Share Zynk ID Card + caption
            item {
                ZynkSettingsRow(
                    title = strings.shareZynkId,
                    icon = Icons.Default.Share,
                    showChevron = false,
                    onClick = { showShareId = true }
                )
                ZynkHelperCaption(strings.shareZynkIdHint)
            }

            // Change Password Card + caption
            item {
                ZynkSettingsRow(
                    title = strings.changePassword,
                    onClick = { showChangePass = true }
                )
                ZynkHelperCaption(strings.changePasswordHint)
            }

            // App Lock (PIN / Biometric) Card + caption
            item {
                ZynkSettingsRow(
                    title = strings.appLockTitle,
                    valueText = if (localSettings.appLockEnabled) strings.enabledLabel else strings.disabledLabel,
                    icon = Icons.Default.Lock,
                    onClick = { showAppLockDialog = true }
                )
                ZynkHelperCaption(strings.appLockHint)
            }

            // Advanced Features Section
            item {
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ZynkSettingsRow(
                        title = strings.privacySecurityTitle,
                        icon = Icons.Default.Security,
                        onClick = { showPrivacyDialog = true }
                    )
                    ZynkSettingsRow(
                        title = strings.sessionsTitle,
                        valueText = "${sessions.size}",
                        icon = Icons.Default.Devices,
                        onClick = { showSessionsDialog = true }
                    )
                    ZynkSettingsRow(
                        title = strings.themeWallpaperTitle,
                        valueText = if (localSettings.darkTheme) "Dark" else "Light",
                        icon = Icons.Default.Palette,
                        onClick = { showThemeDialog = true }
                    )
                    ZynkSettingsRow(
                        title = strings.languageLabel,
                        valueText = if (localSettings.language == AppLanguage.AR) "العربية" else "English",
                        icon = Icons.Default.Language,
                        onClick = {
                            onSetLanguage(if (localSettings.language == AppLanguage.AR) AppLanguage.EN else AppLanguage.AR)
                        }
                    )
                    ZynkSettingsRow(
                        title = strings.autoReplyTitle,
                        valueText = if (profile.autoReplyEnabled) strings.enabledLabel else strings.disabledLabel,
                        icon = Icons.AutoMirrored.Filled.Reply,
                        onClick = { showAutoReplyDialog = true }
                    )
                    ZynkCard(onClick = { onSetDataSaver(!localSettings.dataSaverEnabled) }) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.DataSaverOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = strings.dataSaverTitle,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = localSettings.dataSaverEnabled,
                                onCheckedChange = onSetDataSaver
                            )
                        }
                    }
                    ZynkSettingsRow(
                        title = strings.backupRestoreTitle,
                        icon = Icons.Default.Backup,
                        onClick = { showBackupDialog = true }
                    )
                }
            }

            // Sign Out Card + Delete Warning Caption
            item {
                Spacer(Modifier.height(6.dp))
                ZynkSettingsRow(
                    title = strings.signOut,
                    titleColor = ext.destructiveRed,
                    showChevron = false,
                    onClick = onSignOut
                )
                ZynkHelperCaption(strings.deleteAccountWarning)
            }
        }
    }

    // 1. Edit Profile Dialog
    if (showEditProfile) {
        var newName by remember { mutableStateOf(profile.username) }
        var newBio by remember { mutableStateOf(profile.bio) }
        var newAvatar by remember { mutableStateOf<String?>(null) }
        var previewBmp by remember { mutableStateOf<Bitmap?>(MediaHelper.decodeBase64Bitmap(profile.avatarData)) }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                val enc = MediaHelper.uriToCompressedBase64(context, uri, dataSaver = true)
                if (enc != null) {
                    newAvatar = enc
                    previewBmp = MediaHelper.decodeBase64Bitmap(enc)
                }
            }
        }
        AlertDialog(
            onDismissRequest = { showEditProfile = false },
            containerColor = ext.cardBackground,
            title = { Text(strings.editProfile) },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                            .clickable {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (previewBmp != null) {
                            Image(
                                bitmap = previewBmp!!.asImageBitmap(),
                                contentDescription = "Avatar",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(Icons.Default.AddAPhoto, contentDescription = "Change Photo", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text(strings.usernameLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newBio,
                        onValueChange = { if (it.length <= 128) newBio = it },
                        label = { Text(strings.bioLabel) },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = newName.trim().length >= 2,
                    onClick = {
                        onUpdateProfile(newName.trim(), newBio.trim(), newAvatar)
                        showEditProfile = false
                    }
                ) { Text(strings.saveChanges) }
            },
            dismissButton = { TextButton(onClick = { showEditProfile = false }) { Text("Cancel") } }
        )
    }

    // 2. Share 8-digit Zynk ID
    if (showShareId) {
        ShareZynkIdDialog(
            username = profile.username,
            zynkId = profile.zynkId,
            onCopied = onShowMessage,
            onDismiss = { showShareId = false }
        )
    }

    // 3. Change Password Dialog
    if (showChangePass) {
        var oldPass by remember { mutableStateOf("") }
        var newPass by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showChangePass = false },
            containerColor = ext.cardBackground,
            title = { Text(strings.changePassword) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = oldPass,
                        onValueChange = { oldPass = it },
                        label = { Text("Current Password") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPass,
                        onValueChange = { newPass = it },
                        label = { Text("New Password (min 4 chars)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = newPass.length >= 4 && oldPass.isNotEmpty(),
                    onClick = {
                        onChangePassword(oldPass, newPass)
                        showChangePass = false
                    }
                ) { Text(strings.saveChanges) }
            },
            dismissButton = { TextButton(onClick = { showChangePass = false }) { Text("Cancel") } }
        )
    }

    // 4. App Lock PIN & Biometric Dialog
    if (showAppLockDialog) {
        var enabled by remember { mutableStateOf(localSettings.appLockEnabled) }
        var bio by remember { mutableStateOf(localSettings.biometricEnabled) }
        var pin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAppLockDialog = false },
            containerColor = ext.cardBackground,
            title = { Text(strings.appLockTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.appLockTitle, modifier = Modifier.weight(1f))
                        Switch(checked = enabled, onCheckedChange = { enabled = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.useBiometric, modifier = Modifier.weight(1f))
                        Switch(checked = bio, onCheckedChange = { bio = it })
                    }
                    if (enabled) {
                        OutlinedTextField(
                            value = pin,
                            onValueChange = { pin = it.filter { ch -> ch.isDigit() }.take(4) },
                            label = {
                                Text(
                                    if (localSettings.appLockPinHash.isBlank()) "Set 4-digit PIN"
                                    else "New 4-digit PIN (optional)"
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !enabled || pin.length == 4 || localSettings.appLockPinHash.isNotBlank(),
                    onClick = {
                        onConfigureAppLock(enabled, pin.takeIf { it.length == 4 }, bio)
                        showAppLockDialog = false
                    }
                ) { Text(strings.saveChanges) }
            },
            dismissButton = { TextButton(onClick = { showAppLockDialog = false }) { Text("Cancel") } }
        )
    }

    // 5. Advanced Privacy & Security Dialog + Delete Account
    if (showPrivacyDialog) {
        var lastSeen by remember { mutableStateOf(PrivacyLevel.fromRaw(profile.lastSeenPrivacy)) }
        var avatarPriv by remember { mutableStateOf(PrivacyLevel.fromRaw(profile.avatarPrivacy)) }
        var callsPriv by remember { mutableStateOf(PrivacyLevel.fromRaw(profile.callsPrivacy)) }
        var readReceipts by remember { mutableStateOf(profile.readReceiptsEnabled) }

        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            containerColor = ext.cardBackground,
            title = { Text(strings.privacySecurityTitle) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PrivacyLevelSelector("Last Seen & Online", lastSeen) { lastSeen = it }
                    PrivacyLevelSelector("Profile Photo", avatarPriv) { avatarPriv = it }
                    PrivacyLevelSelector("Who Can Call Me", callsPriv) { callsPriv = it }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Read Receipts", modifier = Modifier.weight(1f))
                        Switch(checked = readReceipts, onCheckedChange = { readReceipts = it })
                    }
                    HorizontalDivider(color = ext.cardBorder)
                    OutlinedButton(
                        onClick = {
                            showPrivacyDialog = false
                            showDeleteConfirm = true
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ext.destructiveRed),
                        border = BorderStroke(1.dp, ext.destructiveRed.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.DeleteForever, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(strings.deleteAccount)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdatePrivacy(lastSeen, avatarPriv, callsPriv, readReceipts, null, null)
                    showPrivacyDialog = false
                }) { Text(strings.saveChanges) }
            },
            dismissButton = { TextButton(onClick = { showPrivacyDialog = false }) { Text("Cancel") } }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = ext.cardBackground,
            title = { Text(strings.deleteAccount, color = ext.destructiveRed) },
            text = { Text(strings.deleteAccountWarning) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = ext.destructiveRed),
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAccount()
                    }
                ) { Text(strings.deleteAccount) }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } }
        )
    }

    // 6. Active Devices & Sessions Dialog
    if (showSessionsDialog) {
        AlertDialog(
            onDismissRequest = { showSessionsDialog = false },
            containerColor = ext.cardBackground,
            title = { Text(strings.sessionsTitle) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (sessions.isEmpty()) Text("No active sessions logged.")
                    sessions.forEach { sess ->
                        val dateStr = sess.lastActiveAt?.toDate()?.let {
                            SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(it)
                        } ?: "Now"
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.background,
                            border = BorderStroke(1.dp, ext.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = sess.deviceName.ifBlank { sess.id },
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "${sess.platform} • $dateStr",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (sess.id == localSettings.currentSessionId) {
                                    Text("This device", color = ext.onlineDot, style = MaterialTheme.typography.labelSmall)
                                } else {
                                    TextButton(onClick = { onRevokeSession(sess.id) }) {
                                        Text("Revoke", color = ext.destructiveRed)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSessionsDialog = false }) { Text("Close") } }
        )
    }

    // 7. Themes, Wallpapers & Auto-Translate Dialog
    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            containerColor = ext.cardBackground,
            title = { Text(strings.themeWallpaperTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Dark Navy Theme")
                        }
                        Switch(checked = localSettings.darkTheme, onCheckedChange = onSetDarkTheme)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Translate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Auto-Translate Incoming")
                        }
                        Switch(
                            checked = localSettings.autoTranslateEnabled,
                            onCheckedChange = { onSetAutoTranslate(it, null) }
                        )
                    }
                    Text("Wallpaper", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ChatWallpaper.entries.forEach { wp ->
                            val selected = wp == localSettings.wallpaper
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Brush.verticalGradient(listOf(wp.gradientTop, wp.gradientBottom)))
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else ext.cardBorder,
                                        shape = CircleShape
                                    )
                                    .clickable { onSetWallpaper(wp) }
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showThemeDialog = false }) { Text("Done") } }
        )
    }

    // 8. Auto-Reply Dialog
    if (showAutoReplyDialog) {
        var enabled by remember { mutableStateOf(profile.autoReplyEnabled) }
        var msg by remember { mutableStateOf(profile.autoReplyMessage.ifBlank { "I am currently unavailable on Zynk. I will reply soon." }) }
        AlertDialog(
            onDismissRequest = { showAutoReplyDialog = false },
            containerColor = ext.cardBackground,
            title = { Text(strings.autoReplyTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Enable Auto-Reply")
                        Switch(checked = enabled, onCheckedChange = { enabled = it })
                    }
                    OutlinedTextField(
                        value = msg,
                        onValueChange = { msg = it },
                        label = { Text("Auto-reply message") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdatePrivacy(null, null, null, null, enabled, msg.trim())
                    showAutoReplyDialog = false
                }) { Text(strings.saveChanges) }
            },
            dismissButton = { TextButton(onClick = { showAutoReplyDialog = false }) { Text("Cancel") } }
        )
    }

    // 9. Backup & Restore Dialog
    if (showBackupDialog) {
        AlertDialog(
            onDismissRequest = { showBackupDialog = false },
            containerColor = ext.cardBackground,
            title = { Text(strings.backupRestoreTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Export an encrypted-ready JSON backup of your Zynk conversations to device storage, or verify & restore an existing backup file.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            exportBackupLauncher.launch("zynk_backup_${profile.zynkId}.json")
                            showBackupDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Export Backup (.json)") }
                    OutlinedButton(
                        onClick = {
                            importBackupLauncher.launch(arrayOf("application/json"))
                            showBackupDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Import / Verify Backup") }
                }
            },
            confirmButton = { TextButton(onClick = { showBackupDialog = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun PrivacyLevelSelector(
    label: String,
    current: PrivacyLevel,
    onSelect: (PrivacyLevel) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PrivacyLevel.entries.forEach { lvl ->
                FilterChip(
                    selected = current == lvl,
                    onClick = { onSelect(lvl) },
                    label = { Text(lvl.name.lowercase().replaceFirstChar { it.uppercase() }, fontSize = 11.sp) }
                )
            }
        }
    }
}
