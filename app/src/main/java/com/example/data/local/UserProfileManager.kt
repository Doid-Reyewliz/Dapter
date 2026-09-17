package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.data.local.dao.UserSettingsDao
import com.example.data.local.entity.UserSettingsEntity
import com.example.ui.theme.HeaderTypographyConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class UserProfile(
    val name: String = "Alihan",
    val photoUri: String? = null,
    val avatarPreset: String = "kz_monogram",
    val useDynamicColor: Boolean = false,
    val themeMode: String = "SYSTEM", // "SYSTEM", "LIGHT", "DARK"
    val appLanguage: String = "kk", // "kk" (DEFAULT), "ru", "en"
    val headerConfig: HeaderTypographyConfig = HeaderTypographyConfig.ROUNDED
)

class UserProfileManager(
    context: Context,
    private val userSettingsDao: UserSettingsDao? = null,
    private val coroutineScope: CoroutineScope? = null
) {
    private val prefs: SharedPreferences = context.getSharedPreferences("user_profile_prefs", Context.MODE_PRIVATE)

    private val _profileFlow = MutableStateFlow(loadProfile())
    val profileFlow: StateFlow<UserProfile> = _profileFlow.asStateFlow()

    init {
        // Observe Room UserSettingsDao for real-time reactivity from offline Room database
        coroutineScope?.launch(Dispatchers.IO) {
            userSettingsDao?.getUserSettingsFlow()?.collect { entity ->
                if (entity != null) {
                    val roomProfile = UserProfile(
                        name = entity.name,
                        photoUri = entity.photoUri,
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
                        )
                    )
                    _profileFlow.value = roomProfile
                } else {
                    // Seed initial settings into Room if empty
                    persistToRoom(_profileFlow.value)
                }
            }
        }
    }

    private fun loadProfile(): UserProfile {
        return UserProfile(
            name = prefs.getString("user_name", "Alihan") ?: "Alihan",
            photoUri = prefs.getString("user_photo_uri", null),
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
            )
        )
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
                    headerLetterSpacingSp = profile.headerConfig.letterSpacingSp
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
        prefs.edit().putString("user_photo_uri", uriString).apply()
        val updated = _profileFlow.value.copy(photoUri = uriString)
        _profileFlow.value = updated
        persistToRoom(updated)
    }

    fun updateAvatarPreset(preset: String) {
        prefs.edit()
            .putString("user_avatar_preset", preset)
            .remove("user_photo_uri")
            .apply()
        val updated = _profileFlow.value.copy(avatarPreset = preset, photoUri = null)
        _profileFlow.value = updated
        persistToRoom(updated)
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
}
