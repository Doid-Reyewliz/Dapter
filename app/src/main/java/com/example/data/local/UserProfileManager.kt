package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import com.example.data.local.dao.UserSettingsDao
import com.example.data.local.entity.UserSettingsEntity
import com.example.ui.theme.HeaderTypographyConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

enum class DashboardWidget {
    ACCOUNTS,
    NET_WORTH_HISTORY,
    DAILY_ALLOWANCE_AND_BUDGETS,
    RECENT_ACTIVITY,
    SPENDING_DISTRIBUTION,
    CONTRIBUTION_HEATMAP,
    CASHFLOW_FORECAST,
    LEAK_HUNTER,
    IMPULSE_COOLDOWN,
    FINANCIAL_HEALTH;

    companion object {
        val DEFAULT_ORDER: List<DashboardWidget> = entries.toList()

        fun encodeList(widgets: List<DashboardWidget>): String =
            widgets.distinct().joinToString(",") { it.name }

        fun decodeOrder(raw: String?): List<DashboardWidget> {
            if (raw.isNullOrBlank()) return DEFAULT_ORDER
            val parsed = raw.split(",")
                .mapNotNull { token -> entries.firstOrNull { it.name == token.trim() } }
                .distinct()
            val missing = entries.filter { it !in parsed }
            return parsed + missing
        }

        fun encodeSet(widgets: Set<DashboardWidget>): String =
            widgets.joinToString(",") { it.name }

        fun decodeSet(raw: String?): Set<DashboardWidget> {
            if (raw.isNullOrBlank()) return emptySet()
            return raw.split(",")
                .mapNotNull { token -> entries.firstOrNull { it.name == token.trim() } }
                .toSet()
        }
    }
}

data class UserProfile(
    val name: String = "Alihan",
    val photoUri: String? = null,
    val avatarPreset: String = "kz_monogram",
    val useDynamicColor: Boolean = false,
    val themeMode: String = "SYSTEM", // "SYSTEM", "LIGHT", "DARK"
    val appLanguage: String = "kk", // "kk" (DEFAULT), "ru", "en"
    val headerConfig: HeaderTypographyConfig = HeaderTypographyConfig.ROUNDED,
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
    val enableGlassmorphism: Boolean = true,
    val dashboardWidgetOrder: List<DashboardWidget> = DashboardWidget.DEFAULT_ORDER,
    val hiddenDashboardWidgets: Set<DashboardWidget> = emptySet(),
    val hasCompletedSpotlightTutorial: Boolean = false
)

