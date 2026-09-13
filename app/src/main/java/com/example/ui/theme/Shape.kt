package com.example.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Material 3 Shape Scale
 * Follows https://m3.material.io/styles/shape/overview-principles
 *
 * - Extra-small (4.dp): Badges, tooltips, tiny indicators
 * - Small (8.dp): Filter chips, snackbars, small control pills
 * - Medium (12.dp): Menus, small cards, input fields
 * - Large (16.dp): Standard cards, text fields, floating action components
 * - Extra-large (28.dp): Dialogs, bottom sheets, large bento cards
 * - Full: Pills and circular action targets
 */
val Shapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

// Stock Material 3 Expressive Semantic Shape Tokens
// Follows https://m3.material.io/styles/shape/overview-principles
val PillShape = CircleShape
val ButtonShape = CircleShape
val ChipShape = RoundedCornerShape(8.dp)
val SmallCardShape = RoundedCornerShape(12.dp)
val CardShape = RoundedCornerShape(16.dp)
val BentoCardShape = RoundedCornerShape(24.dp)
val HeroCardShape = RoundedCornerShape(28.dp)
val DialogShape = RoundedCornerShape(28.dp)
val BottomSheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
val CircleAvatarShape = CircleShape
