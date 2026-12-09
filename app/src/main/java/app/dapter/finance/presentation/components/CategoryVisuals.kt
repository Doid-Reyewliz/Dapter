package app.dapter.finance.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Commute
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalGroceryStore
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Category
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.isDapterDarkTheme

data class CategoryIconOption(
    val key: String,
    val label: String,
    val icon: ImageVector
)

data class CategoryColorOption(
    val hex: String,
    val name: String
)

object CategoryVisualRegistry {
    val icons: List<CategoryIconOption> = listOf(
        CategoryIconOption("shopping_cart", "Groceries", Icons.Default.ShoppingCart),
        CategoryIconOption("local_grocery_store", "Supermarket", Icons.Default.LocalGroceryStore),
        CategoryIconOption("restaurant", "Dining", Icons.Default.Restaurant),
        CategoryIconOption("local_cafe", "Cafe", Icons.Default.LocalCafe),
        CategoryIconOption("fastfood", "Fast Food", Icons.Default.Fastfood),
        CategoryIconOption("directions_car", "Car & Auto", Icons.Default.DirectionsCar),
        CategoryIconOption("local_gas_station", "Fuel", Icons.Default.LocalGasStation),
        CategoryIconOption("commute", "Transit", Icons.Default.Commute),
        CategoryIconOption("directions_bus", "Bus / Metro", Icons.Default.DirectionsBus),
        CategoryIconOption("flight", "Flights", Icons.Default.Flight),
        CategoryIconOption("shopping_bag", "Shopping", Icons.Default.ShoppingBag),
        CategoryIconOption("checkroom", "Apparel", Icons.Default.Checkroom),
        CategoryIconOption("home", "Housing", Icons.Default.Home),
        CategoryIconOption("bolt", "Utilities", Icons.Default.Bolt),
        CategoryIconOption("local_hospital", "Healthcare", Icons.Default.LocalHospital),
        CategoryIconOption("fitness_center", "Fitness", Icons.Default.FitnessCenter),
        CategoryIconOption("movie", "Cinema", Icons.Default.Movie),
        CategoryIconOption("sports_esports", "Gaming", Icons.Default.SportsEsports),
        CategoryIconOption("subscriptions", "Streaming", Icons.Default.Subscriptions),
        CategoryIconOption("school", "Education", Icons.Default.School),
        CategoryIconOption("card_giftcard", "Gifts", Icons.Default.CardGiftcard),
        CategoryIconOption("pets", "Pets", Icons.Default.Pets),
        CategoryIconOption("payments", "Salary", Icons.Default.Payments),
        CategoryIconOption("attach_money", "Income", Icons.Default.AttachMoney),
        CategoryIconOption("trending_up", "Investments", Icons.AutoMirrored.Filled.TrendingUp),
        CategoryIconOption("account_balance", "Banking", Icons.Default.AccountBalance),
        CategoryIconOption("swap_horiz", "Transfers", Icons.Default.SwapHoriz),
        CategoryIconOption("devices", "Tech", Icons.Default.Devices),
        CategoryIconOption("spa", "Beauty & Spa", Icons.Default.Spa),
        CategoryIconOption("work", "Business", Icons.Default.Work),
        CategoryIconOption("receipt", "Bills & Fees", Icons.Default.Receipt),
        CategoryIconOption("star", "General", Icons.Default.Star)
    )

    val colors: List<CategoryColorOption> = listOf(
        CategoryColorOption("#00A887", "Emerald"),
        CategoryColorOption("#00897B", "Teal"),
        CategoryColorOption("#0288D1", "Sky Blue"),
        CategoryColorOption("#1976D2", "Cobalt"),
        CategoryColorOption("#3F51B5", "Indigo"),
        CategoryColorOption("#7B1FA2", "Royal Purple"),
        CategoryColorOption("#AB47BC", "Amethyst"),
        CategoryColorOption("#E91E63", "Neon Pink"),
        CategoryColorOption("#D32F2F", "Crimson"),
        CategoryColorOption("#E64A19", "Deep Orange"),
        CategoryColorOption("#F57C00", "Amber"),
        CategoryColorOption("#FBC02D", "Sun Yellow"),
        CategoryColorOption("#689F38", "Olive"),
        CategoryColorOption("#2E7D32", "Forest Green"),
        CategoryColorOption("#0097A7", "Cyan"),
        CategoryColorOption("#455A64", "Slate Grey")
    )

