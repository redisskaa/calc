package ru.dev.calc

import android.app.Application
import com.yandex.mobile.ads.common.YandexAds

class App : Application() {
    override fun onCreate() {
        super.onCreate()

        ThemeManager.applyTheme(this)

        YandexAds.initialize(this) {
            Ads.loadOpen(this) // <-- ВОТ ОН (загружает рекламу при запуске)
            Ads.loadInter(this) // <-- Загружает межстраничную рекламу в фоне
        }
    }
}