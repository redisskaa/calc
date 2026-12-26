package ru.dev.calc

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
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
import net.objecthunter.exp4j.ExpressionBuilder
import net.objecthunter.exp4j.function.Function
import ru.rustore.sdk.review.RuStoreReviewManagerFactory
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

class MainActivity : AppCompatActivity() {

    private lateinit var tvExpression: TextView
    private lateinit var tvResult: TextView
    private var expression = StringBuilder()
    private var isResultShown = false
    private var openParenCount = 0

    private val sinDeg = object : Function("sin", 1) {
        override fun apply(vararg args: Double): Double = sin(Math.toRadians(args[0]))
    }
    private val cosDeg = object : Function("cos", 1) {
        override fun apply(vararg args: Double): Double = cos(Math.toRadians(args[0]))
    }
    private val tanDeg = object : Function("tan", 1) {
        override fun apply(vararg args: Double): Double = tan(Math.toRadians(args[0]))
    }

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
        analytics = Firebase.analytics
//        Ads.showOpen(this)
        tvExpression = findViewById(R.id.tvExpression)
        tvResult = findViewById(R.id.tvResult)
        setSupportActionBar(findViewById(R.id.toolbar))
        setupBackPressHandling()

        if (savedInstanceState == null) {
            // Первый запуск — считаем как запуск
            launchCount += 1
        } else {
            // Поворот / смена темы — восстанавливаем состояние
            expression.clear().append(savedInstanceState.getString("expression", ""))
            isResultShown = savedInstanceState.getBoolean("isResultShown", false)
            openParenCount = savedInstanceState.getInt("openParenCount", 0)
            tvExpression.text = expression.toString()
            tvResult.text = savedInstanceState.getString("tvResult", "0")
        }
        setupButtons()
    }

    override fun onResume() {
        super.onResume()
        Ads.showOpen(this)
    }

    override fun onDestroy() {
        super.onDestroy()
    }

    private fun procPerc(expr: String): String {
        var result = expr

        // A + B%  →  A + (A*B/100)
        result = Regex("""(\([^()]*\)|\d+(?:\.\d+)?)\+(\d+(?:\.\d+)?)%""")
            .replace(result) { m ->
                val a = m.groupValues[1]
                val b = m.groupValues[2]
                "$a+($a*$b/100)"
            }

        // A - B%  →  A - (A*B/100)
        result = Regex("""(\([^()]*\)|\d+(?:\.\d+)?)-(\d+(?:\.\d+)?)%""")
            .replace(result) { m ->
                val a = m.groupValues[1]
                val b = m.groupValues[2]
                "$a-($a*$b/100)"
            }

        // Оставшиеся B% (×, ÷, standalone) → (B/100)
        result = Regex("""(\d+(?:\.\d+)?)%""")
            .replace(result) { "(${it.groupValues[1]}/100)" }

        return result
    }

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

        val installedTime = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0)).firstInstallTime
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, 0).firstInstallTime
        }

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
        // Проверяем настройку в SharedPreferences
        val prefs = getSharedPreferences("app_settings", MODE_PRIVATE)
        if (!prefs.getBoolean("vibration_enabled", true)) return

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
        findViewById<MaterialButton>(R.id.btnDot).setOnClickListener {
            appendDot()
            vibrate() // <-- ДОБАВИТЬ
        }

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

        findViewById<MaterialButton>(R.id.btnBackspace).setOnClickListener {
            deleteLastChar()
        }

        findViewById<MaterialButton>(R.id.btnSin).setOnClickListener {
            appendSin()
            vibrate() // <-- ДОБАВИТЬ
        }

        findViewById<MaterialButton>(R.id.btnCos).setOnClickListener {
            vibrate() // <-- ДОБАВИТЬ
            appendCos()
        }

        findViewById<MaterialButton>(R.id.btnTan).setOnClickListener {
            vibrate() // <-- ДОБАВИТЬ
            appendTan()
        }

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
        vibrate()
        if (expression.isEmpty()) return

        if (isResultShown) {
            isResultShown = false
            tvResult.text = "0"
        }

        val last = expression.last()

        when {
            last == '(' -> {
                val func = listOf("sin(", "cos(", "tan(").firstOrNull { expression.endsWith(it) }
                if (func != null) {
                    expression.setLength(expression.length - func.length)
                } else {
                    expression.deleteCharAt(expression.length - 1)
                }
                openParenCount--
            }
            last == ')' -> {
                expression.deleteCharAt(expression.length - 1)
                openParenCount++
            }
            else -> expression.deleteCharAt(expression.length - 1)
        }

        if (expression.isEmpty()) {
            openParenCount = 0
        }

        updateViews()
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

        val last = lastChar()
        if (last == ')' || last == '%') return

        if (expression.isEmpty() && digit == "0") return
        expression.append(digit)
        updateViews()
    }

    private fun appendDot() {
        if (isResultShown || expression.isEmpty()) return

        val last = lastChar()
        if (lastCharIsOperator() || last == '(' || last == ')' || last == '%') return
        if (hasDotInCurrentNumber()) return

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
                tvResult.text = "0"
            }
            isResultShown = false
            openParenCount = 0
        }

        val last = lastChar()

        if (expression.isEmpty()) {
            if (allowUnary && op == "−") {
                expression.append("−")
                tvExpression.text = expression.toString()
            }
            return
        }

        if (lastCharIsOperator() || last == '(') {
            if (allowUnary && op == "−" && last == '(') {
                expression.append("−")
                tvExpression.text = expression.toString()
            }
            return
        }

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
        if (expression.isEmpty()) return

        val last = lastChar()
        if (lastCharIsOperator() || last == '.' || last == '%' || last == '(' || last == ')') return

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
    /**
     * Выполняет расчёт выражения и отображает результат.
     *
     * После нажатия "=":
     * - Результат показывается ТОЛЬКО в tvResult с префиксом "=" (например, "= 42")
     * - tvExpression очищается (выражение исчезает)
     * - Внутренне результат сохраняется в expression для продолжения цепочки вычислений
     *
     * Повторное нажатие "=" при уже показанном результате игнорируется,
     * чтобы не спамить счётчик межстраничной рекламы.
     */
    private fun calculate() {
        // Повторное "=" на уже показанном результате — ничего не делаем
        if (isResultShown) return

        if (expression.isEmpty() || openParenCount != 0) {
            showError()
            return
        }

        try {
            // 1. Заменяем отображаемые операторы на ASCII
            // 2. Обрабатываем проценты с учётом контекста (+/− vs ×/÷)
            val expr = procPerc(
                expression.toString()
                    .replace("×", "*")
                    .replace("÷", "/")
                    .replace("−", "-")
            )

            val result = ExpressionBuilder(expr)
                .function(sinDeg)
                .function(cosDeg)
                .function(tanDeg)
                .build()
                .evaluate()

            // Невалидный результат (NaN / бесконечность) — показываем ошибку
            if (result.isNaN() || result.isInfinite()) {
                showError()
                return
            }

            val resultStr = BigDecimal.valueOf(result)
                .setScale(10, RoundingMode.HALF_EVEN)
                .stripTrailingZeros()
                .toPlainString()

            val res = "= $resultStr"
            tvResult.text = res
            tvExpression.text = ""
            expression.clear().append(resultStr)
            isResultShown = true
            openParenCount = 0

            // Реклама показывается ТОЛЬКО при успешном вычислении
            Ads.showInter(this)

        } catch (e: Exception) {
            showError()
        }
    }

    private fun showError() {
        tvResult.text = "Ошибка"
        tvExpression.text = "" // Очищаем визуальное поле
        expression.clear()     // Очищаем внутреннюю строку, чтобы не было "Ошибка+"
        isResultShown = false
        openParenCount = 0
    }

    private fun resetAfterResult() {
        expression.clear()
        openParenCount = 0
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