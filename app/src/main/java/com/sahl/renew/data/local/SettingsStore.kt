package com.sahl.renew.data.local

import android.content.Context
import com.sahl.renew.domain.model.AppSettings
import com.sahl.renew.domain.model.DEFAULT_REMINDER_OFFSETS
import com.sahl.renew.domain.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun loadSettings(): AppSettings {
        val offsetsCsv = prefs.getString(KEY_OFFSETS, null)
        val offsets = if (offsetsCsv.isNullOrBlank()) {
            DEFAULT_REMINDER_OFFSETS
        } else {
            offsetsCsv.split(",")
                .mapNotNull { it.trim().toIntOrNull() }
                .distinct()
                .sortedDescending()
        }
        val currency = prefs.getString(KEY_CURRENCY, "USD") ?: "USD"
        val themeRaw = prefs.getString(KEY_THEME, ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name
        val theme = runCatching { ThemeMode.valueOf(themeRaw) }.getOrDefault(ThemeMode.SYSTEM)
        return AppSettings(
            defaultReminderOffsets = offsets,
            defaultCurrency = currency,
            themeMode = theme
        )
    }

    fun updateDefaultReminderOffsets(offsets: List<Int>) {
        val cleaned = offsets.distinct().sortedDescending()
        prefs.edit().putString(KEY_OFFSETS, cleaned.joinToString(",")).apply()
        _settings.value = _settings.value.copy(defaultReminderOffsets = cleaned)
    }

    fun updateDefaultCurrency(currency: String) {
        val cleaned = currency.trim().uppercase().ifBlank { "USD" }
        prefs.edit().putString(KEY_CURRENCY, cleaned).apply()
        _settings.value = _settings.value.copy(defaultCurrency = cleaned)
    }

    fun updateThemeMode(themeMode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, themeMode.name).apply()
        _settings.value = _settings.value.copy(themeMode = themeMode)
    }

    companion object {
        private const val PREFS_NAME = "sahl_renew_settings"
        private const val KEY_OFFSETS = "default_reminder_offsets"
        private const val KEY_CURRENCY = "default_currency"
        private const val KEY_THEME = "theme_mode"
    }
}
