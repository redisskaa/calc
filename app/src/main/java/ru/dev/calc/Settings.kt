package ru.dev.calc

import android.os.Bundle
import android.preference.PreferenceManager
import android.widget.Switch
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.widget.Toolbar
import androidx.core.content.ContextCompat
import com.google.android.material.switchmaterial.SwitchMaterial

class SettingsActivity : BaseActivity() {

    private lateinit var toolbarView: Toolbar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        val switchDarkTheme = findViewById<SwitchMaterial>(R.id.switchDarkTheme)
        toolbarView = findViewById(R.id.toolbar)
        setSupportActionBar(toolbarView)

        this.adsYandex()

        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        toolbarView.setNavigationOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        // Прочитаем текущее состояние переключателя
        val currentState = ThemeSwitcher.ThemeHelper.isDarkThemeEnabled(this)
        switchDarkTheme.isChecked = currentState

        // Обработчик изменения состояния переключателя
        switchDarkTheme.setOnCheckedChangeListener { _, isChecked ->
            ThemeSwitcher.ThemeHelper.toggleTheme(this, isChecked)
            onBackPressedDispatcher.onBackPressed()
        }

        // Кнопка назад в тулбаре
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
    }

    override fun onDestroy() {
        super.onDestroy()
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }
}