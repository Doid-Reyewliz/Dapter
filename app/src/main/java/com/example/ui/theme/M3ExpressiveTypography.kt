package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.unit.sp
import com.example.R

/**
 * Material 3 Expressive Typography System
 * Implements M3 Type Scales (Display, Headline, Title, Body, Label)
 * and deep typography customization for products to feel cohesive and polished.
 */

private val googleFontProvider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = R.array.com_google_android_gms_fonts_certs
)

// Expressive Font Families inspired by M3 showcase
// 1. Roboto Flex (Default Variable Sans)
val M3RobotoFlexFontFamily = RobotoFlexFontFamily

// 2. Serafina Expressive Serif (High-contrast elegant display serif, matching Photo 1 "Serafina")
val M3ExpressiveSerifFontFamily = FontFamily(
    Font(googleFont = GoogleFont("Playfair Display"), fontProvider = googleFontProvider, weight = FontWeight.Normal),
    Font(googleFont = GoogleFont("Playfair Display"), fontProvider = googleFontProvider, weight = FontWeight.SemiBold),
    Font(googleFont = GoogleFont("Playfair Display"), fontProvider = googleFontProvider, weight = FontWeight.Bold),
    Font(googleFont = GoogleFont("Playfair Display"), fontProvider = googleFontProvider, weight = FontWeight.ExtraBold)
)

// 3. Condensed Punch Display (Impactful condensed numerals, matching Photo 1 clock "07:30 AM")
val M3CondensedPunchFontFamily = FontFamily(
    Font(googleFont = GoogleFont("Oswald"), fontProvider = googleFontProvider, weight = FontWeight.Normal),
    Font(googleFont = GoogleFont("Oswald"), fontProvider = googleFontProvider, weight = FontWeight.Medium),
    Font(googleFont = GoogleFont("Oswald"), fontProvider = googleFontProvider, weight = FontWeight.SemiBold),
    Font(googleFont = GoogleFont("Oswald"), fontProvider = googleFontProvider, weight = FontWeight.Bold)
)

// 4. Geometric Neo-Grotesque
val M3GeometricNeoFontFamily = FontFamily(
    Font(googleFont = GoogleFont("Plus Jakarta Sans"), fontProvider = googleFontProvider, weight = FontWeight.Normal),
    Font(googleFont = GoogleFont("Plus Jakarta Sans"), fontProvider = googleFontProvider, weight = FontWeight.Medium),
    Font(googleFont = GoogleFont("Plus Jakarta Sans"), fontProvider = googleFontProvider, weight = FontWeight.SemiBold),
    Font(googleFont = GoogleFont("Plus Jakarta Sans"), fontProvider = googleFontProvider, weight = FontWeight.Bold)
)

// 5. Financial Tabular Monospace
val M3FinancialMonoFontFamily = FontFamily(
    Font(googleFont = GoogleFont("JetBrains Mono"), fontProvider = googleFontProvider, weight = FontWeight.Normal),
    Font(googleFont = GoogleFont("JetBrains Mono"), fontProvider = googleFontProvider, weight = FontWeight.Medium),
    Font(googleFont = GoogleFont("JetBrains Mono"), fontProvider = googleFontProvider, weight = FontWeight.Bold)
)

// 6. Expressive Script / Cursive
val M3ScriptCursiveFontFamily = FontFamily(
    Font(googleFont = GoogleFont("Caveat"), fontProvider = googleFontProvider, weight = FontWeight.Normal),
    Font(googleFont = GoogleFont("Caveat"), fontProvider = googleFontProvider, weight = FontWeight.Bold)
)

/**
 * Font Family Selection Enum
 */
enum class M3FontFamilyChoice(
    val title: String,
    val subtitle: String,
    val description: String
) {
    ROBOTO_FLEX("Roboto Flex", "Variable Sans", "Expressive width, weight, and optical tuning"),
    SERAFINA_SERIF("Serafina Serif", "Expressive Serif", "High-contrast editorial italic & display elegance"),
    CONDENSED_PUNCH("Condensed Punch", "Bold Numeral Display", "Condensed vertical impact for numerals & clock headers"),
    GEOMETRIC_NEO("Jakarta Neo", "Clean Neo-Grotesque", "Contemporary geometric precision with friendly curves"),
    FINANCIAL_MONO("Financial Mono", "Tabular Monospace", "Precision data alignment and tech aesthetic"),
    SCRIPT_CURSIVE("Caveat Script", "Handwritten Accent", "Delightful expressive casual accents")
}

