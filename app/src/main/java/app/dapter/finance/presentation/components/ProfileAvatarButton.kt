package app.dapter.finance.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import app.dapter.finance.data.local.UserProfile

/**
 * Circular Profile Avatar Button for Top App Bar Navigation.
 * Displays user avatar photo or fallback monogram (defaults to "AK" matching Sleek mockups)
 * with lavender background (#EAE6FE) and deep purple text (#4F378B).
 * Tapping navigates to full-screen Preferences & Style (SettingsScreen).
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
    val avatarBorder = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(avatarBg)
            .border(1.5.dp, avatarBorder, CircleShape)
            .clickable(role = Role.Button) {
                tactile.onClick()
                onClick()
            }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        if (userProfile.photoUri != null) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(userProfile.photoUri)
                    .crossfade(true)
                    .build(),
                contentDescription = "User Avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        } else {
            val initials = if (userProfile.name.isNotBlank()) {
                val words = userProfile.name.trim().split("\\s+".toRegex())
                if (words.size >= 2) "${words[0].first()}${words[1].first()}".uppercase()
                else words[0].take(2).uppercase()
            } else "AK"

            Text(
                text = initials,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                ),
                color = avatarTextColor
            )
        }
    }
}
