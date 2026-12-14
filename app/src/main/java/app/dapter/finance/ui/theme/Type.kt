package app.dapter.finance.ui.theme

import android.os.Build
import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.unit.sp
import app.dapter.finance.R

/**
 * Local Google Sans Flex Font Family
 * Bundled offline in app/src/main/res/font/google_sans_flex.ttf
 * Variable font supporting weight, width, optical size, slant, roundness, and grade axes.
 * Provides 100% offline availability without depending on Google Play Services.
 */
@OptIn(ExperimentalTextApi::class)
val GoogleSansFlexRoundedFontFamily: FontFamily = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
    FontFamily(
        Font(
            resId = R.font.google_sans_flex,
            weight = FontWeight.Normal,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(400),
                FontVariation.Setting("ROND", 100f)
            )
        ),
        Font(
            resId = R.font.google_sans_flex,
            weight = FontWeight.Medium,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(500),
                FontVariation.Setting("ROND", 100f)
            )
        ),
        Font(
            resId = R.font.google_sans_flex,
            weight = FontWeight.SemiBold,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(600),
                FontVariation.Setting("ROND", 100f)
            )
        ),
        Font(
            resId = R.font.google_sans_flex,
            weight = FontWeight.Bold,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(700),
                FontVariation.Setting("ROND", 100f)
            )
        ),
        Font(
            resId = R.font.google_sans_flex,
            weight = FontWeight.ExtraBold,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(800),
                FontVariation.Setting("ROND", 100f)
            )
        ),
        Font(
            resId = R.font.google_sans_flex,
            weight = FontWeight.Black,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(900),
                FontVariation.Setting("ROND", 100f)
            )
        )
    )
} else {
    FontFamily.SansSerif
}

@OptIn(ExperimentalTextApi::class)
val GoogleSansFlexFontFamily: FontFamily = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
    FontFamily(
        Font(
            resId = R.font.google_sans_flex,
            weight = FontWeight.Light,
            variationSettings = FontVariation.Settings(FontVariation.weight(300))
        ),
        Font(
            resId = R.font.google_sans_flex,
            weight = FontWeight.Normal,
            variationSettings = FontVariation.Settings(FontVariation.weight(400))
        ),
        Font(
            resId = R.font.google_sans_flex,
            weight = FontWeight.Medium,
            variationSettings = FontVariation.Settings(FontVariation.weight(500))
        ),
        Font(
            resId = R.font.google_sans_flex,
            weight = FontWeight.SemiBold,
            variationSettings = FontVariation.Settings(FontVariation.weight(600))
        ),
        Font(
            resId = R.font.google_sans_flex,
            weight = FontWeight.Bold,
            variationSettings = FontVariation.Settings(FontVariation.weight(700))
        ),
        Font(
            resId = R.font.google_sans_flex,
            weight = FontWeight.ExtraBold,
            variationSettings = FontVariation.Settings(FontVariation.weight(800))
        ),
        Font(
            resId = R.font.google_sans_flex,
            weight = FontWeight.Black,
            variationSettings = FontVariation.Settings(FontVariation.weight(900))
        )
    )
} else {
    FontFamily(
        Font(resId = R.font.google_sans_flex, weight = FontWeight.Light),
        Font(resId = R.font.google_sans_flex, weight = FontWeight.Normal),
        Font(resId = R.font.google_sans_flex, weight = FontWeight.Medium),
        Font(resId = R.font.google_sans_flex, weight = FontWeight.SemiBold),
        Font(resId = R.font.google_sans_flex, weight = FontWeight.Bold),
        Font(resId = R.font.google_sans_flex, weight = FontWeight.ExtraBold),
        Font(resId = R.font.google_sans_flex, weight = FontWeight.Black)
    )
}

// Backwards-compatible aliases for existing references across codebase
val RobotoFlexFontFamily = GoogleSansFlexFontFamily
val RobocoFlexFontFamily = GoogleSansFlexFontFamily

