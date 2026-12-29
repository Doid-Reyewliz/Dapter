package app.dapter.finance.data.local

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import app.dapter.finance.core.ai.runtime.CloudGoogleAiModel
import app.dapter.finance.data.local.dao.UserSettingsDao
import app.dapter.finance.data.local.entity.UserSettingsEntity
import app.dapter.finance.data.security.KeyStoreSecretCipher
import app.dapter.finance.ui.theme.HeaderTypographyConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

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
    val showNavLabels: Boolean = true,
    val aiMascot: String = "dapy", // "dapy", "octo", "capy"
    val aiEngineMode: String = "LOCAL", // "LOCAL", "CLOUD_HYDROGEN"
    val cloudAiModel: String = CloudGoogleAiModel.HYDROGEN.modelId,
    val aiEnableThinking: Boolean = false,
    val googleHydrogenApiKey: String = "",
    val enableDeveloperMcp: Boolean = false,
    val airGappedMode: Boolean = false,
    val hideWidgetAmounts: Boolean = false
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
                        showNavLabels = prefs.getBoolean("show_nav_labels", true),
                        aiMascot = normalizeMascotKey(prefs.getString("ai_mascot", "dapy")),
                        aiEngineMode = normalizeAiEngineMode(prefs.getString("ai_engine_mode", "LOCAL")),
                        cloudAiModel = CloudGoogleAiModel.fromKey(
                            prefs.getString(PREF_KEY_CLOUD_AI_MODEL, CloudGoogleAiModel.HYDROGEN.modelId)
                        ).modelId,
                        aiEnableThinking = prefs.getBoolean("ai_enable_thinking", false),
                        googleHydrogenApiKey = KeyStoreSecretCipher.readOrMigrateSecret(
                            prefs = prefs,
                            prefKey = PREF_KEY_HYDROGEN_API_KEY,
                            alias = PROFILE_SECRET_KEY_ALIAS
                        ).orEmpty(),
                        enableDeveloperMcp = prefs.getBoolean("enable_developer_mcp", false),
                        airGappedMode = prefs.getBoolean(PREF_KEY_AIR_GAPPED_MODE, false),
                        hideWidgetAmounts = prefs.getBoolean(PREF_KEY_HIDE_WIDGET_AMOUNTS, false)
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
        // Avoid synchronous bitmap/contentResolver disk I/O during main-thread construction;
        // transient content:// URIs are migrated on Dispatchers.IO inside init {}.
        val resolvedPhotoUri = if (savedPhotoUri?.startsWith("content://") == true) {
            savedPhotoUri
        } else {
            validateOrResolvePhotoUri(savedPhotoUri)
        }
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
            showNavLabels = prefs.getBoolean("show_nav_labels", true),
            aiMascot = normalizeMascotKey(prefs.getString("ai_mascot", "dapy")),
            aiEngineMode = normalizeAiEngineMode(prefs.getString("ai_engine_mode", "LOCAL")),
            cloudAiModel = CloudGoogleAiModel.fromKey(
                prefs.getString(PREF_KEY_CLOUD_AI_MODEL, CloudGoogleAiModel.HYDROGEN.modelId)
            ).modelId,
            aiEnableThinking = prefs.getBoolean("ai_enable_thinking", false),
            googleHydrogenApiKey = KeyStoreSecretCipher.readOrMigrateSecret(
                prefs = prefs,
                prefKey = PREF_KEY_HYDROGEN_API_KEY,
                alias = PROFILE_SECRET_KEY_ALIAS
            ).orEmpty(),
            enableDeveloperMcp = prefs.getBoolean("enable_developer_mcp", false),
            airGappedMode = prefs.getBoolean(PREF_KEY_AIR_GAPPED_MODE, false),
            hideWidgetAmounts = prefs.getBoolean(PREF_KEY_HIDE_WIDGET_AMOUNTS, false)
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
                    avatarFile.writeBytes(compressAvatarBytes(bytes))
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
                    lastCashReconciledTime = profile.lastCashReconciledTime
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
                    avatarFile.writeBytes(compressAvatarBytes(bytes))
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
                avatarFile.writeBytes(compressAvatarBytes(bytes))
                val localUri = Uri.fromFile(avatarFile).toString() + "?t=${System.currentTimeMillis()}"
                updatePhotoUri(localUri)
                localUri
            } else null
        } catch (e: Exception) {
            null
        }
    }

    /** Re-compresses an existing legacy multi-megabyte avatar file in place if larger than 150 KB. */
    fun compactExistingAvatarIfNeeded(): Long {
        val avatarFile = File(appContext.filesDir, "user_avatar.jpg")
        if (!avatarFile.exists() || avatarFile.length() <= AVATAR_COMPACT_THRESHOLD_BYTES) return 0L
        return try {
            val before = avatarFile.length()
            val compressed = compressAvatarBytes(avatarFile.readBytes())
            if (compressed.isNotEmpty() && compressed.size < before) {
                avatarFile.writeBytes(compressed)
                before - compressed.size
            } else 0L
        } catch (_: Throwable) {
            0L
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

    fun setShowNavLabels(enabled: Boolean) {
        prefs.edit().putBoolean("show_nav_labels", enabled).apply()
        val updated = _profileFlow.value.copy(showNavLabels = enabled)
        _profileFlow.value = updated
    }

    fun setAiMascot(mascot: String) {
        val safeMascot = normalizeMascotKey(mascot)
        prefs.edit().putString("ai_mascot", safeMascot).apply()
        val updated = _profileFlow.value.copy(aiMascot = safeMascot)
        _profileFlow.value = updated
    }

    fun setAiEngineMode(mode: String) {
        val safeMode = normalizeAiEngineMode(mode)
        prefs.edit().putString("ai_engine_mode", safeMode).apply()
        val updated = _profileFlow.value.copy(aiEngineMode = safeMode)
        _profileFlow.value = updated
    }

    fun setCloudAiModel(modelId: String) {
        val safeModelId = CloudGoogleAiModel.fromKey(modelId).modelId
        prefs.edit().putString(PREF_KEY_CLOUD_AI_MODEL, safeModelId).apply()
        val updated = _profileFlow.value.copy(cloudAiModel = safeModelId)
        _profileFlow.value = updated
    }

    fun setGoogleHydrogenApiKey(apiKey: String) {
        val cleaned = apiKey.trim()
        KeyStoreSecretCipher.writeSecret(
            prefs = prefs,
            prefKey = PREF_KEY_HYDROGEN_API_KEY,
            alias = PROFILE_SECRET_KEY_ALIAS,
            plaintext = cleaned
        )
        val updated = _profileFlow.value.copy(googleHydrogenApiKey = cleaned)
        _profileFlow.value = updated
    }

    fun setDeveloperMcpEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("enable_developer_mcp", enabled).apply()
        val updated = _profileFlow.value.copy(enableDeveloperMcp = enabled)
        _profileFlow.value = updated
    }

    fun setAiEnableThinking(enabled: Boolean) {
        prefs.edit().putBoolean("ai_enable_thinking", enabled).apply()
        val updated = _profileFlow.value.copy(aiEnableThinking = enabled)
        _profileFlow.value = updated
    }

    fun setAirGappedMode(enabled: Boolean) {
        val editor = prefs.edit().putBoolean(PREF_KEY_AIR_GAPPED_MODE, enabled)
        val effectiveAiMode = if (enabled) {
            editor.putString("ai_engine_mode", "LOCAL")
            "LOCAL"
        } else {
            _profileFlow.value.aiEngineMode
        }
        editor.apply()
        _profileFlow.value = _profileFlow.value.copy(
            airGappedMode = enabled,
            aiEngineMode = effectiveAiMode
        )
    }

    fun setHideWidgetAmounts(enabled: Boolean) {
        prefs.edit().putBoolean(PREF_KEY_HIDE_WIDGET_AMOUNTS, enabled).apply()
        _profileFlow.value = _profileFlow.value.copy(hideWidgetAmounts = enabled)
    }

    private fun normalizeMascotKey(raw: String?): String = when (raw?.lowercase()) {
        "octo" -> "octo"
        "capy" -> "capy"
        "dapy", "dap" -> "dapy"
        else -> "dapy"
    }

    private fun normalizeAiEngineMode(raw: String?): String = when (raw?.uppercase()) {
        "CLOUD_HYDROGEN", "HYDROGEN", "ONLINE" -> "CLOUD_HYDROGEN"
        else -> "LOCAL"
    }

    companion object {
        private const val PROFILE_SECRET_KEY_ALIAS = "dapter_profile_secret_key"
        private const val PREF_KEY_HYDROGEN_API_KEY = "google_hydrogen_api_key"
        private const val PREF_KEY_CLOUD_AI_MODEL = "cloud_ai_model"
        private const val PREF_KEY_AIR_GAPPED_MODE = "air_gapped_mode"
        private const val PREF_KEY_HIDE_WIDGET_AMOUNTS = "hide_widget_amounts"

        fun isAirGapped(context: Context): Boolean =
            context.applicationContext
                .getSharedPreferences("user_profile_prefs", Context.MODE_PRIVATE)
                .getBoolean(PREF_KEY_AIR_GAPPED_MODE, false)

        fun isWidgetPrivacyEnabled(context: Context): Boolean =
            context.applicationContext
                .getSharedPreferences("user_profile_prefs", Context.MODE_PRIVATE)
                .getBoolean(PREF_KEY_HIDE_WIDGET_AMOUNTS, false)
        private const val AVATAR_MAX_DIMENSION_PX = 512
        private const val AVATAR_COMPRESSION_QUALITY = 82
        private const val AVATAR_COMPACT_THRESHOLD_BYTES = 150L * 1024L

        /**
         * Downscales any raw camera/gallery image to at most 512x512 px and compresses to WebP/JPEG
         * (~15-35 KB instead of 5-15 MB raw camera photos), saving both disk space and backup size.
         * Falls back to original [rawBytes] cleanly when BitmapFactory is unavailable in JVM unit tests.
         */
        fun compressAvatarBytes(rawBytes: ByteArray): ByteArray {
            if (rawBytes.isEmpty()) return rawBytes
            return try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return rawBytes

                var sampleSize = 1
                val maxSide = max(bounds.outWidth, bounds.outHeight)
                while (maxSide / (sampleSize * 2) >= AVATAR_MAX_DIMENSION_PX) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
                    ?: return rawBytes

                val targetBitmap = try {
                    val w = decoded.width
                    val h = decoded.height
                    val largest = max(w, h)
                    if (largest > AVATAR_MAX_DIMENSION_PX) {
                        val scale = AVATAR_MAX_DIMENSION_PX.toFloat() / largest.toFloat()
                        val dstW = max(1, (w * scale).roundToInt())
                        val dstH = max(1, (h * scale).roundToInt())
                        Bitmap.createScaledBitmap(decoded, dstW, dstH, true).also {
                            if (it !== decoded) decoded.recycle()
                        }
                    } else {
                        decoded
                    }
                } catch (_: Throwable) {
                    decoded
                }

                val out = ByteArrayOutputStream(24 * 1024)
                val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
                val encoded = targetBitmap.compress(format, AVATAR_COMPRESSION_QUALITY, out)
                targetBitmap.recycle()

                val result = out.toByteArray()
                if (encoded && result.isNotEmpty() && result.size < rawBytes.size) result else rawBytes
            } catch (_: Throwable) {
                rawBytes
            }
        }
    }
}
