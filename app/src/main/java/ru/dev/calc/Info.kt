package ru.dev.calc

import android.content.ActivityNotFoundException   // ← ДОБАВИТЬ
import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import android.widget.Toast                        // ← ДОБАВИТЬ
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.net.toUri

class AboutActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_info)
        val toolbar = findViewById<Toolbar>(R.id.toolbar_about)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "О приложении"

        // Email для обратной связи
        findViewById<TextView>(R.id.tvEmail).setOnClickListener {
            val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
                data = "mailto:ser47400@yandex.ru".toUri()
                putExtra(Intent.EXTRA_SUBJECT, "Калькулятор")
            }
            try {                                              // ← ОБЕРНУТЬ
                startActivity(emailIntent)
            } catch (e: ActivityNotFoundException) {           // ← ДОБАВИТЬ
                Toast.makeText(this, "Не найдено приложение для почты", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<TextView>(R.id.tvDonat).setOnClickListener {
            val url = "https://finance.ozon.ru/apps/sbp/ozonbankpay/019d0049-1e14-7ce8-9ef2-00f6b0375101"
            val intent = Intent(Intent.ACTION_VIEW, url.toUri())
            try {                                              // ← ОБЕРНУТЬ
                startActivity(intent)
            } catch (e: ActivityNotFoundException) {           // ← ДОБАВИТЬ
                Toast.makeText(this, "Не найдено приложение для открытия ссылки", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }
}