fun getFontFamilyFromChoice(choice: M3FontFamilyChoice): FontFamily {
    return when (choice) {
        M3FontFamilyChoice.ROBOTO_FLEX -> FontFamily.Default
        M3FontFamilyChoice.SERAFINA_SERIF -> FontFamily.Serif
        M3FontFamilyChoice.CONDENSED_PUNCH -> FontFamily.SansSerif
        M3FontFamilyChoice.GEOMETRIC_NEO -> FontFamily.SansSerif
        M3FontFamilyChoice.FINANCIAL_MONO -> FontFamily.Monospace
        M3FontFamilyChoice.SCRIPT_CURSIVE -> FontFamily.Cursive
    }
}

/**
 * Complete Expressive Typography & Shape Harmony Configuration
 */
data class M3TypographyHarmonyConfig(
    val fontFamilyChoice: M3FontFamilyChoice = M3FontFamilyChoice.ROBOTO_FLEX,
    // Display Style (Large/Medium/Small: reserved for short important numerals or hero titles)
    val displayWeight: Int = 800,
    val displayWidthScale: Float = 1.08f,
    val displayLetterSpacingSp: Float = -0.5f,
    val displayFontSizeSp: Float = 28f,
    val displayLineHeightRatio: Float = 1.22f,
    val displayIsItalic: Boolean = false,
    val displayIsUppercase: Boolean = false,

    // Headline Style (Short high-emphasis text, section titles)
    val headlineWeight: Int = 700,
    val headlineLetterSpacingSp: Float = -0.2f,

    // Body & Label Style
    val bodyTrackingSp: Float = 0.25f,
    val labelWeight: Int = 600,
    val labelIsUppercase: Boolean = false,

    // Shape Harmony Pairing
    val pairedShapeToken: M3ShapeToken = M3ShapeToken.COOKIE_8,
    val tensionSharpCorners: Boolean = false,
    val morphInteractivity: Boolean = true,
    val presetName: String = "Harmonic Custom"
) {
    companion object {
        // Preset 1: Serafina Expressive (Directly from Photo 1 showcase: Italic Serif + Puffy / Cookie shape)
        val SERAFINA = M3TypographyHarmonyConfig(
            fontFamilyChoice = M3FontFamilyChoice.SERAFINA_SERIF,
            displayWeight = 850,
            displayWidthScale = 1.0f,
            displayLetterSpacingSp = -0.3f,
            displayFontSizeSp = 30f,
            displayLineHeightRatio = 1.15f,
            displayIsItalic = true,
            displayIsUppercase = false,
            headlineWeight = 700,
            headlineLetterSpacingSp = 0f,
            pairedShapeToken = M3ShapeToken.PUFFY,
            tensionSharpCorners = false,
            morphInteractivity = true,
            presetName = "Serafina Expressive"
        )

        // Preset 2: Condensed Tension (Directly from Photo 1 clock: Condensed Punch + Tension Arch)
        val CONDENSED_TENSION = M3TypographyHarmonyConfig(
            fontFamilyChoice = M3FontFamilyChoice.CONDENSED_PUNCH,
            displayWeight = 900,
            displayWidthScale = 0.92f,
            displayLetterSpacingSp = -0.8f,
            displayFontSizeSp = 32f,
            displayLineHeightRatio = 1.10f,
            displayIsItalic = false,
            displayIsUppercase = true,
            headlineWeight = 800,
            headlineLetterSpacingSp = -0.3f,
            pairedShapeToken = M3ShapeToken.TENSION_ASYMMETRIC,
            tensionSharpCorners = true,
            morphInteractivity = true,
            presetName = "Condensed Tension"
        )

        // Preset 3: Modern Neo-Grotesque
        val MODERN_NEO = M3TypographyHarmonyConfig(
            fontFamilyChoice = M3FontFamilyChoice.GEOMETRIC_NEO,
            displayWeight = 750,
            displayWidthScale = 1.05f,
            displayLetterSpacingSp = -0.4f,
            displayFontSizeSp = 27f,
            displayLineHeightRatio = 1.25f,
            displayIsItalic = false,
            displayIsUppercase = false,
            headlineWeight = 650,
            headlineLetterSpacingSp = 0f,
            pairedShapeToken = M3ShapeToken.COOKIE_6,
            tensionSharpCorners = false,
            morphInteractivity = true,
            presetName = "Jakarta Neo"
        )

        // Preset 4: Financial Monospace
        val FINANCIAL_PRO = M3TypographyHarmonyConfig(
            fontFamilyChoice = M3FontFamilyChoice.FINANCIAL_MONO,
            displayWeight = 700,
            displayWidthScale = 1.0f,
            displayLetterSpacingSp = -0.5f,
            displayFontSizeSp = 25f,
            displayLineHeightRatio = 1.20f,
            displayIsItalic = false,
            displayIsUppercase = false,
            headlineWeight = 600,
            headlineLetterSpacingSp = 0.2f,
            pairedShapeToken = M3ShapeToken.SLANTED,
            tensionSharpCorners = true,
            morphInteractivity = true,
            presetName = "Financial Tabular"
        )

        // Preset 5: Roboto Flex Variable (Default M3 Expressive)
        val ROBOTO_EXPRESSIVE = M3TypographyHarmonyConfig(
            fontFamilyChoice = M3FontFamilyChoice.ROBOTO_FLEX,
            displayWeight = 800,
            displayWidthScale = 1.10f,
            displayLetterSpacingSp = -0.35f,
            displayFontSizeSp = 28f,
            displayLineHeightRatio = 1.24f,
            displayIsItalic = false,
            displayIsUppercase = false,
            headlineWeight = 700,
            headlineLetterSpacingSp = 0f,
            pairedShapeToken = M3ShapeToken.COOKIE_8,
            tensionSharpCorners = false,
            morphInteractivity = true,
            presetName = "Roboto Flex Variable"
        )

        val ALL_HARMONY_PRESETS = listOf(
            SERAFINA,
            CONDENSED_TENSION,
            MODERN_NEO,
            FINANCIAL_PRO,
            ROBOTO_EXPRESSIVE
        )
    }
}

