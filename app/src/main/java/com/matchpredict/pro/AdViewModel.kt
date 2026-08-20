package com.matchpredict.pro

import android.app.Activity
import android.content.Context
import androidx.lifecycle.ViewModel
import com.google.android.gms.ads.*
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import java.util.concurrent.TimeUnit

class AdViewModel : ViewModel() {

    companion object {
        private const val TEST_INTERSTITIAL_ID = "ca-app-pub-3940256099942544/1033173712"
        private const val REAL_INTERSTITIAL_ID = "ca-app-pub-3399807196091632/4595388884"

        val INTERSTITIAL_AD_UNIT_ID: String
            get() = if (BuildConfig.DEBUG) TEST_INTERSTITIAL_ID else REAL_INTERSTITIAL_ID

        // Safer default – increase further if needed
        private const val INTERSTITIAL_COOLDOWN_MIN = 5L
    }

    // Interstitial
    private var _interstitialAd: InterstitialAd? = null
    private var isInterstitialLoading = false
    private var lastInterstitialShown = 0L

    // ====================== INTERSTITIAL ======================

    fun loadInterstitial(context: Context) {
        if (_interstitialAd != null || isInterstitialLoading) return
        isInterstitialLoading = true
        val appContext = context.applicationContext

        InterstitialAd.load(
            appContext,
            INTERSTITIAL_AD_UNIT_ID,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    _interstitialAd = ad.apply {
                        fullScreenContentCallback = createInterstitialCallback(appContext)
                    }
                    isInterstitialLoading = false
                }
                override fun onAdFailedToLoad(error: LoadAdError) {
                    isInterstitialLoading = false
                    _interstitialAd = null
                }
            }
        )
    }

    fun showInterstitial(activity: Activity?, onDismiss: () -> Unit = {}) {
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            onDismiss()
            return
        }
        if (!canShowInterstitial()) {
            onDismiss()
            return
        }
        if (getAvailableMemoryMb() < 40) {
            onDismiss()
            return
        }

        val ad = _interstitialAd ?: run {
            onDismiss()
            loadInterstitial(activity)
            return
        }

        ad.fullScreenContentCallback = createInterstitialCallback(activity.applicationContext, onDismiss)
        ad.show(activity)
    }

    private fun canShowInterstitial(): Boolean {
        return System.currentTimeMillis() - lastInterstitialShown >=
                TimeUnit.MINUTES.toMillis(INTERSTITIAL_COOLDOWN_MIN)
    }

    private fun createInterstitialCallback(
        context: Context,
        onDismiss: (() -> Unit)? = null
    ) = object : FullScreenContentCallback() {
        override fun onAdShowedFullScreenContent() {
            lastInterstitialShown = System.currentTimeMillis()
        }
        override fun onAdDismissedFullScreenContent() {
            _interstitialAd = null
            onDismiss?.invoke()
            loadInterstitial(context)
        }
        override fun onAdFailedToShowFullScreenContent(error: AdError) {
            _interstitialAd = null
            onDismiss?.invoke()
            loadInterstitial(context)
        }
    }

    // ====================== UTILS ======================

    private fun getAvailableMemoryMb(): Long {
        val rt = Runtime.getRuntime()
        return (rt.maxMemory() - (rt.totalMemory() - rt.freeMemory())) / 1_048_576L
    }

    override fun onCleared() {
        _interstitialAd = null
        super.onCleared()
    }
}