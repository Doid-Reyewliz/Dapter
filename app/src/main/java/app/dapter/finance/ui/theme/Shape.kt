package app.dapter.finance.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Material 3 Shape Scale with Rounded Container Geometry.
 * Implements the Sleek mockup aesthetic:
 * - Extra-small (4.dp): Badges, tooltips, tiny indicators
 * - Small (10.dp): Filter chips, category tags, small control pills
 * - Medium (14.dp): Sub-cards, nested containers, menus
 * - Large (16.dp): Standard cards, text fields, list item containers
 * - Extra-large (28.dp): Hero cards, dialogs, bottom sheets, floating nav pill
 */
val Shapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

// Semantic Component Shape Tokens
val HeroCardShape = RoundedCornerShape(28.dp)
val BentoCardShape = RoundedCornerShape(24.dp)
val CardShape = RoundedCornerShape(16.dp)
val SubCardShape = RoundedCornerShape(14.dp)
val SmallCardShape = RoundedCornerShape(12.dp)
val ChipShape = RoundedCornerShape(10.dp)

val BottomNavPillShape = RoundedCornerShape(28.dp)
val BottomNavItemPillShape = RoundedCornerShape(20.dp)
val BottomSheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
val DialogShape = RoundedCornerShape(28.dp)

val ActionFabShape = CircleShape
val CircleAvatarShape = CircleShape
val PillShape = CircleShape
val ButtonShape = CircleShape
