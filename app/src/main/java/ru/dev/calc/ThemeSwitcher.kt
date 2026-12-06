package ru.dev.calc

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit

object ThemeManager {

    private const val PREFS_NAME = "theme_prefs"
    private const val DARK_THEME_KEY = "dark_theme"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isDarkThemeEnabled(context: Context): Boolean =
        prefs(context).getBoolean(DARK_THEME_KEY, false)

    fun applyTheme(context: Context) {
        AppCompatDelegate.setDefaultNightMode(
            if (isDarkThemeEnabled(context)) AppCompatDelegate.MODE_NIGHT_YES
            else AppCompatDelegate.MODE_NIGHT_NO
        )
    }

    fun setDarkTheme(context: Context, enabled: Boolean) {
        prefs(context).edit { putBoolean(DARK_THEME_KEY, enabled) }
        AppCompatDelegate.setDefaultNightMode(
            if (enabled) AppCompatDelegate.MODE_NIGHT_YES
            else AppCompatDelegate.MODE_NIGHT_NO
        )
    }
}