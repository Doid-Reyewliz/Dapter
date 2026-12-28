package app.dapter.finance.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.BakeryDining
import androidx.compose.material.icons.filled.BeachAccess
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Chair
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Commute
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.LocalBar
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalLaundryService
import androidx.compose.material.icons.filled.LocalParking
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PedalBike
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Category
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.OnPrimaryLight
import app.dapter.finance.ui.theme.OnSurfaceLight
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
    /**
     * Curated, deduplicated icon catalog for categories and subcategories.
     * Every entry uses a visually distinct Material glyph (legacy aliases like
     * `local_grocery_store` remain mapped in [iconMap] for backwards compatibility).
     */
    val icons: List<CategoryIconOption> = listOf(
        // Food & Drinks
        CategoryIconOption("shopping_cart", "Groceries", Icons.Default.ShoppingCart),
        CategoryIconOption("restaurant", "Dining", Icons.Default.Restaurant),
        CategoryIconOption("local_cafe", "Cafe", Icons.Default.LocalCafe),
        CategoryIconOption("fastfood", "Fast Food", Icons.Default.Fastfood),
        CategoryIconOption("bakery_dining", "Bakery", Icons.Default.BakeryDining),
        CategoryIconOption("local_bar", "Drinks & Bar", Icons.Default.LocalBar),
        // Transport & Travel
        CategoryIconOption("directions_car", "Car & Auto", Icons.Default.DirectionsCar),
        CategoryIconOption("local_taxi", "Taxi", Icons.Default.LocalTaxi),
        CategoryIconOption("local_gas_station", "Fuel", Icons.Default.LocalGasStation),
        CategoryIconOption("local_parking", "Parking", Icons.Default.LocalParking),
        CategoryIconOption("commute", "Transit", Icons.Default.Commute),
        CategoryIconOption("directions_bus", "Bus / Metro", Icons.Default.DirectionsBus),
        CategoryIconOption("pedal_bike", "Bike / Scooter", Icons.Default.PedalBike),
        CategoryIconOption("flight", "Flights", Icons.Default.Flight),
        CategoryIconOption("hotel", "Hotels", Icons.Default.Hotel),
        CategoryIconOption("beach_access", "Vacation", Icons.Default.BeachAccess),
        // Shopping & Lifestyle
        CategoryIconOption("shopping_bag", "Shopping", Icons.Default.ShoppingBag),
        CategoryIconOption("checkroom", "Apparel", Icons.Default.Checkroom),
        CategoryIconOption("devices", "Tech", Icons.Default.Devices),
        CategoryIconOption("chair", "Home Decor", Icons.Default.Chair),
        CategoryIconOption("local_shipping", "Delivery", Icons.Default.LocalShipping),
        CategoryIconOption("card_giftcard", "Gifts", Icons.Default.CardGiftcard),
        // Home & Bills
        CategoryIconOption("home", "Housing", Icons.Default.Home),
        CategoryIconOption("bolt", "Electricity", Icons.Default.Bolt),
        CategoryIconOption("water_drop", "Water", Icons.Default.WaterDrop),
        CategoryIconOption("wifi", "Internet", Icons.Default.Wifi),
        CategoryIconOption("phone_android", "Mobile", Icons.Default.PhoneAndroid),
        CategoryIconOption("build", "Repairs", Icons.Default.Build),
        CategoryIconOption("local_laundry_service", "Laundry", Icons.Default.LocalLaundryService),
        CategoryIconOption("receipt", "Bills & Fees", Icons.Default.Receipt),
        // Health, Beauty & Family
        CategoryIconOption("local_hospital", "Healthcare", Icons.Default.LocalHospital),
        CategoryIconOption("medication", "Pharmacy", Icons.Default.Medication),
        CategoryIconOption("fitness_center", "Fitness", Icons.Default.FitnessCenter),
        CategoryIconOption("spa", "Beauty & Spa", Icons.Default.Spa),
        CategoryIconOption("content_cut", "Barber / Salon", Icons.Default.ContentCut),
        CategoryIconOption("child_care", "Kids & Family", Icons.Default.ChildCare),
        CategoryIconOption("pets", "Pets", Icons.Default.Pets),
        // Entertainment & Education
        CategoryIconOption("movie", "Cinema", Icons.Default.Movie),
        CategoryIconOption("music_note", "Music", Icons.Default.MusicNote),
        CategoryIconOption("sports_esports", "Gaming", Icons.Default.SportsEsports),
        CategoryIconOption("subscriptions", "Streaming", Icons.Default.Subscriptions),
        CategoryIconOption("school", "Education", Icons.Default.School),
        CategoryIconOption("menu_book", "Books", Icons.Default.MenuBook),
        CategoryIconOption("palette", "Hobbies", Icons.Default.Palette),
        // Finance, Income & Work
        CategoryIconOption("payments", "Salary", Icons.Default.Payments),
        CategoryIconOption("attach_money", "Income", Icons.Default.AttachMoney),
        CategoryIconOption("savings", "Savings", Icons.Default.Savings),
        CategoryIconOption("credit_card", "Cards & BNPL", Icons.Default.CreditCard),
        CategoryIconOption("trending_up", "Investments", Icons.AutoMirrored.Filled.TrendingUp),
        CategoryIconOption("account_balance", "Banking", Icons.Default.AccountBalance),
        CategoryIconOption("swap_horiz", "Transfers", Icons.Default.SwapHoriz),
        CategoryIconOption("percent", "Cashback & Tax", Icons.Default.Percent),
        CategoryIconOption("volunteer_activism", "Charity", Icons.Default.VolunteerActivism),
        CategoryIconOption("work", "Business", Icons.Default.Work),
        CategoryIconOption("star", "General", Icons.Default.Star)
    )

    val colors: List<CategoryColorOption> = listOf(
        CategoryColorOption("#00A887", "Emerald"),
        CategoryColorOption("#00897B", "Teal"),
        CategoryColorOption("#0097A7", "Cyan"),
        CategoryColorOption("#0288D1", "Sky Blue"),
        CategoryColorOption("#1976D2", "Cobalt"),
        CategoryColorOption("#3F51B5", "Indigo"),
        CategoryColorOption("#5E35B1", "Deep Violet"),
        CategoryColorOption("#7B1FA2", "Royal Purple"),
        CategoryColorOption("#AB47BC", "Amethyst"),
        CategoryColorOption("#E91E63", "Neon Pink"),
        CategoryColorOption("#D32F2F", "Crimson"),
        CategoryColorOption("#FF5252", "Coral Red"),
        CategoryColorOption("#E64A19", "Deep Orange"),
        CategoryColorOption("#F57C00", "Amber"),
        CategoryColorOption("#FBC02D", "Sun Yellow"),
        CategoryColorOption("#689F38", "Olive"),
        CategoryColorOption("#2E7D32", "Forest Green"),
        CategoryColorOption("#795548", "Espresso"),
        CategoryColorOption("#607D8B", "Steel Blue"),
        CategoryColorOption("#455A64", "Slate Grey")
    )

    private val legacyIconAliases: Map<String, ImageVector> = mapOf(
        "local_grocery_store" to Icons.Default.ShoppingCart
    )

    private val iconMap: Map<String, ImageVector> =
        legacyIconAliases + icons.associate { it.key to it.icon }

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

    fun colorToHex(color: Color): String {
        val argb = color.toArgb()
        return String.format("#%06X", argb and 0xFFFFFF)
    }

    fun hexToHsv(hex: String): FloatArray {
        val hsv = FloatArray(3)
        val c = getColor(hex)
        android.graphics.Color.colorToHSV(c.toArgb(), hsv)
        return hsv
    }

    fun hsvToHex(hue: Float, saturation: Float, value: Float): String {
        val argb = android.graphics.Color.HSVToColor(
            floatArrayOf(
                hue.coerceIn(0f, 360f),
                saturation.coerceIn(0f, 1f),
                value.coerceIn(0f, 1f)
            )
        )
        return String.format("#%06X", argb and 0xFFFFFF)
    }
}

