package ru.dev.calc

import android.app.Activity
import android.content.Context
import android.util.Log
import com.yandex.mobile.ads.appopenad.AppOpenAd
import com.yandex.mobile.ads.appopenad.AppOpenAdEventListener
import com.yandex.mobile.ads.appopenad.AppOpenAdLoadListener
import com.yandex.mobile.ads.appopenad.AppOpenAdLoader
import com.yandex.mobile.ads.common.AdError
import com.yandex.mobile.ads.common.AdRequest
import com.yandex.mobile.ads.common.AdRequestError
import com.yandex.mobile.ads.common.ImpressionData
import com.yandex.mobile.ads.interstitial.InterstitialAd
import com.yandex.mobile.ads.interstitial.InterstitialAdEventListener
import com.yandex.mobile.ads.interstitial.InterstitialAdLoadListener
import com.yandex.mobile.ads.interstitial.InterstitialAdLoader
import java.lang.ref.WeakReference

object Ads {

    private const val TAG = "Ads"

    // ================= APP OPEN =================
    private const val OPEN_ID = "R-M-18977500-1"
    private var openAd: AppOpenAd? = null
    private var isOpenLoading = false
    private var isOpenShown = false
    private var activityRef: WeakReference<Activity>? = null

    fun loadOpen(context: Context) {
        if (isOpenLoading || openAd != null) return
        isOpenLoading = true

        val loader = AppOpenAdLoader(context.applicationContext)
        val request = AdRequest.Builder(OPEN_ID).build()

        loader.loadAd(request, object : AppOpenAdLoadListener {
            override fun onAdLoaded(appOpenAd: AppOpenAd) {
                isOpenLoading = false
                openAd = appOpenAd
                val activity = activityRef?.get()
                if (activity != null && !isOpenShown) showOpen(appOpenAd, activity)
            }

            override fun onAdFailedToLoad(error: AdRequestError) {
                isOpenLoading = false
                openAd = null
                Log.e(TAG, "Open failed: ${error.description}")
            }
        })
    }

    fun showOpen(activity: Activity) {
        activityRef = WeakReference(activity)
        if (isOpenShown) return
        openAd?.let { showOpen(it, activity) }
    }

    private fun showOpen(ad: AppOpenAd, activity: Activity) {
        ad.setAdEventListener(object : AppOpenAdEventListener {
            override fun onAdDismissed() {
                openAd = null
                isOpenShown = true
                activityRef = null
            }
            override fun onAdFailedToShow(adError: AdError) { openAd = null }
            override fun onAdShown() {}
            override fun onAdClicked() {}
            override fun onAdImpression(impressionData: ImpressionData?) {}
        })
        ad.show(activity)
    }

    // ================= INTERSTITIAL =================
    private const val INTER_ID = "R-M-18977500-2" // Замените на реальный ID!
    private var interAd: InterstitialAd? = null
    private var isInterLoading = false
    private var equalsCount = 0
    private var lastInterShowTime = 0L

    fun loadInter(context: Context) {
        if (isInterLoading || interAd != null) return
        isInterLoading = true

        val loader = InterstitialAdLoader(context.applicationContext)
        val request = AdRequest.Builder(INTER_ID).build()

        loader.loadAd(request, object : InterstitialAdLoadListener {
            override fun onAdLoaded(interstitialAd: InterstitialAd) {
                isInterLoading = false
                interAd = interstitialAd
            }
            override fun onAdFailedToLoad(error: AdRequestError) {
                isInterLoading = false
                interAd = null
            }
        })
    }

    fun showInter(activity: Activity) {
        equalsCount++
        if (equalsCount < 3) return loadInter(activity)
        if (System.currentTimeMillis() - lastInterShowTime < 60_000L) return loadInter(activity)

        val ad = interAd ?: return loadInter(activity)

        ad.setAdEventListener(object : InterstitialAdEventListener {
            override fun onAdDismissed() {
                interAd = null
                lastInterShowTime = System.currentTimeMillis()
                equalsCount = 0
                loadInter(activity)
            }
            override fun onAdFailedToShow(adError: AdError) {
                interAd = null
                loadInter(activity)
            }
            override fun onAdShown() {}
            override fun onAdClicked() {}
            override fun onAdImpression(impressionData: ImpressionData?) {}
        })
        ad.show(activity)
    }
}
