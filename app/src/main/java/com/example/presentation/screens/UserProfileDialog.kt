package com.example.presentation.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.domain.model.UserProfile
import com.example.presentation.components.LiquidGlassCard
import com.example.presentation.localization.AppStrings
import com.example.presentation.theme.LocalLiquidColors

data class AvatarPresetItem(
    val id: String,
    val name: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val gradientColors: List<Color>
)

@Composable
fun UserProfileDialog(
    userProfile: UserProfile,
    strings: AppStrings,
    onSaveProfile: (UserProfile) -> Unit,
    onDismiss: () -> Unit,
    onExportProfile: ((String) -> Unit)? = null,
    onImportProfile: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val colors = LocalLiquidColors.current

    var displayName by remember(userProfile) { mutableStateOf(userProfile.displayName) }
    var email by remember(userProfile) { mutableStateOf(userProfile.email) }
    var selectedPreset by remember(userProfile) { mutableStateOf(userProfile.avatarPreset) }
    var selectedUri by remember(userProfile) { mutableStateOf(userProfile.avatarUri) }
    var isLoggedIn by remember(userProfile) { mutableStateOf(userProfile.isLoggedIn) }
    var showBackupPasswordDialog by remember { mutableStateOf(false) }
    var backupPassword by remember { mutableStateOf("") }
    var backupAction by remember { mutableStateOf("export") }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedUri = uri.toString()
            Toast.makeText(context, strings.avatarUpdatedToast, Toast.LENGTH_SHORT).show()
        }
    }

    val presets = remember(strings) {
        listOf(
            AvatarPresetItem(
                id = "lotus_aurionyx",
                name = strings.avatarPresetLotus,
                icon = Icons.Default.Spa,
                gradientColors = listOf(Color(0xFF4F8C85), Color(0xFF537AA8))
            ),
            AvatarPresetItem(
                id = "headphones_neon",
                name = strings.avatarPresetAudio,
                icon = Icons.Default.Headphones,
                gradientColors = listOf(Color(0xFFB88440), Color(0xFFC29548))
            ),
            AvatarPresetItem(
                id = "cosmic_synth",
                name = strings.avatarPresetCosmic,
                icon = Icons.Default.AutoAwesome,
                gradientColors = listOf(Color(0xFF564775), Color(0xFF7C6B9E))
            ),
            AvatarPresetItem(
                id = "obsidian_vinyl",
                name = strings.avatarPresetObsidian,
                icon = Icons.Default.Album,
                gradientColors = listOf(Color(0xFF458C84), Color(0xFF3E755B))
            ),
            AvatarPresetItem(
                id = "rose_melody",
                name = strings.avatarPresetMelody,
                icon = Icons.Default.MusicNote,
                gradientColors = listOf(Color(0xFFA86481), Color(0xFF9E4444))
            )
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .fillMaxHeight(0.88f)
                    .clip(RoundedCornerShape(24.dp)),
                shape = RoundedCornerShape(24.dp),
                backgroundColor = colors.surface.copy(alpha = 0.94f),
                border = colors.glassBorder
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(colors.primary.copy(alpha = 0.16f))
                                    .border(colors.glassBorder, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Person,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            Column {
                                Text(
                                    text = strings.userProfileTitle,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textPrimary,
                                        fontSize = 18.sp
                                    )
                                )
                                Text(
                                    text = "LAPlayer by Aurionyx",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = colors.primary,
                                        fontSize = 11.sp
                                    )
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(colors.surfaceGlass)
                                .border(colors.glassBorder, CircleShape)
                                .testTag("close_profile_dialog_btn")
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = strings.closeLabel,
                                tint = colors.textPrimary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Main Scrollable Area
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Avatar Section
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, colors.primary.copy(alpha = 0.7f), CircleShape)
                                .background(colors.surfaceGlass),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!selectedUri.isNullOrEmpty()) {
                                AsyncImage(
                                    model = selectedUri,
                                    contentDescription = strings.chooseAvatar,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                val currentPreset = presets.find { it.id == selectedPreset } ?: presets.first()
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Brush.linearGradient(currentPreset.gradientColors)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = currentPreset.icon,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(44.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Pick photo button
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(16.dp),
                            border = colors.glassBorder,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("profile_pick_photo_btn")
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp), tint = colors.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.pickFromGallery, color = colors.primary, fontSize = 12.sp)
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Preset Avatars selector
                        Text(
                            text = strings.presetAvatars,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = colors.textSecondary,
                                fontWeight = FontWeight.SemiBold
                            ),
                            modifier = Modifier.align(Alignment.Start)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(presets) { preset ->
                                val isSelected = selectedPreset == preset.id && selectedUri == null
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(preset.gradientColors))
                                        .border(if (isSelected) BorderStroke(2.dp, Color.White) else colors.glassBorder, CircleShape)
                                        .clickable {
                                            selectedPreset = preset.id
                                            selectedUri = null
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = preset.icon,
                                        contentDescription = preset.name,
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Offline account badge
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.primary.copy(alpha = 0.08f))
                                .border(colors.glassBorder, RoundedCornerShape(16.dp))
                                .padding(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Security, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = strings.guestMode,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = colors.textPrimary,
                                        fontSize = 11.sp
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Display Name
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it },
                            label = { Text(strings.displayNameLabel, color = colors.textSecondary) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_display_name_input"),
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = colors.primary,
                                unfocusedBorderColor = colors.textSecondary.copy(alpha = 0.3f),
                                focusedTextColor = colors.textPrimary,
                                unfocusedTextColor = colors.textPrimary,
                                focusedContainerColor = colors.surfaceGlass,
                                unfocusedContainerColor = colors.surfaceGlass
                            )
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // Email
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text(strings.emailLabel, color = colors.textSecondary) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_email_input"),
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = colors.primary,
                                unfocusedBorderColor = colors.textSecondary.copy(alpha = 0.3f),
                                focusedTextColor = colors.textPrimary,
                                unfocusedTextColor = colors.textPrimary,
                                focusedContainerColor = colors.surfaceGlass,
                                unfocusedContainerColor = colors.surfaceGlass
                            )
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // Status switch: Logged in vs Guest
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.surfaceGlass)
                                .border(colors.glassBorder, RoundedCornerShape(16.dp))
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = if (isLoggedIn) strings.statusActive else strings.statusGuest,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = if (isLoggedIn) colors.primary else colors.textPrimary
                                    )
                                )
                                Text(
                                    text = strings.localStorageNotice,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = colors.textSecondary,
                                        fontSize = 11.sp
                                    )
                                )
                            }

                            Switch(
                                checked = isLoggedIn,
                                onCheckedChange = { isLoggedIn = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                    checkedTrackColor = colors.primary
                                ),
                                modifier = Modifier.testTag("profile_login_toggle")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Backup & Restore Section (.lapprofile)
                    if (onExportProfile != null || onImportProfile != null) {
                        LiquidGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp)),
                            shape = RoundedCornerShape(16.dp),
                            backgroundColor = colors.surfaceGlass.copy(alpha = 0.6f),
                            border = colors.glassBorder
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Backup,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = strings.profileBackup,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = colors.textPrimary,
                                            fontSize = 13.sp
                                        )
                                    )
                                }
                                Text(
                                    text = strings.profileBackupDesc,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = colors.textSecondary,
                                        fontSize = 11.sp
                                    )
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (onExportProfile != null) {
                                        OutlinedButton(
                                            onClick = { backupAction = "export"; backupPassword = ""; showBackupPasswordDialog = true },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("dialog_profile_export_btn"),
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.55f)),
                                            contentPadding = PaddingValues(horizontal = 8.dp)
                                        ) {
                                            Icon(Icons.Default.CloudUpload, contentDescription = null, tint = colors.primary, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(strings.exportShortBtn, color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                    if (onImportProfile != null) {
                                        OutlinedButton(
                                            onClick = { backupAction = "import"; backupPassword = ""; showBackupPasswordDialog = true },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("dialog_profile_import_btn"),
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, colors.secondary.copy(alpha = 0.55f)),
                                            contentPadding = PaddingValues(horizontal = 8.dp)
                                        ) {
                                            Icon(Icons.Default.CloudDownload, contentDescription = null, tint = colors.secondary, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(strings.importShortBtn, color = colors.secondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    // Action buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isLoggedIn) {
                            OutlinedButton(
                                onClick = {
                                    isLoggedIn = false
                                    onSaveProfile(
                                        userProfile.copy(
                                            displayName = strings.defaultGuestName,
                                            email = "guest@laplayer.app",
                                            isLoggedIn = false
                                        )
                                    )
                                    Toast.makeText(context, strings.loggedOutToast, Toast.LENGTH_SHORT).show()
                                    onDismiss()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("profile_logout_btn"),
                                shape = RoundedCornerShape(16.dp),
                                border = colors.glassBorder,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.secondary)
                            ) {
                                Icon(Icons.Default.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(strings.logOut, fontSize = 12.sp)
                            }
                        }

                        Button(
                            onClick = {
                                val updated = userProfile.copy(
                                    displayName = displayName.ifBlank { strings.defaultUserName },
                                    email = email.ifBlank { "user@laplayer.app" },
                                    avatarPreset = selectedPreset,
                                    avatarUri = selectedUri,
                                    isLoggedIn = isLoggedIn
                                )
                                onSaveProfile(updated)
                                Toast.makeText(context, strings.profileSavedToast, Toast.LENGTH_SHORT).show()
                                onDismiss()
                            },
                            modifier = Modifier
                                .weight(if (isLoggedIn) 1.5f else 1f)
                                .height(48.dp)
                                .testTag("profile_save_btn"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.saveProfile, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }

    if (showBackupPasswordDialog) {
        val isExport = backupAction == "export"
        AlertDialog(
            onDismissRequest = {
                showBackupPasswordDialog = false
                backupPassword = ""
            },
            title = { Text(if (isExport) "Protect backup" else "Unlock backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (isExport) {
                            "Create a strong password of at least 12 characters. You will need this exact password to restore the .lapprofile file."
                        } else {
                            "For encrypted backups, enter the password used when they were created. For an older unencrypted .lapprofile, choose a new password of at least 12 characters; LAPlayer will create a separate encrypted copy and leave the original untouched."
                        }
                    )
                    OutlinedTextField(
                        value = backupPassword,
                        onValueChange = { backupPassword = it },
                        label = { Text("Backup password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = backupPassword.isNotBlank() && ((isExport || backupAction == "import") && backupPassword.length >= 12),
                    onClick = {
                        val password = backupPassword
                        backupPassword = ""
                        showBackupPasswordDialog = false
                        if (isExport) onExportProfile?.invoke(password)
                        else onImportProfile?.invoke(password)
                    }
                ) {
                    Text(if (isExport) "Create encrypted backup" else "Continue")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showBackupPasswordDialog = false
                    backupPassword = ""
                }) {
                    Text(strings.closeLabel)
                }
            }
        )
    }
}
