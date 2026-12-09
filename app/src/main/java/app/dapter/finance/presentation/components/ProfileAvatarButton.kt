package app.dapter.finance.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dapter.finance.data.local.UserProfile
import app.dapter.finance.ui.theme.CircleAvatarShape
import coil.compose.AsyncImage
import coil.request.ImageRequest

/**
 * Circular Profile Avatar Button for Top App Bar Navigation.
 * Displays user avatar photo or fallback monogram (defaults to "AK") inside a tonal
 * `primaryContainer` circle with `onPrimaryContainer` text and a >= 48.dp touch target.
 * Tapping navigates to SettingsScreen.
 */
@Composable
fun ProfileAvatarButton(
    userProfile: UserProfile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    testTag: String = "transactions_top_profile_avatar"
) {
    val tactile = rememberTactileFeedback()
    val avatarBg = MaterialTheme.colorScheme.primaryContainer
    val avatarTextColor = MaterialTheme.colorScheme.onPrimaryContainer
    val avatarDescription = userProfile.name.ifBlank { "Profile" }

    Box(
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clip(CircleAvatarShape)
            .clickable(role = Role.Button) {
                tactile.onClick()
                onClick()
            }
            .semantics {
                if (userProfile.photoUri == null) {
                    contentDescription = avatarDescription
                }
            }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleAvatarShape)
                .background(avatarBg),
            contentAlignment = Alignment.Center
        ) {
            if (userProfile.photoUri != null) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(userProfile.photoUri)
                        .crossfade(true)
                        .build(),
                    contentDescription = avatarDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleAvatarShape)
                )
            } else {
                val initials = if (userProfile.name.isNotBlank()) {
                    val words = userProfile.name.trim().split("\\s+".toRegex())
                    if (words.size >= 2) "${words[0].first()}${words[1].first()}".uppercase()
                    else words[0].take(2).uppercase()
                } else "AK"

                Text(
                    text = initials,
                    style = MaterialTheme.typography.labelMediumEmphasized,
                    color = avatarTextColor
                )
            }
        }
    }
}