/**
 * Variable Typography Configuration for Header
 * Controls Weight, Width, Descender Depth, and Height
 * Includes expressive presets from Google Sans Flex visual showcase:
 * ROUNDED, LOUD, DELICATE, ADVENTUROUS, TOUGH, SCIENTIFIC, NEUTRAL, SERAFINA, CONDENSED_TENSION
 */
data class HeaderTypographyConfig(
    val weight: Int = 700,              // Weight (100 - 1000)
    val widthScale: Float = 1.08f,       // Width (Horizontal scaling / wdth axis: 0.80 - 1.35)
    val descenderDepth: Float = -150f,   // Descender Depth (YTDE: -280 to -95)
    val fontSizeSp: Float = 24f,         // Height / Size (18sp - 36sp)
    val lineHeightRatio: Float = 1.25f,  // Line height ratio
    val presetName: String = "Google Sans Flex Rounded",
    val fontChoice: String = "GOOGLE_SANS_FLEX",
    val isItalic: Boolean = false,
    val isUppercase: Boolean = false,
    val letterSpacingSp: Float = -0.2f
) {
    companion object {
        val ROUNDED = HeaderTypographyConfig(
            weight = 700,
            widthScale = 1.08f,
            descenderDepth = -150f,
            fontSizeSp = 24f,
            lineHeightRatio = 1.25f,
            presetName = "Rounded",
            fontChoice = "GOOGLE_SANS_FLEX",
            isItalic = false,
            isUppercase = false,
            letterSpacingSp = -0.2f
        )
        val NEUTRAL = HeaderTypographyConfig(
            weight = 500,
            widthScale = 1.0f,
            descenderDepth = -130f,
            fontSizeSp = 22f,
            lineHeightRatio = 1.25f,
            presetName = "Neutral",
            fontChoice = "GOOGLE_SANS_FLEX",
            isItalic = false,
            isUppercase = false,
            letterSpacingSp = 0f
        )
        val LOUD = HeaderTypographyConfig(
            weight = 950,
            widthScale = 1.20f,
            descenderDepth = -140f,
            fontSizeSp = 26f,
            lineHeightRatio = 1.20f,
            presetName = "LOUD",
            fontChoice = "GOOGLE_SANS_FLEX",
            isItalic = false,
            isUppercase = true,
            letterSpacingSp = 0.5f
        )
        val DELICATE = HeaderTypographyConfig(
            weight = 300,
            widthScale = 1.0f,
            descenderDepth = -110f,
            fontSizeSp = 24f,
            lineHeightRatio = 1.30f,
            presetName = "Delicate",
            fontChoice = "GOOGLE_SANS_FLEX",
            isItalic = true,
            isUppercase = false,
            letterSpacingSp = 0.2f
        )
        val SERAFINA = HeaderTypographyConfig(
            weight = 850,
            widthScale = 1.0f,
            descenderDepth = -140f,
            fontSizeSp = 28f,
            lineHeightRatio = 1.18f,
            presetName = "Serafina",
            fontChoice = "SERAFINA_SERIF",
            isItalic = true,
            isUppercase = false,
            letterSpacingSp = -0.3f
        )
        val CONDENSED_TENSION = HeaderTypographyConfig(
            weight = 900,
            widthScale = 0.92f,
            descenderDepth = -160f,
            fontSizeSp = 28f,
            lineHeightRatio = 1.12f,
            presetName = "Condensed Tension",
            fontChoice = "CONDENSED_PUNCH",
            isItalic = false,
            isUppercase = true,
            letterSpacingSp = -0.6f
        )
        val ADVENTUROUS = HeaderTypographyConfig(
            weight = 700,
            widthScale = 1.15f,
            descenderDepth = -160f,
            fontSizeSp = 24f,
            lineHeightRatio = 1.25f,
            presetName = "Adventurous",
            fontChoice = "SCRIPT_CURSIVE",
            isItalic = false,
            isUppercase = false,
            letterSpacingSp = 0.3f
        )
        val TOUGH = HeaderTypographyConfig(
            weight = 950,
            widthScale = 0.85f,
            descenderDepth = -200f,
            fontSizeSp = 26f,
            lineHeightRatio = 1.20f,
            presetName = "TOUGH",
            fontChoice = "CONDENSED_PUNCH",
            isItalic = false,
            isUppercase = true,
            letterSpacingSp = -0.5f
        )
        val SCIENTIFIC = HeaderTypographyConfig(
            weight = 400,
            widthScale = 1.0f,
            descenderDepth = -120f,
            fontSizeSp = 22f,
            lineHeightRatio = 1.25f,
            presetName = "Scientific",
            fontChoice = "FINANCIAL_MONO",
            isItalic = false,
            isUppercase = false,
            letterSpacingSp = 0.2f
        )

        val ALL_PRESETS = listOf(
            ROUNDED,
            NEUTRAL,
            LOUD,
            DELICATE,
            SERAFINA,
            CONDENSED_TENSION,
            ADVENTUROUS,
            TOUGH,
            SCIENTIFIC
        )
    }

    fun formatText(text: String): String {
        return if (isUppercase) text.uppercase() else text
    }
}

