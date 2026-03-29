package ru.dev.calc

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import android.view.Menu
import android.view.MenuItem
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import com.google.android.material.button.MaterialButton
import com.google.firebase.Firebase
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.analytics
import com.yandex.mobile.ads.appopenad.AppOpenAd
import com.yandex.mobile.ads.appopenad.AppOpenAdEventListener
import com.yandex.mobile.ads.appopenad.AppOpenAdLoadListener
import com.yandex.mobile.ads.appopenad.AppOpenAdLoader
import com.yandex.mobile.ads.common.AdError
import com.yandex.mobile.ads.common.AdRequestConfiguration
import com.yandex.mobile.ads.common.AdRequestError
import com.yandex.mobile.ads.common.ImpressionData
import com.yandex.mobile.ads.common.MobileAds
import net.objecthunter.exp4j.ExpressionBuilder
import ru.rustore.sdk.review.RuStoreReviewManagerFactory
import java.math.BigDecimal
import java.math.RoundingMode

class MainActivity : BaseActivity() {

    private lateinit var tvExpression: TextView
    private lateinit var tvResult: TextView
    private var expression = StringBuilder()
    private var isResultShown = false
    private var openParenCount = 0

    private val reviewManager by lazy {
        RuStoreReviewManagerFactory.create(this)
    }
    private lateinit var analytics: FirebaseAnalytics

    private lateinit var backPressedCallback: OnBackPressedCallback

    // Счётчик дней и запусков — храним в SharedPreferences
    private val prefs by lazy { getSharedPreferences("review_prefs", MODE_PRIVATE) }

    private var lastReviewTime: Long
        get() = prefs.getLong("last_review_time", 0L)
        set(value) = prefs.edit { putLong("last_review_time", value) }

    private var launchCount: Int
        get() = prefs.getInt("launch_count", 0)
        set(value) = prefs.edit { putInt("launch_count", value) }

    private val vibrator by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vibratorManager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(VIBRATOR_SERVICE) as Vibrator
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        MobileAds.initialize(this) {
            // now you can use ads
        }

        this.adsYandex()

        ThemeSwitcher.ThemeHelper.applyTheme(this)
        analytics = Firebase.analytics

        tvExpression = findViewById(R.id.tvExpression)
        tvResult = findViewById(R.id.tvResult)
        setSupportActionBar(findViewById(R.id.toolbar))
        setupBackPressHandling()
        launchCount += 1
        setupButtons()
    }

    override fun onDestroy() {
        adsYandex()
        super.onDestroy()
    }



