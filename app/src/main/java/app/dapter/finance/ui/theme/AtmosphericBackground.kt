package app.dapter.finance.ui.theme

import androidx.compose.foundation.background
import androidx.compose.ui.Modifier

/**
 * Pure Tonal Canvas Surface Policy (M3 Expressive).
 * Replaces legacy radial glow orbs with a clean solid Material 3 tonal background fill.
 */
@Deprecated(
    message = "Pure tonal surface policy replaces atmospheric glow mesh with solid MaterialTheme.colorScheme.background.",
    replaceWith = ReplaceWith(
        "this.background(MaterialTheme.colorScheme.background)",
        "androidx.compose.foundation.background",
        "androidx.compose.material3.MaterialTheme"
    )
)
fun Modifier.atmosphericBackgroundGlow(isDark: Boolean): Modifier =
    this.background(if (isDark) BackgroundDark else BackgroundLight)
