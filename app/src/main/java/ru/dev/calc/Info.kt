// AboutActivity.kt
package ru.dev.calc

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.net.toUri
import com.google.firebase.Firebase
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.analytics

class AboutActivity : BaseActivity() {

    private lateinit var analytics: FirebaseAnalytics

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_info)
        this.adsYandex()
        ThemeSwitcher.ThemeHelper.applyTheme(this)
        val toolbar = findViewById<Toolbar>(R.id.toolbar_about)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "О приложении"

        analytics = Firebase.analytics

        // Email для обратной связи
        findViewById<TextView>(R.id.tvEmail).setOnClickListener {
            val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
                data = "mailto:ser47400@yandex.ru".toUri()
                putExtra(Intent.EXTRA_SUBJECT, "Калькулятор")
            }
            startActivity(emailIntent)
        }

        findViewById<TextView>(R.id.tvDonat).setOnClickListener {
            val url = "https://finance.ozon.ru/apps/sbp/ozonbankpay/019d0049-1e14-7ce8-9ef2-00f6b0375101"
            val intent = Intent(Intent.ACTION_VIEW, url.toUri())
            startActivity(intent)
        }

    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }
}