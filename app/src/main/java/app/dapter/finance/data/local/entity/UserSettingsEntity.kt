package app.dapter.finance.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_settings")
data class UserSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val name: String = "Alihan",
    val photoUri: String? = null,
    val avatarPreset: String = "kz_monogram",
    val useDynamicColor: Boolean = false,
    val themeMode: String = "SYSTEM",
    val headerWeight: Int = 800,
    val headerWidthScale: Float = 1.10f,
    val headerDescenderDepth: Float = -160f,
    val headerFontSizeSp: Float = 25f,
    val headerLineHeightRatio: Float = 1.28f,
    val headerPresetName: String = "Custom",
    val headerFontChoice: String = "ROBOTO_FLEX",
    val headerIsItalic: Boolean = false,
    val headerIsUppercase: Boolean = false,
    val headerLetterSpacingSp: Float = -0.35f,
    val currency: String = "KZT",
    val offlineModeEnabled: Boolean = true,
    val enableTactileHaptics: Boolean = true,
    val hourlyRate: Double = 0.0,
    val monthlyIncome: Double = 0.0,
    val workingHoursPerWeek: Int = 40,
    val enableTimeCostLens: Boolean = true,
    val enableSmartRoundUp: Boolean = false,
    val roundUpStep: Int = 500,
    val roundUpTargetGoalId: Long? = null,
    val virtualRoundUpSaved: Double = 0.0,
    val totalImpulseSaved: Double = 0.0,
    val lastCashReconciledTime: Long = 0L,
    val lastUpdatedTimestamp: Long = System.currentTimeMillis()
)
