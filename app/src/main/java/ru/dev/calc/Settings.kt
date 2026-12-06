package ru.dev.calc

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.content.edit
import com.google.android.material.switchmaterial.SwitchMaterial

class SettingsActivity : AppCompatActivity() {

    private lateinit var toolbarView: Toolbar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        val switchVibration = findViewById<SwitchMaterial>(R.id.switchVibration)
        val switchDarkTheme = findViewById<SwitchMaterial>(R.id.switchDarkTheme)

        toolbarView = findViewById(R.id.toolbar)
        setSupportActionBar(toolbarView)

        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        toolbarView.setNavigationOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        // 1. Тема
        switchDarkTheme.isChecked = ThemeManager.isDarkThemeEnabled(this)
        switchDarkTheme.setOnCheckedChangeListener { _, isChecked ->
            ThemeManager.setDarkTheme(this, isChecked)
        }

        // 2. Вибрация (Читаем состояние из SharedPreferences)
        val prefs = getSharedPreferences("app_settings", MODE_PRIVATE)
        switchVibration.isChecked = prefs.getBoolean("vibration_enabled", true)

        switchVibration.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean("vibration_enabled", isChecked) }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }
}