/**
 * Creates an expressive Display text style matching the user's configuration
 */
fun createExpressiveDisplayTextStyle(config: M3TypographyHarmonyConfig): TextStyle {
    val family = getFontFamilyFromChoice(config.fontFamilyChoice)
    return TextStyle(
        fontFamily = family,
        fontWeight = FontWeight(config.displayWeight.coerceIn(100, 1000)),
        fontSize = config.displayFontSizeSp.sp,
        lineHeight = (config.displayFontSizeSp * config.displayLineHeightRatio).sp,
        letterSpacing = config.displayLetterSpacingSp.sp,
        fontStyle = if (config.displayIsItalic) FontStyle.Italic else FontStyle.Normal,
        textGeometricTransform = TextGeometricTransform(scaleX = config.displayWidthScale.coerceIn(0.7f, 1.4f)),
        lineHeightStyle = LineHeightStyle(
            alignment = LineHeightStyle.Alignment.Proportional,
            trim = LineHeightStyle.Trim.None
        )
    )
}

/**
 * Creates an expressive Headline text style matching the user's configuration
 */
fun createExpressiveHeadlineTextStyle(config: M3TypographyHarmonyConfig): TextStyle {
    val family = getFontFamilyFromChoice(config.fontFamilyChoice)
    return TextStyle(
        fontFamily = family,
        fontWeight = FontWeight(config.headlineWeight.coerceIn(100, 1000)),
        fontSize = (config.displayFontSizeSp * 0.8f).sp,
        lineHeight = (config.displayFontSizeSp * 0.8f * 1.25f).sp,
        letterSpacing = config.headlineLetterSpacingSp.sp,
        fontStyle = if (config.displayIsItalic) FontStyle.Italic else FontStyle.Normal
    )
}