fun createHeaderTextStyle(
    config: HeaderTypographyConfig = HeaderTypographyConfig()
): TextStyle {
    val choice = try {
        M3FontFamilyChoice.valueOf(config.fontChoice)
    } catch (_: Exception) {
        M3FontFamilyChoice.GOOGLE_SANS_FLEX
    }
    val family = getFontFamilyFromChoice(choice)

    return TextStyle(
        fontFamily = family,
        fontWeight = FontWeight(config.weight.coerceIn(100, 1000)),
        fontSize = config.fontSizeSp.sp,
        lineHeight = (config.fontSizeSp * config.lineHeightRatio).sp,
        letterSpacing = config.letterSpacingSp.sp,
        fontStyle = if (config.isItalic) FontStyle.Italic else FontStyle.Normal,
        fontFeatureSettings = "tnum",
        textGeometricTransform = TextGeometricTransform(
            scaleX = config.widthScale.coerceIn(0.7f, 1.4f),
            skewX = if (config.isItalic) -0.25f else 0.0f
        ),
        lineHeightStyle = LineHeightStyle(
            alignment = when {
                config.descenderDepth < -130f -> LineHeightStyle.Alignment.Bottom
                config.descenderDepth > -100f -> LineHeightStyle.Alignment.Top
                else -> LineHeightStyle.Alignment.Proportional
            },
            trim = LineHeightStyle.Trim.None
        )
    )
}

/**
 * Rounded Geometric Typography Style for Numbers and Figures
 * Matching the bold rounded numerals specimen using local Google Sans Flex font
 */
fun TextStyle.tabularMoney(): TextStyle = copy(fontFeatureSettings = "tnum")

fun createRoundedNumberTextStyle(
    fontSize: Float = 36f,
    weight: FontWeight = FontWeight.ExtraBold,
    letterSpacingSp: Float = -1f
): TextStyle {
    return TextStyle(
        fontFamily = GoogleSansFlexFontFamily,
        fontWeight = weight,
        fontSize = fontSize.sp,
        lineHeight = (fontSize * 1.18f).sp,
        letterSpacing = letterSpacingSp.sp,
        fontFeatureSettings = "tnum",
        textGeometricTransform = TextGeometricTransform(scaleX = 1.05f)
    )
}

/**
 * Full 30-Style Material 3 Expressive Typography Scale (15 baseline + 15 *Emphasized)
 * backed by offline Google Sans Flex variable font and tabular numerals (`tnum`).
 */