class UserProfileManager(
    context: Context,
    private val userSettingsDao: UserSettingsDao? = null,
    private val coroutineScope: CoroutineScope? = null
) {
    private val appContext: Context = context.applicationContext
    private val prefs: SharedPreferences = appContext.getSharedPreferences("user_profile_prefs", Context.MODE_PRIVATE)

    private val _profileFlow = MutableStateFlow(loadProfile())
    val profileFlow: StateFlow<UserProfile> = _profileFlow.asStateFlow()

    init {
        // Observe Room UserSettingsDao for real-time reactivity from offline Room database
        coroutineScope?.launch(Dispatchers.IO) {
            userSettingsDao?.getUserSettingsFlow()?.collect { entity ->
                if (entity != null) {
                    val candidatePhotoUri = entity.photoUri ?: prefs.getString("user_photo_uri", null)
                    val resolvedPhotoUri = validateOrResolvePhotoUri(candidatePhotoUri)
                    val roomProfile = UserProfile(
                        name = entity.name,
                        photoUri = resolvedPhotoUri,
                        avatarPreset = entity.avatarPreset,
                        useDynamicColor = entity.useDynamicColor,
                        themeMode = entity.themeMode,
                        appLanguage = prefs.getString("app_language", "kk") ?: "kk",
                        headerConfig = HeaderTypographyConfig(
                            weight = entity.headerWeight,
                            widthScale = entity.headerWidthScale,
                            descenderDepth = entity.headerDescenderDepth,
                            fontSizeSp = entity.headerFontSizeSp,
                            lineHeightRatio = entity.headerLineHeightRatio,
                            presetName = entity.headerPresetName,
                            fontChoice = entity.headerFontChoice,
                            isItalic = entity.headerIsItalic,
                            isUppercase = entity.headerIsUppercase,
                            letterSpacingSp = entity.headerLetterSpacingSp
                        ),
                        hourlyRate = entity.hourlyRate,
                        monthlyIncome = entity.monthlyIncome,
                        workingHoursPerWeek = entity.workingHoursPerWeek,
                        enableTimeCostLens = entity.enableTimeCostLens,
                        enableSmartRoundUp = entity.enableSmartRoundUp,
                        roundUpStep = entity.roundUpStep,
                        roundUpTargetGoalId = entity.roundUpTargetGoalId,
                        virtualRoundUpSaved = entity.virtualRoundUpSaved,
                        totalImpulseSaved = entity.totalImpulseSaved,
                        lastCashReconciledTime = entity.lastCashReconciledTime,
                        enableGlassmorphism = entity.enableGlassmorphism,
                        dashboardWidgetOrder = DashboardWidget.decodeOrder(entity.dashboardWidgetOrder),
                        hiddenDashboardWidgets = DashboardWidget.decodeSet(entity.hiddenDashboardWidgets),
                        hasCompletedSpotlightTutorial = entity.hasCompletedSpotlightTutorial
                    )
                    _profileFlow.value = roomProfile

                    // Sync SharedPreferences
                    if (resolvedPhotoUri != prefs.getString("user_photo_uri", null)) {
                        if (resolvedPhotoUri != null) {
                            prefs.edit().putString("user_photo_uri", resolvedPhotoUri).apply()
                        } else {
                            prefs.edit().remove("user_photo_uri").apply()
                        }
                    }

                    // Sync Room if entity had an obsolete URI or null while valid avatar file exists
                    if (resolvedPhotoUri != entity.photoUri) {
                        persistToRoom(roomProfile)
                    }
                } else {
                    // Seed initial settings into Room if empty
                    persistToRoom(_profileFlow.value)
                }
            }
        }
    }

    private fun loadProfile(): UserProfile {
        val savedPhotoUri = prefs.getString("user_photo_uri", null)
        val resolvedPhotoUri = validateOrResolvePhotoUri(savedPhotoUri)
        return UserProfile(
            name = prefs.getString("user_name", "Alihan") ?: "Alihan",
            photoUri = resolvedPhotoUri,
            avatarPreset = prefs.getString("user_avatar_preset", "kz_monogram") ?: "kz_monogram",
            useDynamicColor = prefs.getBoolean("use_dynamic_color", false),
            themeMode = prefs.getString("theme_mode", "SYSTEM") ?: "SYSTEM",
            appLanguage = prefs.getString("app_language", "kk") ?: "kk",
            headerConfig = HeaderTypographyConfig(
                weight = prefs.getInt("header_weight", 800),
                widthScale = prefs.getFloat("header_width", 1.10f),
                descenderDepth = prefs.getFloat("header_descender", -160f),
                fontSizeSp = prefs.getFloat("header_font_size", 25f),
                lineHeightRatio = prefs.getFloat("header_line_height", 1.28f),
                presetName = prefs.getString("header_preset_name", "Harmonic") ?: "Harmonic",
                fontChoice = prefs.getString("header_font_choice", "ROBOTO_FLEX") ?: "ROBOTO_FLEX",
                isItalic = prefs.getBoolean("header_is_italic", false),
                isUppercase = prefs.getBoolean("header_is_uppercase", false),
                letterSpacingSp = prefs.getFloat("header_letter_spacing", -0.35f)
            ),
            hourlyRate = prefs.getFloat("hourly_rate", 0f).toDouble(),
            monthlyIncome = prefs.getFloat("monthly_income", 0f).toDouble(),
            workingHoursPerWeek = prefs.getInt("working_hours_per_week", 40),
            enableTimeCostLens = prefs.getBoolean("enable_time_cost_lens", true),
            enableSmartRoundUp = prefs.getBoolean("enable_smart_round_up", false),
            roundUpStep = prefs.getInt("round_up_step", 500),
            roundUpTargetGoalId = if (prefs.contains("round_up_target_goal_id")) prefs.getLong("round_up_target_goal_id", -1L).takeIf { it != -1L } else null,
            virtualRoundUpSaved = prefs.getFloat("virtual_round_up_saved", 0f).toDouble(),
            totalImpulseSaved = prefs.getFloat("total_impulse_saved", 0f).toDouble(),
            lastCashReconciledTime = prefs.getLong("last_cash_reconciled_time", 0L),
            enableGlassmorphism = prefs.getBoolean("enable_glassmorphism", true),
            dashboardWidgetOrder = DashboardWidget.decodeOrder(prefs.getString("dashboard_widget_order", null)),
            hiddenDashboardWidgets = DashboardWidget.decodeSet(prefs.getString("hidden_dashboard_widgets", null)),
            hasCompletedSpotlightTutorial = prefs.getBoolean("has_completed_spotlight_tutorial", false)
        )
    }

    private fun validateOrResolvePhotoUri(rawUri: String?): String? {
        val avatarFile = File(appContext.filesDir, "user_avatar.jpg")

        if (rawUri.isNullOrBlank()) {
            return if (avatarFile.exists() && avatarFile.length() > 0) {
                Uri.fromFile(avatarFile).toString() + "?t=${avatarFile.lastModified()}"
            } else {
                null
            }
        }

        // Migrate transient content:// URI if still accessible
        if (rawUri.startsWith("content://")) {
            try {
                val parsed = Uri.parse(rawUri)
                val bytes = appContext.contentResolver.openInputStream(parsed)?.use { it.readBytes() }
                if (bytes != null && bytes.isNotEmpty()) {
                    avatarFile.writeBytes(bytes)
                    val localUri = Uri.fromFile(avatarFile).toString() + "?t=${System.currentTimeMillis()}"
                    prefs.edit().putString("user_photo_uri", localUri).apply()
                    return localUri
                }
            } catch (e: Exception) {
                // Permission revoked or not accessible
            }
            return if (avatarFile.exists() && avatarFile.length() > 0) {
                val localUri = Uri.fromFile(avatarFile).toString() + "?t=${avatarFile.lastModified()}"
                prefs.edit().putString("user_photo_uri", localUri).apply()
                localUri
            } else {
                prefs.edit().remove("user_photo_uri").apply()
                null
            }
        }

        // Validate file:// URI
        if (rawUri.startsWith("file://")) {
            val parsed = Uri.parse(rawUri)
            val filePath = parsed.path
            if (filePath != null) {
                val file = File(filePath)
                if (file.exists() && file.length() > 0) {
                    return rawUri
                }
            }
            return if (avatarFile.exists() && avatarFile.length() > 0) {
                val localUri = Uri.fromFile(avatarFile).toString() + "?t=${avatarFile.lastModified()}"
                prefs.edit().putString("user_photo_uri", localUri).apply()
                localUri
            } else {
                prefs.edit().remove("user_photo_uri").apply()
                null
            }
        }

        return rawUri
    }

    private fun persistToRoom(profile: UserProfile) {
        coroutineScope?.launch(Dispatchers.IO) {
            userSettingsDao?.insertOrUpdateSettings(
                UserSettingsEntity(
                    id = 1,
                    name = profile.name,
                    photoUri = profile.photoUri,
                    avatarPreset = profile.avatarPreset,
                    useDynamicColor = profile.useDynamicColor,
                    themeMode = profile.themeMode,
                    headerWeight = profile.headerConfig.weight,
                    headerWidthScale = profile.headerConfig.widthScale,
                    headerDescenderDepth = profile.headerConfig.descenderDepth,
                    headerFontSizeSp = profile.headerConfig.fontSizeSp,
                    headerLineHeightRatio = profile.headerConfig.lineHeightRatio,
                    headerPresetName = profile.headerConfig.presetName,
                    headerFontChoice = profile.headerConfig.fontChoice,
                    headerIsItalic = profile.headerConfig.isItalic,
                    headerIsUppercase = profile.headerConfig.isUppercase,
                    headerLetterSpacingSp = profile.headerConfig.letterSpacingSp,
                    hourlyRate = profile.hourlyRate,
                    monthlyIncome = profile.monthlyIncome,
                    workingHoursPerWeek = profile.workingHoursPerWeek,
                    enableTimeCostLens = profile.enableTimeCostLens,
                    enableSmartRoundUp = profile.enableSmartRoundUp,
                    roundUpStep = profile.roundUpStep,
                    roundUpTargetGoalId = profile.roundUpTargetGoalId,
                    virtualRoundUpSaved = profile.virtualRoundUpSaved,
                    totalImpulseSaved = profile.totalImpulseSaved,
                    lastCashReconciledTime = profile.lastCashReconciledTime,
                    enableGlassmorphism = profile.enableGlassmorphism,
                    dashboardWidgetOrder = DashboardWidget.encodeList(profile.dashboardWidgetOrder),
                    hiddenDashboardWidgets = DashboardWidget.encodeSet(profile.hiddenDashboardWidgets),
                    hasCompletedSpotlightTutorial = profile.hasCompletedSpotlightTutorial
                )
            )
        }
    }

    fun updateName(name: String) {
        val safeName = name.trim().ifEmpty { "User" }
        prefs.edit().putString("user_name", safeName).apply()
        val updated = _profileFlow.value.copy(name = safeName)
        _profileFlow.value = updated
        persistToRoom(updated)
    }

    fun updatePhotoUri(uriString: String?) {
        val finalUriString: String? = if (uriString != null && uriString.startsWith("content://")) {
            try {
                val parsed = Uri.parse(uriString)
                val bytes = appContext.contentResolver.openInputStream(parsed)?.use { it.readBytes() }
                if (bytes != null && bytes.isNotEmpty()) {
                    val avatarFile = File(appContext.filesDir, "user_avatar.jpg")
                    avatarFile.writeBytes(bytes)
                    Uri.fromFile(avatarFile).toString() + "?t=${System.currentTimeMillis()}"
                } else {
                    uriString
                }
            } catch (e: Exception) {
                uriString
            }
        } else {
            uriString
        }

        if (finalUriString != null) {
            prefs.edit().putString("user_photo_uri", finalUriString).apply()
        } else {
            prefs.edit().remove("user_photo_uri").apply()
            deleteAvatarFile()
        }
        val updated = _profileFlow.value.copy(photoUri = finalUriString)
        _profileFlow.value = updated
        persistToRoom(updated)
    }

    fun updateAvatarPreset(preset: String) {
        prefs.edit()
            .putString("user_avatar_preset", preset)
            .remove("user_photo_uri")
            .apply()
        deleteAvatarFile()
        val updated = _profileFlow.value.copy(avatarPreset = preset, photoUri = null)
        _profileFlow.value = updated
        persistToRoom(updated)
    }

    fun saveAvatarFromUri(uri: Uri): String? {
        return try {
            val bytes = appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes != null && bytes.isNotEmpty()) {
                val avatarFile = File(appContext.filesDir, "user_avatar.jpg")
                avatarFile.writeBytes(bytes)
                val localUri = Uri.fromFile(avatarFile).toString() + "?t=${System.currentTimeMillis()}"
                updatePhotoUri(localUri)
                localUri
            } else null
        } catch (e: Exception) {
            null
        }
    }

    fun deleteAvatar() {
        deleteAvatarFile()
        updatePhotoUri(null)
    }

    private fun deleteAvatarFile() {
        try {
            val avatarFile = File(appContext.filesDir, "user_avatar.jpg")
            if (avatarFile.exists()) {
                avatarFile.delete()
            }
        } catch (e: Exception) {
            // ignore
        }
    }

    fun setDynamicColor(enabled: Boolean) {
        prefs.edit().putBoolean("use_dynamic_color", enabled).apply()
        val updated = _profileFlow.value.copy(useDynamicColor = enabled)
        _profileFlow.value = updated
        persistToRoom(updated)
    }

    fun setThemeMode(mode: String) {
        val safeMode = when (mode.uppercase()) {
            "LIGHT", "DARK" -> mode.uppercase()
            else -> "SYSTEM"
        }
        prefs.edit().putString("theme_mode", safeMode).apply()
        val updated = _profileFlow.value.copy(themeMode = safeMode)
        _profileFlow.value = updated
        persistToRoom(updated)
    }

    fun setAppLanguage(lang: String) {
        val safeLang = when (lang.lowercase()) {
            "ru" -> "ru"
            "en" -> "en"
            else -> "kk"
        }
        prefs.edit().putString("app_language", safeLang).apply()
        val updated = _profileFlow.value.copy(appLanguage = safeLang)
        _profileFlow.value = updated
    }

    fun toggleDarkMode(currentIsDark: Boolean) {
        val newMode = if (currentIsDark) "LIGHT" else "DARK"
        setThemeMode(newMode)
    }

    fun updateHeaderConfig(config: HeaderTypographyConfig) {
        prefs.edit()
            .putInt("header_weight", config.weight)
            .putFloat("header_width", config.widthScale)
            .putFloat("header_descender", config.descenderDepth)
            .putFloat("header_font_size", config.fontSizeSp)
            .putFloat("header_line_height", config.lineHeightRatio)
            .putString("header_preset_name", config.presetName)
            .putString("header_font_choice", config.fontChoice)
            .putBoolean("header_is_italic", config.isItalic)
            .putBoolean("header_is_uppercase", config.isUppercase)
            .putFloat("header_letter_spacing", config.letterSpacingSp)
            .apply()
        val updated = _profileFlow.value.copy(headerConfig = config)
        _profileFlow.value = updated
        persistToRoom(updated)
    }

    fun resetHeaderConfig() {
        val defaultHeader = HeaderTypographyConfig(
            weight = 800,
            widthScale = 1.10f,
            descenderDepth = -160f,
            fontSizeSp = 25f,
            lineHeightRatio = 1.28f
        )
        updateHeaderConfig(defaultHeader)
    }

    fun updateTimeCostSettings(hourlyRate: Double, monthlyIncome: Double, workingHoursPerWeek: Int, enabled: Boolean) {
        prefs.edit()
            .putFloat("hourly_rate", hourlyRate.toFloat())
            .putFloat("monthly_income", monthlyIncome.toFloat())
            .putInt("working_hours_per_week", workingHoursPerWeek)
            .putBoolean("enable_time_cost_lens", enabled)
            .apply()
        val updated = _profileFlow.value.copy(
            hourlyRate = hourlyRate,
            monthlyIncome = monthlyIncome,
            workingHoursPerWeek = workingHoursPerWeek,
            enableTimeCostLens = enabled
        )
        _profileFlow.value = updated
        persistToRoom(updated)
    }

    fun updateSmartRoundUpSettings(enabled: Boolean, step: Int, targetGoalId: Long?) {
        val editor = prefs.edit()
            .putBoolean("enable_smart_round_up", enabled)
            .putInt("round_up_step", step)
        if (targetGoalId != null) {
            editor.putLong("round_up_target_goal_id", targetGoalId)
        } else {
            editor.remove("round_up_target_goal_id")
        }
        editor.apply()
        val updated = _profileFlow.value.copy(
            enableSmartRoundUp = enabled,
            roundUpStep = step,
            roundUpTargetGoalId = targetGoalId
        )
        _profileFlow.value = updated
        persistToRoom(updated)
    }

    fun addVirtualRoundUpSaved(amount: Double) {
        val newTotal = _profileFlow.value.virtualRoundUpSaved + amount
        prefs.edit().putFloat("virtual_round_up_saved", newTotal.toFloat()).apply()
        val updated = _profileFlow.value.copy(virtualRoundUpSaved = newTotal)
        _profileFlow.value = updated
        persistToRoom(updated)
    }

    fun addTotalImpulseSaved(amount: Double) {
        val newTotal = _profileFlow.value.totalImpulseSaved + amount
        prefs.edit().putFloat("total_impulse_saved", newTotal.toFloat()).apply()
        val updated = _profileFlow.value.copy(totalImpulseSaved = newTotal)
        _profileFlow.value = updated
        persistToRoom(updated)
    }

    fun setLastCashReconciledTime(time: Long) {
        prefs.edit().putLong("last_cash_reconciled_time", time).apply()
        val updated = _profileFlow.value.copy(lastCashReconciledTime = time)
        _profileFlow.value = updated
        persistToRoom(updated)
    }

    fun setGlassmorphismEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("enable_glassmorphism", enabled).apply()
        val updated = _profileFlow.value.copy(enableGlassmorphism = enabled)
        _profileFlow.value = updated
        persistToRoom(updated)
    }

    fun updateDashboardWidgetOrder(order: List<DashboardWidget>) {
        val normalized = DashboardWidget.decodeOrder(DashboardWidget.encodeList(order))
        prefs.edit().putString("dashboard_widget_order", DashboardWidget.encodeList(normalized)).apply()
        val updated = _profileFlow.value.copy(dashboardWidgetOrder = normalized)
        _profileFlow.value = updated
        persistToRoom(updated)
    }

    fun toggleDashboardWidgetVisibility(widget: DashboardWidget, visible: Boolean) {
        val currentHidden = _profileFlow.value.hiddenDashboardWidgets.toMutableSet()
        if (visible) {
            currentHidden.remove(widget)
        } else {
            currentHidden.add(widget)
        }
        prefs.edit().putString("hidden_dashboard_widgets", DashboardWidget.encodeSet(currentHidden)).apply()
        val updated = _profileFlow.value.copy(hiddenDashboardWidgets = currentHidden)
        _profileFlow.value = updated
        persistToRoom(updated)
    }

    fun resetDashboardLayout() {
        prefs.edit()
            .remove("dashboard_widget_order")
            .remove("hidden_dashboard_widgets")
            .apply()
        val updated = _profileFlow.value.copy(
            dashboardWidgetOrder = DashboardWidget.DEFAULT_ORDER,
            hiddenDashboardWidgets = emptySet()
        )
        _profileFlow.value = updated
        persistToRoom(updated)
    }

    fun setSpotlightTutorialCompleted(completed: Boolean) {
        prefs.edit().putBoolean("has_completed_spotlight_tutorial", completed).apply()
        val updated = _profileFlow.value.copy(hasCompletedSpotlightTutorial = completed)
        _profileFlow.value = updated
        persistToRoom(updated)
    }
}
