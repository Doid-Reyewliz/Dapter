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

/**
 * Creates dynamic M3 Shapes based on active shape token.
 * This guarantees shape editing impacts buttons, dialogs, cards, and chips throughout the app.
 */
fun createAppShapes(shapeToken: String): Shapes {
    val token = try {
        M3ShapeToken.valueOf(shapeToken)
    } catch (e: Exception) {
        M3ShapeToken.COOKIE_8
    }

    return when (token) {
        M3ShapeToken.PILL -> Shapes(
            extraSmall = RoundedCornerShape(50),
            small = RoundedCornerShape(50),
            medium = RoundedCornerShape(50),
            large = RoundedCornerShape(50),
            extraLarge = RoundedCornerShape(32.dp)
        )
        M3ShapeToken.SQUARE -> Shapes(
            extraSmall = RoundedCornerShape(2.dp),
            small = RoundedCornerShape(4.dp),
            medium = RoundedCornerShape(6.dp),
            large = RoundedCornerShape(8.dp),
            extraLarge = RoundedCornerShape(12.dp)
        )
        M3ShapeToken.SLANTED, M3ShapeToken.TENSION_ASYMMETRIC -> Shapes(
            extraSmall = CutCornerShape(4.dp),
            small = CutCornerShape(8.dp),
            medium = CutCornerShape(12.dp),
            large = CutCornerShape(16.dp),
            extraLarge = CutCornerShape(24.dp)
        )
        M3ShapeToken.ARCH, M3ShapeToken.SEMICIRCLE -> Shapes(
            extraSmall = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 2.dp, bottomEnd = 2.dp),
            small = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 4.dp, bottomEnd = 4.dp),
            medium = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 6.dp),
            large = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
            extraLarge = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp, bottomStart = 12.dp, bottomEnd = 12.dp)
        )
        else -> Shapes(
            extraSmall = RoundedCornerShape(6.dp),
            small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(16.dp),
            large = RoundedCornerShape(22.dp),
            extraLarge = RoundedCornerShape(28.dp)
        )
    }
}

// Expressive M3 Shape Tokens for FinOffline
val PillShape = RoundedCornerShape(50)
val CardShape = RoundedCornerShape(24.dp)
val HeroCardShape = RoundedCornerShape(28.dp)
val DialogShape = RoundedCornerShape(28.dp)
val ChipShape = RoundedCornerShape(8.dp)
val CircleAvatarShape = CircleShape
