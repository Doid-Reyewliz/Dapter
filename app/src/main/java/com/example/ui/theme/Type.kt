package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextGeometricTransform
import com.example.R

// Google Font Provider for Roboto Flex / Roboco Flex
private val provider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = R.array.com_google_android_gms_fonts_certs
)

private val fontName = GoogleFont("Roboto Flex")

val RobotoFlexFontFamily = FontFamily(
    Font(googleFont = fontName, fontProvider = provider, weight = FontWeight.Normal),
    Font(googleFont = fontName, fontProvider = provider, weight = FontWeight.Medium),
    Font(googleFont = fontName, fontProvider = provider, weight = FontWeight.SemiBold),
    Font(googleFont = fontName, fontProvider = provider, weight = FontWeight.Bold),
    Font(googleFont = fontName, fontProvider = provider, weight = FontWeight.ExtraBold)
)

// Roboco Flex Alias
val RobocoFlexFontFamily = RobotoFlexFontFamily

/**
 * Variable Typography Configuration for Header
 * Controls Weight, Width, Descender Depth, and Height
 * Includes expressive presets from Roboto Flex visual showcase:
 * LOUD, DELICATE, ADVENTUROUS, TOUGH, SCIENTIFIC, ROUNDED, NEUTRAL
 */
data class HeaderTypographyConfig(
    val weight: Int = 700,              // Weight (100 - 1000)
    val widthScale: Float = 1.08f,       // Width (Horizontal scaling / wdth axis: 0.80 - 1.35)
    val descenderDepth: Float = -150f,   // Descender Depth (YTDE: -280 to -95)
    val fontSizeSp: Float = 24f,         // Height / Size (18sp - 36sp)
    val lineHeightRatio: Float = 1.25f,  // Line height ratio
    val presetName: String = "Roboto Flex Rounded",
    val fontChoice: String = "ROBOTO_FLEX",
    val isItalic: Boolean = false,
    val isUppercase: Boolean = false,
    val letterSpacingSp: Float = -0.2f
) {
    companion object {
        // Presets inspired by Roboto Flex and M3 Expressive showcase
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
        val LOUD = HeaderTypographyConfig(
            weight = 950,
            widthScale = 1.20f,
            descenderDepth = -140f,
            fontSizeSp = 26f,
            lineHeightRatio = 1.20f,
            presetName = "LOUD",
            fontChoice = "ROBOTO_FLEX",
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
            fontChoice = "ROBOTO_FLEX",
            isItalic = true,
            isUppercase = false,
            letterSpacingSp = 0.2f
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
        val ROUNDED = HeaderTypographyConfig(
            weight = 700,
            widthScale = 1.08f,
            descenderDepth = -150f,
            fontSizeSp = 24f,
            lineHeightRatio = 1.25f,
            presetName = "Rounded",
            fontChoice = "GEOMETRIC_NEO",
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
            fontChoice = "ROBOTO_FLEX",
            isItalic = false,
            isUppercase = false,
            letterSpacingSp = 0f
        )

        val ALL_PRESETS = listOf(SERAFINA, CONDENSED_TENSION, ROUNDED, LOUD, DELICATE, ADVENTUROUS, TOUGH, SCIENTIFIC, NEUTRAL)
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
    } catch (e: Exception) {
        M3FontFamilyChoice.ROBOTO_FLEX
    }
    val family = getFontFamilyFromChoice(choice)

    return TextStyle(
        fontFamily = family,
        fontWeight = FontWeight(config.weight.coerceIn(100, 1000)),
        fontSize = config.fontSizeSp.sp,
        lineHeight = (config.fontSizeSp * config.lineHeightRatio).sp,
        letterSpacing = config.letterSpacingSp.sp,
        fontStyle = if (config.isItalic) androidx.compose.ui.text.font.FontStyle.Italic else androidx.compose.ui.text.font.FontStyle.Normal,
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
 * Matching the bold rounded numerals specimen (Photo 1: "0123 4578")
 */
fun createRoundedNumberTextStyle(
    fontSize: Float = 36f,
    weight: FontWeight = FontWeight.ExtraBold,
    letterSpacingSp: Float = -1f
): TextStyle {
    return TextStyle(
        fontFamily = RobotoFlexFontFamily,
        fontWeight = weight,
        fontSize = fontSize.sp,
        lineHeight = (fontSize * 1.18f).sp,
        letterSpacing = letterSpacingSp.sp,
        textGeometricTransform = TextGeometricTransform(scaleX = 1.05f)
    )
}

// Expressive Material 3 Typography using Roboto / Roboco Flex
val Typography = Typography(
    displayLarge = TextStyle(
        fontFamily = RobotoFlexFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 57.sp,
        lineHeight = 64.sp,
        letterSpacing = (-0.25).sp
    ),
    displayMedium = TextStyle(
        fontFamily = RobotoFlexFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 45.sp,
        lineHeight = 52.sp,
        letterSpacing = 0.sp
    ),
    displaySmall = TextStyle(
        fontFamily = RobotoFlexFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 44.sp,
        letterSpacing = 0.sp
    ),
    headlineLarge = TextStyle(
        fontFamily = RobotoFlexFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = 0.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = RobotoFlexFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = 0.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = RobotoFlexFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = 0.sp
    ),
    titleLarge = TextStyle(
        fontFamily = RobotoFlexFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp
    ),
    titleMedium = TextStyle(
        fontFamily = RobotoFlexFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp
    ),
    titleSmall = TextStyle(
        fontFamily = RobotoFlexFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = RobotoFlexFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = RobotoFlexFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.25.sp
    ),
    bodySmall = TextStyle(
        fontFamily = RobotoFlexFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    ),
    labelLarge = TextStyle(
        fontFamily = RobotoFlexFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = RobotoFlexFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    ),
    labelSmall = TextStyle(
        fontFamily = RobotoFlexFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    )
)
