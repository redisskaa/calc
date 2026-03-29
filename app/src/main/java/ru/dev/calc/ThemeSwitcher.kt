package ru.dev.calc

import android.content.Context
import android.preference.PreferenceManager
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit

class ThemeSwitcher {
    object ThemeHelper {
        private const val DARK_THEME_KEY = "dark_theme"

        fun applyTheme(context: Context) {
            val prefs = PreferenceManager.getDefaultSharedPreferences(context)
            val isDarkThemeEnabled = prefs.getBoolean(DARK_THEME_KEY, false)

            AppCompatDelegate.setDefaultNightMode(if (isDarkThemeEnabled) {
                AppCompatDelegate.MODE_NIGHT_YES
            } else {
                AppCompatDelegate.MODE_NIGHT_NO
            })
        }

        fun isDarkThemeEnabled(context: Context): Boolean {
            val prefs = PreferenceManager.getDefaultSharedPreferences(context)
            return prefs.getBoolean(DARK_THEME_KEY, false)
        }

        fun toggleTheme(context: Context, newValue: Boolean) {
            val prefs = PreferenceManager.getDefaultSharedPreferences(context)
            prefs.edit { putBoolean(DARK_THEME_KEY, newValue) }
            applyTheme(context)
        }
    }
}