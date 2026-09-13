package com.example.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * Material 3 Expressive Shapes
 * Adheres strictly to: https://m3.material.io/styles/shape/overview-principles
 *
 * M3 Expressive Shape Scale:
 * - None (0.dp): Full bleed edges
 * - Extra-small (4.dp): Badges, tooltips, tiny indicators
 * - Small (8.dp): Filter chips, snackbars, small control pills
 * - Medium (12.dp): Menus, small cards, input fields
 * - Large (16.dp): Standard cards, text fields, floating action components
 * - Extra-large (28.dp): Dialogs, bottom sheets, large bento cards
 * - Full (50% / Circle): Pills, avatars, circular action buttons
 */
object M3ExpressiveShapes {
    // Official M3 Shape Scale
    val None: Shape = RoundedCornerShape(0.dp)
    val ExtraSmall: Shape = RoundedCornerShape(4.dp)
    val Small: Shape = RoundedCornerShape(8.dp)
    val Medium: Shape = RoundedCornerShape(12.dp)
    val Large: Shape = RoundedCornerShape(16.dp)
    val ExtraLarge: Shape = RoundedCornerShape(28.dp)
    val Full: Shape = CircleShape

    // Semantic Component Shapes
    val Button: Shape = CircleShape
    val Chip: Shape = RoundedCornerShape(8.dp)
    val SmallCard: Shape = RoundedCornerShape(12.dp)
    val Card: Shape = RoundedCornerShape(16.dp)
    val BentoCard: Shape = RoundedCornerShape(24.dp)
    val HeroCard: Shape = RoundedCornerShape(28.dp)
    val Dialog: Shape = RoundedCornerShape(28.dp)
    val BottomSheet: Shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val Avatar: Shape = CircleShape
}

