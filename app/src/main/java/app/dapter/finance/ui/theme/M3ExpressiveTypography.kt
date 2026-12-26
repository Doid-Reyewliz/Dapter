package app.dapter.finance.ui.theme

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
import app.dapter.finance.R

/**
 * Material 3 Expressive Typography System
 * Implements all 30 M3 Expressive Type Scales (15 baseline + 15 *Emphasized)
 * and deep typography customization for products to feel cohesive and polished.
 * Default sans-serif typography is backed by local offline Google Sans Flex.
 */

private val googleFontProvider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = R.array.com_google_android_gms_fonts_certs
)

// Expressive Font Families inspired by M3 showcase
// 1. Google Sans Flex (Default Variable Sans, offline bundled)
val M3RobotoFlexFontFamily = GoogleSansFlexFontFamily

// 2. Serafina Expressive Serif (High-contrast elegant display serif)
val M3ExpressiveSerifFontFamily = FontFamily(
    Font(googleFont = GoogleFont("Playfair Display"), fontProvider = googleFontProvider, weight = FontWeight.Normal),
    Font(googleFont = GoogleFont("Playfair Display"), fontProvider = googleFontProvider, weight = FontWeight.SemiBold),
    Font(googleFont = GoogleFont("Playfair Display"), fontProvider = googleFontProvider, weight = FontWeight.Bold),
    Font(googleFont = GoogleFont("Playfair Display"), fontProvider = googleFontProvider, weight = FontWeight.ExtraBold)
)

// 3. Condensed Punch Display (Impactful condensed numerals)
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
    GOOGLE_SANS_FLEX("Google Sans Flex", "Variable Sans", "Expressive width, weight, optical tuning, and rounded geometry"),
    ROBOTO_FLEX("Roboto Flex", "Variable Sans", "Expressive width, weight, and optical tuning"),
    SERAFINA_SERIF("Serafina Serif", "Expressive Serif", "High-contrast editorial italic & display elegance"),
    CONDENSED_PUNCH("Condensed Punch", "Bold Numeral Display", "Condensed vertical impact for numerals & clock headers"),
    GEOMETRIC_NEO("Jakarta Neo", "Clean Neo-Grotesque", "Contemporary geometric precision with friendly curves"),
    FINANCIAL_MONO("Financial Mono", "Tabular Monospace", "Precision data alignment and tech aesthetic"),
    SCRIPT_CURSIVE("Caveat Script", "Handwritten Accent", "Delightful expressive casual accents")
}

fun getFontFamilyFromChoice(choice: M3FontFamilyChoice): FontFamily {
    return when (choice) {
        M3FontFamilyChoice.GOOGLE_SANS_FLEX -> GoogleSansFlexRoundedFontFamily
        M3FontFamilyChoice.ROBOTO_FLEX -> GoogleSansFlexRoundedFontFamily
        M3FontFamilyChoice.SERAFINA_SERIF -> FontFamily.Serif
        M3FontFamilyChoice.CONDENSED_PUNCH -> FontFamily.SansSerif
        M3FontFamilyChoice.GEOMETRIC_NEO -> GoogleSansFlexRoundedFontFamily
        M3FontFamilyChoice.FINANCIAL_MONO -> FontFamily.Monospace
        M3FontFamilyChoice.SCRIPT_CURSIVE -> FontFamily.Cursive
    }
}

/**
 * Complete Expressive Typography & Shape Harmony Configuration
 */
