package app.dapter.finance.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Material 3 Expressive 8-Token Shape Scale:
 * - extraSmall (4.dp): Badges, tooltips, tiny indicators
 * - small (8.dp): Filter chips, category tags, small control pills
 * - medium (12.dp): Sub-cards, nested containers, menus
 * - large (16.dp): List item sub-containers, action FABs
 * - largeIncreased (20.dp): Standard cards, text fields, nav item pills, prominent bento sub-cards
 * - extraLarge (28.dp): Hero cards, dialogs, bottom sheets
 * - extraLargeIncreased (32.dp): Floating navigation bar capsules, large feature sheets
 * - extraExtraLarge (48.dp): Full expressive promotional containers & onboarding cards
 */
val DapterShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    largeIncreased = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
    extraLargeIncreased = RoundedCornerShape(32.dp),
    extraExtraLarge = RoundedCornerShape(48.dp)
)

val Shapes = DapterShapes

// Semantic Component Shape Tokens
val HeroCardShape = DapterShapes.extraLarge
val BentoCardShape = RoundedCornerShape(24.dp)
val CardShape = DapterShapes.largeIncreased
val SubCardShape = DapterShapes.medium
val SmallCardShape = DapterShapes.medium
val ChipShape = DapterShapes.small

val BottomNavPillShape = DapterShapes.extraLargeIncreased
val BottomNavItemPillShape = DapterShapes.largeIncreased
val BottomSheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
val DialogShape = DapterShapes.extraLarge

val ActionFabShape = DapterShapes.large
val CircleAvatarShape = CircleShape
val PillShape = CircleShape
val ButtonShape = CircleShape
