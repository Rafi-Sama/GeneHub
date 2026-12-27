package com.genehub.app.data.session

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Dark"),
    LIGHT("Light")
}

class SessionStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _sessionToken = MutableStateFlow(prefs.getString(KEY_SESSION_TOKEN, null))
    val sessionToken: StateFlow<String?> = _sessionToken.asStateFlow()

    private val _accountCategory = MutableStateFlow(prefs.getString(KEY_ACCOUNT_CATEGORY, "patient") ?: "patient")
    val accountCategory: StateFlow<String> = _accountCategory.asStateFlow()

    private val _themeMode = MutableStateFlow(readThemeMode())
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _dynamicColor = MutableStateFlow(prefs.getBoolean(KEY_DYNAMIC_COLOR, false))
    val dynamicColor: StateFlow<Boolean> = _dynamicColor.asStateFlow()

    private fun readThemeMode(): ThemeMode {
        val raw = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name
        return runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.SYSTEM)
    }

    fun saveSession(token: String, accountCategory: String? = null) {
        val editor = prefs.edit().putString(KEY_SESSION_TOKEN, token)
        if (!accountCategory.isNullOrBlank()) {
            val normalized = accountCategory.lowercase()
            editor.putString(KEY_ACCOUNT_CATEGORY, normalized)
            _accountCategory.value = normalized
        }
        editor.apply()
        _sessionToken.value = token
    }

    fun setAccountCategory(category: String) {
        val normalized = category.lowercase().ifBlank { "patient" }
        if (_accountCategory.value == normalized) return
        prefs.edit().putString(KEY_ACCOUNT_CATEGORY, normalized).apply()
        _accountCategory.value = normalized
    }

    fun clearSession() {
        prefs.edit()
            .remove(KEY_SESSION_TOKEN)
            .remove(KEY_ACCOUNT_CATEGORY)
            .apply()
        _sessionToken.value = null
        _accountCategory.value = "patient"
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _themeMode.value = mode
    }

    fun setDynamicColor(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DYNAMIC_COLOR, enabled).apply()
        _dynamicColor.value = enabled
    }

    private companion object {
        const val PREFS_NAME = "genehub_session_prefs"
        const val KEY_SESSION_TOKEN = "geno_session_token"
        const val KEY_ACCOUNT_CATEGORY = "account_category"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_DYNAMIC_COLOR = "dynamic_color"
    }
}