val Typography = Typography(
    displayLarge = TextStyle(
        fontFamily = GoogleSansFlexRoundedFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 57.sp,
        lineHeight = 64.sp,
        letterSpacing = (-0.25).sp,
        fontFeatureSettings = "tnum"
    ),
    displayMedium = TextStyle(
        fontFamily = GoogleSansFlexRoundedFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 45.sp,
        lineHeight = 52.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum"
    ),
    displaySmall = TextStyle(
        fontFamily = GoogleSansFlexRoundedFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 36.sp,
        lineHeight = 44.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum"
    ),
    headlineLarge = TextStyle(
        fontFamily = GoogleSansFlexRoundedFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = TextStyle(
        fontFamily = GoogleSansFlexRoundedFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum"
    ),
    headlineSmall = TextStyle(
        fontFamily = GoogleSansFlexRoundedFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum"
    ),
    titleLarge = TextStyle(
        fontFamily = GoogleSansFlexRoundedFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum"
    ),
    titleMedium = TextStyle(
        fontFamily = GoogleSansFlexFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp,
        fontFeatureSettings = "tnum"
    ),
    titleSmall = TextStyle(
        fontFamily = GoogleSansFlexFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
        fontFeatureSettings = "tnum"
    ),
    bodyLarge = TextStyle(
        fontFamily = GoogleSansFlexFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp,
        fontFeatureSettings = "tnum"
    ),
    bodyMedium = TextStyle(
        fontFamily = GoogleSansFlexFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.25.sp,
        fontFeatureSettings = "tnum"
    ),
    bodySmall = TextStyle(
        fontFamily = GoogleSansFlexFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp,
        fontFeatureSettings = "tnum"
    ),
    labelLarge = TextStyle(
        fontFamily = GoogleSansFlexFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
        fontFeatureSettings = "tnum"
    ),
    labelMedium = TextStyle(
        fontFamily = GoogleSansFlexFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp,
        fontFeatureSettings = "tnum"
    ),
    labelSmall = TextStyle(
        fontFamily = GoogleSansFlexFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp,
        fontFeatureSettings = "tnum"
    ),
    displayLargeEmphasized = TextStyle(
        fontFamily = GoogleSansFlexRoundedFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 57.sp,
        lineHeight = 64.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum"
    ),
    displayMediumEmphasized = TextStyle(
        fontFamily = GoogleSansFlexRoundedFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 45.sp,
        lineHeight = 52.sp,
        letterSpacing = (-0.25).sp,
        fontFeatureSettings = "tnum"
    ),
    displaySmallEmphasized = TextStyle(
        fontFamily = GoogleSansFlexRoundedFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.15).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineLargeEmphasized = TextStyle(
        fontFamily = GoogleSansFlexRoundedFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.15).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMediumEmphasized = TextStyle(
        fontFamily = GoogleSansFlexRoundedFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.1).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineSmallEmphasized = TextStyle(
        fontFamily = GoogleSansFlexRoundedFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum"
    ),
    titleLargeEmphasized = TextStyle(
        fontFamily = GoogleSansFlexRoundedFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum"
    ),
    titleMediumEmphasized = TextStyle(
        fontFamily = GoogleSansFlexFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp,
        fontFeatureSettings = "tnum"
    ),
    titleSmallEmphasized = TextStyle(
        fontFamily = GoogleSansFlexFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
        fontFeatureSettings = "tnum"
    ),
    bodyLargeEmphasized = TextStyle(
        fontFamily = GoogleSansFlexFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp,
        fontFeatureSettings = "tnum"
    ),
    bodyMediumEmphasized = TextStyle(
        fontFamily = GoogleSansFlexFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.25.sp,
        fontFeatureSettings = "tnum"
    ),
    bodySmallEmphasized = TextStyle(
        fontFamily = GoogleSansFlexFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp,
        fontFeatureSettings = "tnum"
    ),
    labelLargeEmphasized = TextStyle(
        fontFamily = GoogleSansFlexFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
        fontFeatureSettings = "tnum"
    ),
    labelMediumEmphasized = TextStyle(
        fontFamily = GoogleSansFlexFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp,
        fontFeatureSettings = "tnum"
    ),
    labelSmallEmphasized = TextStyle(
        fontFamily = GoogleSansFlexFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp,
        fontFeatureSettings = "tnum"
    )
)