//    private fun adsYandex(){
//
//        val appOpenAdEventListener = AdEventListener()
//        val appOpenAdLoader = AppOpenAdLoader(application)
//        val adRequestConfiguration = AdRequestConfiguration.Builder(yandexIdAds).build()
//
//        val appOpenAdLoadListener = object : AppOpenAdLoadListener {
//            override fun onAdLoaded(appOpenAd: AppOpenAd) {
//                // The ad was loaded successfully. Now you can show loaded ad.
//                appOpenAd.show(this@MainActivity)
//                appOpenAd.setAdEventListener(appOpenAdEventListener)
//            }
//
//            override fun onAdFailedToLoad(error: AdRequestError) {
//                // Ad failed to load with AdRequestError.
//                // Attempting to load a new ad from the onAdFailedToLoad() method is strongly discouraged.
//            }
//        }
//
//        appOpenAdLoader.setAdLoadListener(appOpenAdLoadListener)
//        appOpenAdLoader.loadAd(adRequestConfiguration)
//
//    }

    private fun setupBackPressHandling() {
        backPressedCallback = object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                handleCustomBackPress()
            }
        }

        onBackPressedDispatcher.addCallback(this, backPressedCallback)
    }

    private fun handleCustomBackPress() {
        if (shouldShowReview()) {
            showReviewDialog()
        } else {
            backPressedCallback.isEnabled = false
            onBackPressedDispatcher.onBackPressed()
        }
    }

    private fun shouldShowReview(): Boolean {
        // Показываем только если:
        // 1. Прошло минимум 4 дня с установки или последнего показа
        // 2. Пользователь запускал приложение минимум 5 раз
        // 3. С последнего показа прошло больше 24 часов

        val now = System.currentTimeMillis()
        val oneDay = 24 * 60 * 60 * 1000L
        val fourDays = 4 * oneDay

        val installedTime = packageManager.getPackageInfo(packageName, 0).firstInstallTime
        val daysSinceInstall = now - installedTime

        return daysSinceInstall > fourDays &&          // не раньше 4 дней
                launchCount >= 5 &&                      // минимум 5 запусков
                now - lastReviewTime > oneDay            // не чаще раза в сутки
    }

    private fun showReviewDialog() {
        reviewManager.requestReviewFlow()
            .addOnSuccessListener { reviewInfo ->
                reviewManager.launchReviewFlow(reviewInfo)
                    .addOnSuccessListener {
                        // Успешно показали → запоминаем время
                        lastReviewTime = System.currentTimeMillis()
                        // Можно finish() или super.onBackPressed()
                        finishAffinity()  // полностью закрываем приложение
                    }
                    .addOnFailureListener { e ->
                        // Чаще всего — лимит (RuStoreRequestLimitReached)
                        // Просто закрываем приложение без показа
                        finishAffinity()
                    }
            }
            .addOnFailureListener {
                // Не смогли даже запросить → просто выходим
                finishAffinity()
            }
    }

    /**
     * Выполняет короткую вибрацию (30 мс)
     */
    private fun vibrate() {
        val duration = 70L
        vibrator.vibrate(VibrationEffect.createOneShot(duration, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    private fun setupButtons() {
        // Цифры 0–9
        (0..9).forEach { digit ->
            val id = resources.getIdentifier("btn$digit", "id", packageName)
            findViewById<MaterialButton>(id).setOnClickListener {
                appendDigit(digit.toString())
                vibrate()
            }
        }

        // Точка
        findViewById<MaterialButton>(R.id.btnDot).setOnClickListener { appendDot() }

        // Операторы
        mapOf(
            R.id.btnAdd to "+",
            R.id.btnSubtract to "−",
            R.id.btnMultiply to "×",
            R.id.btnDivide to "÷"
        ).forEach { (id, op) ->
            findViewById<MaterialButton>(id).setOnClickListener {
                appendOperator(op, op == "−")
                vibrate()
            }
        }

        findViewById<MaterialButton>(R.id.btnBackspace).setOnClickListener { deleteLastChar() }

        findViewById<MaterialButton>(R.id.btnSin).setOnClickListener { appendSin() }
        findViewById<MaterialButton>(R.id.btnCos).setOnClickListener { appendCos() }
        findViewById<MaterialButton>(R.id.btnTan).setOnClickListener { appendTan() }

        // Скобки
        findViewById<MaterialButton>(R.id.btnLeftParen).setOnClickListener {
            appendLeftParen()
            vibrate()
        }

        findViewById<MaterialButton>(R.id.btnRightParen).setOnClickListener {
            appendRightParen()
            vibrate()
        }

        // Процент
        findViewById<MaterialButton>(R.id.btnPercent).setOnClickListener {
            appendPercent()
            vibrate()
        }

        // Очистка
        findViewById<MaterialButton>(R.id.btnClear).setOnClickListener {
            clearAll()
            vibrate()
        }

        // Равно
        findViewById<MaterialButton>(R.id.btnEqual).setOnClickListener {
            calculate()
            vibrate()
        }
    }

    private fun deleteLastChar() {
        if (expression.isNotEmpty()) {
            val last = expression.last()
            expression.deleteCharAt(expression.length - 1)

            // Если удалили открывающую скобку — уменьшаем счётчик
            if (last == '(') openParenCount--
            // Если удалили закрывающую — увеличиваем (чтобы баланс остался правильным)
            else if (last == ')') openParenCount++

            // Если после удаления выражение пустое — сбрасываем состояние
            if (expression.isEmpty()) {
                isResultShown = false
                openParenCount = 0
            }

            updateViews()
        }
    }

    private fun appendSin() {
        if (isResultShown) resetAfterResult()
        if (expression.isNotEmpty() && !lastCharIsOperator() && lastChar() != '(') return
        expression.append("sin(")
        openParenCount++
        updateViews()
    }

    private fun appendCos() {
        if (isResultShown) resetAfterResult()
        if (expression.isNotEmpty() && !lastCharIsOperator() && lastChar() != '(') return
        expression.append("cos(")
        openParenCount++
        updateViews()
    }

    private fun appendTan() {
        if (isResultShown) resetAfterResult()
        if (expression.isNotEmpty() && !lastCharIsOperator() && lastChar() != '(') return
        expression.append("tan(")
        openParenCount++
        updateViews()
    }

    private fun appendDigit(digit: String) {
        if (isResultShown) resetAfterResult()
        if (expression.isEmpty() && digit == "0") return  // Запрет ведущих нулей (кроме просто "0")
        expression.append(digit)
        updateViews()
    }

    private fun appendDot() {
        if (isResultShown || expression.isEmpty() || lastCharIsOperator() || hasDotInCurrentNumber()) return
        expression.append(".")
        updateViews()
    }

    /**
     * Добавляет оператор (+, −, ×, ÷) к текущему выражению.
     *
     * Если перед этим было нажато "=", то автоматически переносит результат
     * из tvResult в начало нового выражения и сразу добавляет оператор.
     * Это обеспечивает корректную цепочку вычислений: 10 + 20 = (30) − 5 → 25.
     *
     * @param op         Добавляемый оператор (в отображаемом виде: "+", "−", "×", "÷")
     * @param allowUnary Разрешает унарный минус (true только для "−")
     */

    private fun appendOperator(op: String, allowUnary: Boolean = false) {
        if (isResultShown) {
            val currentResult = tvResult.text.toString().removePrefix("= ").trim()
            if (currentResult != "Ошибка") {
                expression.clear().append(currentResult)
                tvExpression.text = currentResult
                tvResult.text = "0"  // Сбрасываем tvResult до следующего расчёта
            }
            isResultShown = false
            openParenCount = 0
        }

        val last = lastChar()
        if (expression.isEmpty() && !allowUnary) return
        if (lastCharIsOperator() && !(allowUnary && op == "−")) return
        if (last == '.' || last == '%') return

        expression.append(op)
        tvExpression.text = expression.toString()
    }

    private fun appendLeftParen() {
        if (isResultShown) resetAfterResult()
        if (expression.isNotEmpty() && !lastCharIsOperator() && lastChar() != '(') return
        expression.append("(")
        openParenCount++
        updateViews()
    }

    private fun appendRightParen() {
        if (openParenCount <= 0 || lastCharIsOperator() || lastChar() == '.' || lastChar() == '(') return
        expression.append(")")
        openParenCount--
        updateViews()
    }

    private fun appendPercent() {
        if (expression.isEmpty() || lastCharIsOperator() || lastChar() == '.' || lastChar() == '%' || lastChar() == '(') return
        expression.append("%")
        updateViews()
    }

    /**
     * Полная очистка калькулятора
     */
    private fun clearAll() {
        expression.clear()
        tvExpression.text = ""
        tvResult.text = "0"
        isResultShown = false
        openParenCount = 0
    }

    /**
     * Выполняет расчёт выражения и отображает результат.
     *
     * После нажатия "=":
     * - Результат показывается ТОЛЬКО в tvResult с префиксом "=" (например, "= 42")
     * - tvExpression очищается (выражение исчезает)
     * - Внутренне результат сохраняется в expression для продолжения цепочки вычислений
     */
    private fun calculate() {
        if (expression.isEmpty() || openParenCount != 0) {
            showError()
            return
        }

        try {
            var expr = expression.toString()
                .replace("×", "*")
                .replace("÷", "/")
                .replace("−", "-")

            // Обработка процентов
            expr = expr.replace(Regex("(\\d+(?:\\.\\d+)?)%")) { "(${it.groupValues[1]}/100)" }

            // Обработка тригонометрии в градусах
            expr = expr.replace(Regex("sin\\(([^)]+)\\)")) { match ->
                val arg = match.groupValues[1]
                "sin($arg * ${Math.PI / 180})"
            }
            expr = expr.replace(Regex("cos\\(([^)]+)\\)")) { match ->
                val arg = match.groupValues[1]
                "cos($arg * ${Math.PI / 180})"
            }
            expr = expr.replace(Regex("tan\\(([^)]+)\\)")) { match ->
                val arg = match.groupValues[1]
                "tan($arg * ${Math.PI / 180})"
            }

            val result = ExpressionBuilder(expr).build().evaluate()

            val resultStr = when {
                result.isNaN() || result.isInfinite() -> "Ошибка"
                else -> BigDecimal(result)
                    .setScale(10, RoundingMode.HALF_EVEN)
                    .stripTrailingZeros()
                    .toPlainString()
            }

            val res = "= $resultStr"

            // Отображаем результат только в tvResult с знаком "="
            tvResult.text = res

            // Очищаем поле выражения
            tvExpression.text = ""

            // Сохраняем результат для дальнейших операций
            expression.clear().append(resultStr)

            isResultShown = true
            openParenCount = 0
        } catch (e: Exception) {
            showError()
        }
    }

    private fun resetAfterResult() {
        expression.clear()
        openParenCount = 0
        isResultShown = false
    }

    private fun showError() {
        tvResult.text = "Ошибка"
        isResultShown = false
    }

    private fun updateViews() {
        tvExpression.text = expression.toString()
        // tvResult обновляется только в calculate() или при ошибке
    }

    private fun lastChar(): Char = if (expression.isNotEmpty()) expression.last() else ' '
    private fun lastCharIsOperator(): Boolean = lastChar() in setOf('+', '−', '×', '÷')
    private fun hasDotInCurrentNumber(): Boolean {
        val reversed = expression.reversed()
        var i = 0
        while (i < reversed.length && (reversed[i].isDigit() || reversed[i] == '.')) {
            if (reversed[i] == '.') return true
            i++
        }
        return false
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {

            R.id.action_settings -> {
                startActivity(Intent(this, SettingsActivity::class.java))
                true
            }

            R.id.action_about -> {
                startActivity(Intent(this, AboutActivity::class.java))
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }
}