/**
 * Dynamically builds the complete M3 Typography scale based on user's HeaderTypographyConfig.
 * This guarantees font customization impacts every headline, title, body, and label across the app.
 */
fun createAppTypography(config: HeaderTypographyConfig): Typography {
    val choice = try {
        M3FontFamilyChoice.valueOf(config.fontChoice)
    } catch (e: Exception) {
        M3FontFamilyChoice.ROBOTO_FLEX
    }
    val baseFamily = getFontFamilyFromChoice(choice)
    val baseWeight = FontWeight(config.weight.coerceIn(100, 1000))
    val fontStyle = if (config.isItalic) FontStyle.Italic else FontStyle.Normal
    val transform = TextGeometricTransform(scaleX = config.widthScale.coerceIn(0.75f, 1.35f))
    val letterSpacing = config.letterSpacingSp.sp

    return Typography(
        displayLarge = TextStyle(
            fontFamily = baseFamily,
            fontWeight = baseWeight,
            fontSize = 54.sp,
            lineHeight = 62.sp,
            letterSpacing = letterSpacing,
            fontStyle = fontStyle,
            textGeometricTransform = transform
        ),
        displayMedium = TextStyle(
            fontFamily = baseFamily,
            fontWeight = baseWeight,
            fontSize = 42.sp,
            lineHeight = 50.sp,
            letterSpacing = letterSpacing,
            fontStyle = fontStyle,
            textGeometricTransform = transform
        ),
        displaySmall = TextStyle(
            fontFamily = baseFamily,
            fontWeight = baseWeight,
            fontSize = 34.sp,
            lineHeight = 42.sp,
            letterSpacing = letterSpacing,
            fontStyle = fontStyle,
            textGeometricTransform = transform
        ),
        headlineLarge = TextStyle(
            fontFamily = baseFamily,
            fontWeight = baseWeight,
            fontSize = 30.sp,
            lineHeight = 38.sp,
            letterSpacing = letterSpacing,
            fontStyle = fontStyle,
            textGeometricTransform = transform
        ),
        headlineMedium = TextStyle(
            fontFamily = baseFamily,
            fontWeight = FontWeight((config.weight - 50).coerceIn(400, 950)),
            fontSize = 26.sp,
            lineHeight = 34.sp,
            letterSpacing = letterSpacing,
            fontStyle = fontStyle,
            textGeometricTransform = transform
        ),
        headlineSmall = TextStyle(
            fontFamily = baseFamily,
            fontWeight = FontWeight((config.weight - 50).coerceIn(400, 950)),
            fontSize = 22.sp,
            lineHeight = 30.sp,
            letterSpacing = letterSpacing,
            fontStyle = fontStyle,
            textGeometricTransform = transform
        ),
        titleLarge = TextStyle(
            fontFamily = baseFamily,
            fontWeight = FontWeight((config.weight - 80).coerceIn(500, 950)),
            fontSize = 20.sp,
            lineHeight = 26.sp,
            letterSpacing = (config.letterSpacingSp * 0.5f).sp,
            fontStyle = fontStyle,
            textGeometricTransform = transform
        ),
        titleMedium = TextStyle(
            fontFamily = baseFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.15.sp,
            fontStyle = fontStyle
        ),
        titleSmall = TextStyle(
            fontFamily = baseFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.1.sp,
            fontStyle = fontStyle
        ),
        bodyLarge = TextStyle(
            fontFamily = baseFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.4.sp
        ),
        bodyMedium = TextStyle(
            fontFamily = baseFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.25.sp
        ),
        bodySmall = TextStyle(
            fontFamily = baseFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.4.sp
        ),
        labelLarge = TextStyle(
            fontFamily = baseFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.1.sp,
            fontStyle = fontStyle
        ),
        labelMedium = TextStyle(
            fontFamily = baseFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.5.sp
        ),
        labelSmall = TextStyle(
            fontFamily = baseFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.5.sp
        )
    )
}