data class M3TypographyHarmonyConfig(
    val fontFamilyChoice: M3FontFamilyChoice = M3FontFamilyChoice.GOOGLE_SANS_FLEX,
    val displayWeight: Int = 800,
    val displayWidthScale: Float = 1.08f,
    val displayLetterSpacingSp: Float = -0.5f,
    val displayFontSizeSp: Float = 28f,
    val displayLineHeightRatio: Float = 1.22f,
    val displayIsItalic: Boolean = false,
    val displayIsUppercase: Boolean = false,
    val headlineWeight: Int = 700,
    val headlineLetterSpacingSp: Float = -0.2f,
    val bodyTrackingSp: Float = 0.25f,
    val labelWeight: Int = 600,
    val labelIsUppercase: Boolean = false,
    val presetName: String = "Harmonic Custom"
) {
    companion object {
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
            presetName = "Serafina Expressive"
        )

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
            presetName = "Condensed Tension"
        )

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
            presetName = "Jakarta Neo"
        )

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
            presetName = "Financial Tabular"
        )

        val ROBOTO_EXPRESSIVE = M3TypographyHarmonyConfig(
            fontFamilyChoice = M3FontFamilyChoice.GOOGLE_SANS_FLEX,
            displayWeight = 800,
            displayWidthScale = 1.10f,
            displayLetterSpacingSp = -0.35f,
            displayFontSizeSp = 28f,
            displayLineHeightRatio = 1.24f,
            displayIsItalic = false,
            displayIsUppercase = false,
            headlineWeight = 700,
            headlineLetterSpacingSp = 0f,
            presetName = "Google Sans Flex Variable"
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
    val family = if (config.fontFamilyChoice == M3FontFamilyChoice.GOOGLE_SANS_FLEX) {
        GoogleSansFlexRoundedFontFamily
    } else {
        getFontFamilyFromChoice(config.fontFamilyChoice)
    }
    return TextStyle(
        fontFamily = family,
        fontWeight = FontWeight(config.displayWeight.coerceIn(100, 1000)),
        fontSize = config.displayFontSizeSp.sp,
        lineHeight = (config.displayFontSizeSp * config.displayLineHeightRatio).sp,
        letterSpacing = config.displayLetterSpacingSp.sp,
        fontStyle = if (config.displayIsItalic) FontStyle.Italic else FontStyle.Normal,
        fontFeatureSettings = "tnum",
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
    val family = if (config.fontFamilyChoice == M3FontFamilyChoice.GOOGLE_SANS_FLEX) {
        GoogleSansFlexRoundedFontFamily
    } else {
        getFontFamilyFromChoice(config.fontFamilyChoice)
    }
    return TextStyle(
        fontFamily = family,
        fontWeight = FontWeight(config.headlineWeight.coerceIn(100, 1000)),
        fontSize = (config.displayFontSizeSp * 0.8f).sp,
        lineHeight = (config.displayFontSizeSp * 0.8f * 1.25f).sp,
        letterSpacing = config.headlineLetterSpacingSp.sp,
        fontStyle = if (config.displayIsItalic) FontStyle.Italic else FontStyle.Normal,
        fontFeatureSettings = "tnum"
    )
}

/**
 * Dynamically builds the complete 30-style M3 Expressive Typography scale (15 baseline + 15 *Emphasized)
 * based on user's [HeaderTypographyConfig], enforcing tabular numerals (`tnum`) across every role.
 */
fun createAppTypography(config: HeaderTypographyConfig): Typography {
    val choice = try {
        M3FontFamilyChoice.valueOf(config.fontChoice)
    } catch (_: Exception) {
        M3FontFamilyChoice.GOOGLE_SANS_FLEX
    }
    val baseFamily = getFontFamilyFromChoice(choice)
    val displayFamily = if (choice == M3FontFamilyChoice.GOOGLE_SANS_FLEX) {
        GoogleSansFlexRoundedFontFamily
    } else {
        baseFamily
    }
    val baseWeight = FontWeight(config.weight.coerceIn(100, 1000))
    val emphasizedDisplayWeight = FontWeight((config.weight + 100).coerceIn(600, 1000))
    val emphasizedHeadlineWeight = FontWeight((config.weight + 50).coerceIn(600, 1000))
    val fontStyle = if (config.isItalic) FontStyle.Italic else FontStyle.Normal
    val transform = TextGeometricTransform(
        scaleX = config.widthScale.coerceIn(0.75f, 1.35f),
        skewX = if (config.isItalic) -0.25f else 0.0f
    )
    val letterSpacing = config.letterSpacingSp.sp
    val tightenedTracking = (config.letterSpacingSp - 0.2f).sp

    return Typography(
        displayLarge = TextStyle(
            fontFamily = displayFamily,
            fontWeight = baseWeight,
            fontSize = 54.sp,
            lineHeight = 62.sp,
            letterSpacing = letterSpacing,
            fontStyle = fontStyle,
            fontFeatureSettings = "tnum",
            textGeometricTransform = transform
        ),
        displayMedium = TextStyle(
            fontFamily = displayFamily,
            fontWeight = baseWeight,
            fontSize = 42.sp,
            lineHeight = 50.sp,
            letterSpacing = letterSpacing,
            fontStyle = fontStyle,
            fontFeatureSettings = "tnum",
            textGeometricTransform = transform
        ),
        displaySmall = TextStyle(
            fontFamily = displayFamily,
            fontWeight = baseWeight,
            fontSize = 34.sp,
            lineHeight = 42.sp,
            letterSpacing = letterSpacing,
            fontStyle = fontStyle,
            fontFeatureSettings = "tnum",
            textGeometricTransform = transform
        ),
        headlineLarge = TextStyle(
            fontFamily = displayFamily,
            fontWeight = baseWeight,
            fontSize = 30.sp,
            lineHeight = 38.sp,
            letterSpacing = letterSpacing,
            fontStyle = fontStyle,
            fontFeatureSettings = "tnum",
            textGeometricTransform = transform
        ),
        headlineMedium = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight((config.weight - 50).coerceIn(300, config.weight.coerceIn(300, 950))),
            fontSize = 26.sp,
            lineHeight = 34.sp,
            letterSpacing = letterSpacing,
            fontStyle = fontStyle,
            fontFeatureSettings = "tnum",
            textGeometricTransform = transform
        ),
        headlineSmall = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight((config.weight - 50).coerceIn(300, config.weight.coerceIn(300, 950))),
            fontSize = 22.sp,
            lineHeight = 30.sp,
            letterSpacing = letterSpacing,
            fontStyle = fontStyle,
            fontFeatureSettings = "tnum",
            textGeometricTransform = transform
        ),
        titleLarge = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight((config.weight - 80).coerceIn(300, config.weight.coerceIn(300, 950))),
            fontSize = 20.sp,
            lineHeight = 26.sp,
            letterSpacing = (config.letterSpacingSp * 0.5f).sp,
            fontStyle = fontStyle,
            fontFeatureSettings = "tnum",
            textGeometricTransform = transform
        ),
        titleMedium = TextStyle(
            fontFamily = baseFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.15.sp,
            fontStyle = fontStyle,
            fontFeatureSettings = "tnum"
        ),
        titleSmall = TextStyle(
            fontFamily = baseFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.1.sp,
            fontStyle = fontStyle,
            fontFeatureSettings = "tnum"
        ),
        bodyLarge = TextStyle(
            fontFamily = baseFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.4.sp,
            fontFeatureSettings = "tnum"
        ),
        bodyMedium = TextStyle(
            fontFamily = baseFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.25.sp,
            fontFeatureSettings = "tnum"
        ),
        bodySmall = TextStyle(
            fontFamily = baseFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.4.sp,
            fontFeatureSettings = "tnum"
        ),
        labelLarge = TextStyle(
            fontFamily = baseFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.1.sp,
            fontStyle = fontStyle,
            fontFeatureSettings = "tnum"
        ),
        labelMedium = TextStyle(
            fontFamily = baseFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.5.sp,
            fontFeatureSettings = "tnum"
        ),
        labelSmall = TextStyle(
            fontFamily = baseFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.5.sp,
            fontFeatureSettings = "tnum"
        ),
        // Emphasized M3 Expressive Type Scale (15 styles)
        displayLargeEmphasized = TextStyle(
            fontFamily = displayFamily,
            fontWeight = emphasizedDisplayWeight,
            fontSize = 54.sp,
            lineHeight = 62.sp,
            letterSpacing = tightenedTracking,
            fontStyle = fontStyle,
            fontFeatureSettings = "tnum",
            textGeometricTransform = transform
        ),
        displayMediumEmphasized = TextStyle(
            fontFamily = displayFamily,
            fontWeight = emphasizedDisplayWeight,
            fontSize = 42.sp,
            lineHeight = 50.sp,
            letterSpacing = tightenedTracking,
            fontStyle = fontStyle,
            fontFeatureSettings = "tnum",
            textGeometricTransform = transform
        ),
        displaySmallEmphasized = TextStyle(
            fontFamily = displayFamily,
            fontWeight = emphasizedDisplayWeight,
            fontSize = 34.sp,
            lineHeight = 42.sp,
            letterSpacing = tightenedTracking,
            fontStyle = fontStyle,
            fontFeatureSettings = "tnum",
            textGeometricTransform = transform
        ),
        headlineLargeEmphasized = TextStyle(
            fontFamily = displayFamily,
            fontWeight = emphasizedDisplayWeight,
            fontSize = 30.sp,
            lineHeight = 38.sp,
            letterSpacing = tightenedTracking,
            fontStyle = fontStyle,
            fontFeatureSettings = "tnum",
            textGeometricTransform = transform
        ),
        headlineMediumEmphasized = TextStyle(
            fontFamily = displayFamily,
            fontWeight = emphasizedHeadlineWeight,
            fontSize = 26.sp,
            lineHeight = 34.sp,
            letterSpacing = tightenedTracking,
            fontStyle = fontStyle,
            fontFeatureSettings = "tnum",
            textGeometricTransform = transform
        ),
        headlineSmallEmphasized = TextStyle(
            fontFamily = displayFamily,
            fontWeight = emphasizedHeadlineWeight,
            fontSize = 22.sp,
            lineHeight = 30.sp,
            letterSpacing = tightenedTracking,
            fontStyle = fontStyle,
            fontFeatureSettings = "tnum",
            textGeometricTransform = transform
        ),
        titleLargeEmphasized = TextStyle(
            fontFamily = displayFamily,
            fontWeight = emphasizedHeadlineWeight,
            fontSize = 20.sp,
            lineHeight = 26.sp,
            letterSpacing = ((config.letterSpacingSp * 0.5f) - 0.1f).sp,
            fontStyle = fontStyle,
            fontFeatureSettings = "tnum",
            textGeometricTransform = transform
        ),
        titleMediumEmphasized = TextStyle(
            fontFamily = baseFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.15.sp,
            fontStyle = fontStyle,
            fontFeatureSettings = "tnum"
        ),
        titleSmallEmphasized = TextStyle(
            fontFamily = baseFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.1.sp,
            fontStyle = fontStyle,
            fontFeatureSettings = "tnum"
        ),
        bodyLargeEmphasized = TextStyle(
            fontFamily = baseFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.15.sp,
            fontFeatureSettings = "tnum"
        ),
        bodyMediumEmphasized = TextStyle(
            fontFamily = baseFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.25.sp,
            fontFeatureSettings = "tnum"
        ),
        bodySmallEmphasized = TextStyle(
            fontFamily = baseFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.4.sp,
            fontFeatureSettings = "tnum"
        ),
        labelLargeEmphasized = TextStyle(
            fontFamily = baseFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.1.sp,
            fontStyle = fontStyle,
            fontFeatureSettings = "tnum"
        ),
        labelMediumEmphasized = TextStyle(
            fontFamily = baseFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.5.sp,
            fontFeatureSettings = "tnum"
        ),
        labelSmallEmphasized = TextStyle(
            fontFamily = baseFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.5.sp,
            fontFeatureSettings = "tnum"
        )
    )
}