    private val iconMap: Map<String, ImageVector> = icons.associate { it.key to it.icon }

    fun getIcon(key: String?): ImageVector {
        if (key.isNullOrBlank()) return Icons.Default.Category
        return iconMap[key.lowercase().trim()] ?: Icons.Default.Category
    }

    fun getColor(colorHex: String?): Color {
        if (colorHex.isNullOrBlank()) return Color(0xFF00A887)
        return try {
            val formatted = if (colorHex.startsWith("#")) colorHex else "#$colorHex"
            Color(android.graphics.Color.parseColor(formatted))
        } catch (_: Exception) {
            Color(0xFF00A887)
        }
    }

    /**
     * Unified tonal container color derived from a category's own [catColor] blended onto
     * [baseSurface], ensuring every category keeps its exact identity color across all screens
     * while preserving WCAG AA text contrast on both Light and Dark themes.
     */
    fun getContainerColor(catColor: Color, baseSurface: Color, isDark: Boolean): Color {
        return lerp(baseSurface, catColor, if (isDark) 0.24f else 0.14f)
    }

    fun getBankColor(account: Account?): Color {
        if (account == null) return Color(0xFF78909C)
        return try {
            val hex = account.colorHex.ifBlank { account.bankBrand.defaultColorHex }
            val formatted = if (hex.startsWith("#")) hex else "#$hex"
            Color(android.graphics.Color.parseColor(formatted))
        } catch (_: Exception) {
            when (account.bankBrand) {
                BankBrand.KASPI -> Color(0xFFF14635)
                BankBrand.HALYK -> Color(0xFF008248)
                BankBrand.FREEDOM -> Color(0xFF00A887)
                BankBrand.FORTE -> Color(0xFF941838)
                BankBrand.BEREKE -> Color(0xFF007A3D)
                BankBrand.BCC -> Color(0xFF009688)
                BankBrand.JUSAN -> Color(0xFFFE5000)
                BankBrand.EUBANK -> Color(0xFF1976D2)
                BankBrand.HCB -> Color(0xFFE51937)
                BankBrand.SIMPLY -> Color(0xFFFF7A00)
                BankBrand.CASH -> Color(0xFF3949AB)
                BankBrand.OTHER -> Color(0xFF546E7A)
            }
        }
    }

    @Suppress("UNUSED_PARAMETER")
    fun getCategoryShape(key: String?): Shape {
        return CircleShape
    }
}

/**
 * Category indicator pill with color-coded dot and high-contrast tonal label (`onSurface` over
 * `surfaceContainerLow`), guaranteeing WCAG AA/AAA readability regardless of category hue.
 */
@Composable
fun CategoryPill(
    category: Category?,
    modifier: Modifier = Modifier
) {
    val catColor = CategoryVisualRegistry.getColor(category?.colorHex)
    Surface(
        shape = ChipShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(catColor)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = category?.name ?: "General",
                style = MaterialTheme.typography.labelSmallEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

/**
 * Bank account pill (e.g. Kaspi Gold, Halyk Bonus) displaying a brand-colored dot and
 * WCAG AA-verified [getAccessibleBankBrandTextColor] label on a solid tonal surface.
 */
@Composable
fun BankPill(
    account: Account?,
    modifier: Modifier = Modifier
) {
    if (account == null || account.name.isBlank()) return
    val isDark = isDapterDarkTheme()
    val bankColor = remember(account) { CategoryVisualRegistry.getBankColor(account) }
    val bankTextColor = remember(account.bankBrand, isDark) {
        getAccessibleBankBrandTextColor(account.bankBrand, isDark)
    }

    Surface(
        shape = ChipShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, bankColor.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
        ) {
            BankBrandLogo(
                bankBrand = account.bankBrand,
                size = 14.dp
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = account.name,
                style = MaterialTheme.typography.labelSmallEmphasized,
                color = bankTextColor,
                maxLines = 1
            )
        }
    }
}