/**
 * Reusable interactive color palette combining curated swatches with a live full-spectrum
 * Hue bar + Saturation & Brightness sliders so users can pick any custom `#RRGGBB` color.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InteractiveCategoryColorPicker(
    selectedColorHex: String,
    onSelectColorHex: (String) -> Unit,
    swatchTestTagPrefix: String = "color_swatch_",
    modifier: Modifier = Modifier
) {
    val tactile = rememberTactileFeedback()
    val initialHsv = remember(selectedColorHex) { CategoryVisualRegistry.hexToHsv(selectedColorHex) }
    var hue by remember(selectedColorHex) { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember(selectedColorHex) { mutableFloatStateOf(initialHsv[1].coerceAtLeast(0.15f)) }
    var brightness by remember(selectedColorHex) { mutableFloatStateOf(initialHsv[2].coerceAtLeast(0.25f)) }

    val hueGradientColors = remember {
        listOf(
            Color(0xFFFF0000),
            Color(0xFFFFFF00),
            Color(0xFF00FF00),
            Color(0xFF00FFFF),
            Color(0xFF0000FF),
            Color(0xFFFF00FF),
            Color(0xFFFF0000)
        )
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // 1. Curated Swatches
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            CategoryVisualRegistry.colors.forEach { colorOption ->
                val isSelected = selectedColorHex.equals(colorOption.hex, ignoreCase = true)
                val optColor = CategoryVisualRegistry.getColor(colorOption.hex)
                val checkTint = if (optColor.luminance() > 0.4f) OnSurfaceLight else OnPrimaryLight

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable {
                            tactile.onToggle()
                            onSelectColorHex(colorOption.hex)
                        }
                        .testTag("$swatchTestTagPrefix${colorOption.hex}"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(optColor)
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Selected",
                                tint = checkTint,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 2. Full-Spectrum Custom Palette Bar (Hue + Saturation + Brightness)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("custom_color_spectrum_palette")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Палитра оттенков",
                        style = MaterialTheme.typography.labelSmallEmphasized,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(CategoryVisualRegistry.getColor(selectedColorHex))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                        )
                        Text(
                            text = selectedColorHex.uppercase(),
                            style = MaterialTheme.typography.labelSmallEmphasized,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("custom_color_hex_label")
                        )
                    }
                }

                // Interactive Rainbow Hue Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .testTag("custom_color_hue_bar")
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                val fraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                hue = fraction * 360f
                                onSelectColorHex(CategoryVisualRegistry.hsvToHex(hue, saturation, brightness))
                            }
                        }
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures { change, _ ->
                                change.consume()
                                val fraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                hue = fraction * 360f
                                onSelectColorHex(CategoryVisualRegistry.hsvToHex(hue, saturation, brightness))
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(brush = Brush.horizontalGradient(hueGradientColors))
                        val thumbX = (hue / 360f).coerceIn(0f, 1f) * size.width
                        drawCircle(
                            color = Color.White,
                            radius = size.height * 0.42f,
                            center = Offset(thumbX, size.height / 2f)
                        )
                        drawCircle(
                            color = CategoryVisualRegistry.getColor(
                                CategoryVisualRegistry.hsvToHex(hue, 1f, 1f)
                            ),
                            radius = size.height * 0.28f,
                            center = Offset(thumbX, size.height / 2f)
                        )
                    }
                }

                // Saturation & Brightness compact sliders
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Насыщенность",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = saturation,
                            onValueChange = { s ->
                                saturation = s
                                onSelectColorHex(CategoryVisualRegistry.hsvToHex(hue, saturation, brightness))
                            },
                            valueRange = 0.15f..1f,
                            colors = SliderDefaults.colors(
                                thumbColor = CategoryVisualRegistry.getColor(selectedColorHex),
                                activeTrackColor = CategoryVisualRegistry.getColor(selectedColorHex)
                            ),
                            modifier = Modifier.height(28.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Яркость",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = brightness,
                            onValueChange = { v ->
                                brightness = v
                                onSelectColorHex(CategoryVisualRegistry.hsvToHex(hue, saturation, brightness))
                            },
                            valueRange = 0.25f..1f,
                            colors = SliderDefaults.colors(
                                thumbColor = CategoryVisualRegistry.getColor(selectedColorHex),
                                activeTrackColor = CategoryVisualRegistry.getColor(selectedColorHex)
                            ),
                            modifier = Modifier.height(28.dp)
                        )
                    }
                }
            }
        }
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
 * Bank account pill (e.g. Kaspi Gold, Halyk Bonus) displaying the bank's circular logo and
 * WCAG AA-verified [getAccessibleBankBrandTextColor] label on a clean borderless tonal surface.
 */
@Composable
fun BankPill(
    account: Account?,
    modifier: Modifier = Modifier
) {
    if (account == null || account.name.isBlank()) return
    val isDark = isDapterDarkTheme()
    val bankTextColor = remember(account.bankBrand, isDark) {
        getAccessibleBankBrandTextColor(account.bankBrand, isDark)
    }

    Surface(
        shape = ChipShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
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
