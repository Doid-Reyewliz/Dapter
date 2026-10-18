package app.dapter.finance.presentation.dialogs

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import app.dapter.finance.data.local.UserProfile
import app.dapter.finance.presentation.localization.LocalStrings

@Composable
fun EditProfileDialog(
    currentProfile: UserProfile,
    onDismiss: () -> Unit,
    onSaveName: (String) -> Unit,
    onSavePhotoUri: (String?) -> Unit,
    onSelectAvatarPreset: (String) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    var nameText by remember { mutableStateOf(currentProfile.name) }
    var currentPhotoUri by remember { mutableStateOf(currentProfile.photoUri) }
    var selectedPreset by remember { mutableStateOf(currentProfile.avatarPreset) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes != null && bytes.isNotEmpty()) {
                    val avatarFile = java.io.File(context.filesDir, "user_avatar.jpg")
                    avatarFile.writeBytes(bytes)
                    val localUri = android.net.Uri.fromFile(avatarFile).toString() + "?t=${System.currentTimeMillis()}"
                    currentPhotoUri = localUri
                    selectedPreset = "custom_photo"
                }
            } catch (e: Exception) {
                currentPhotoUri = uri.toString()
                selectedPreset = "custom_photo"
            }
        }
    }

    val presets = listOf(
        "kz_monogram" to "KZ",
        "finance" to "💼",
        "minimal" to "⚡",
        "gold" to "🌟",
        "diamond" to "💎",
        "shield" to "🛡️"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = strings.editProfileTitle,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Profile Avatar Preview
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .border(3.dp, MaterialTheme.colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (currentPhotoUri != null) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(currentPhotoUri)
                                .crossfade(true)
                                .build(),
                            contentDescription = "User Avatar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(96.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        val initials = when (selectedPreset) {
                            "kz_monogram" -> if (nameText.isNotBlank()) nameText.take(2).uppercase() else "KZ"
                            "finance" -> "💼"
                            "minimal" -> "⚡"
                            "gold" -> "🌟"
                            "diamond" -> "💎"
                            "shield" -> "🛡️"
                            else -> if (nameText.isNotBlank()) nameText.take(2).uppercase() else "KZ"
                        }
                        Text(
                            text = initials,
                            style = if (initials.length <= 2 && initials.all { it.isLetter() }) {
                                MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                            } else {
                                TextStyle(fontSize = 38.sp)
                            },
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Photo action buttons
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.testTag("pick_avatar_photo_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.btnGalleryPhoto, style = MaterialTheme.typography.labelMedium)
                    }

                    if (currentPhotoUri != null) {
                        OutlinedButton(
                            onClick = {
                                val avatarFile = java.io.File(context.filesDir, "user_avatar.jpg")
                                if (avatarFile.exists()) {
                                    avatarFile.delete()
                                }
                                currentPhotoUri = null
                                selectedPreset = "kz_monogram"
                            },
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Avatar Presets Row
                Text(
                    text = strings.chooseAvatarPreset,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Start)
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { (presetKey, iconOrLabel) ->
                        val isSelected = currentPhotoUri == null && selectedPreset == presetKey
                        Surface(
                            shape = CircleShape,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            border = if (isSelected) null else androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .size(44.dp)
                                .clickable {
                                    val avatarFile = java.io.File(context.filesDir, "user_avatar.jpg")
                                    if (avatarFile.exists()) {
                                        avatarFile.delete()
                                    }
                                    currentPhotoUri = null
                                    selectedPreset = presetKey
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = iconOrLabel,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // User Name Input
                OutlinedTextField(
                    value = nameText,
                    onValueChange = { nameText = it },
                    label = { Text(strings.displayNameLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("user_name_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveName(nameText.trim().ifEmpty { "User" })
                    if (currentPhotoUri != null) {
                        onSavePhotoUri(currentPhotoUri)
                    } else {
                        onSavePhotoUri(null)
                        onSelectAvatarPreset(selectedPreset)
                    }
                    onDismiss()
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("save_profile_btn")
            ) {
                Text(strings.btnSave)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(strings.btnCancel)
            }
        },
        shape = RoundedCornerShape(28.dp)
    )
}
