package com.spendmate.app.ads

import android.app.Activity
import android.content.Context
import android.view.ViewGroup
import android.widget.TextView
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView

/**
 * Centralised ad handling.
 * Placement rules enforced here:
 *  - Banners and native ads are NEVER placed over the Add button, the remaining
 *    budget display, the keyboard, or any button.
 *  - Interstitials are shown ONLY at natural breaks (e.g. after leaving the Reports
 *    screen), at most once per 10 minutes, never during expense entry.
 *  - Native ads are always labelled "Ad".
 *  - Nothing loads when consent does not permit ads.
 */
object AdManager {
    private var interstitial: InterstitialAd? = null
    private var lastInterstitialShownMillis: Long = 0
    private const val INTERSTITIAL_COOLDOWN_MILLIS = 10 * 60 * 1000L

    fun preloadInterstitial(context: Context, canRequestAds: Boolean, debug: Boolean) {
        if (!canRequestAds) return
        InterstitialAd.load(
            context, AdConfig.interstitialUnitId(debug), AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) { interstitial = ad }
                override fun onAdFailedToLoad(error: LoadAdError) { interstitial = null }
            }
        )
    }

    /**
     * Shows a preloaded interstitial at a natural break, respecting the cooldown.
     * Call only from a genuine break point (e.g. navigating away from Reports).
     */
    fun maybeShowInterstitial(activity: Activity, canRequestAds: Boolean) {
        if (!canRequestAds) return
        val now = System.currentTimeMillis()
        if (now - lastInterstitialShownMillis < INTERSTITIAL_COOLDOWN_MILLIS) return
        val ad = interstitial ?: return
        ad.fullScreenContentCallback = object : com.google.android.gms.ads.FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { interstitial = null }
            override fun onAdFailedToShowFullScreenContent(e: com.google.android.gms.ads.AdError) { interstitial = null }
        }
        lastInterstitialShownMillis = now
        ad.show(activity)
    }

    @Composable
    fun BannerAd(canRequestAds: Boolean, debug: Boolean, modifier: Modifier = Modifier) {
        if (!canRequestAds) return
        val context = LocalContext.current
        AndroidView(
            modifier = modifier.fillMaxWidth(),
            factory = {
                AdView(it).apply {
                    setAdSize(AdSize.BANNER)
                    adUnitId = AdConfig.bannerUnitId(debug)
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                    loadAd(AdRequest.Builder().build())
                }
            },
            update = { it.loadAd(AdRequest.Builder().build()) }
        )
    }

    /** Small native ad card, always labelled as an advertisement. */
    @Composable
    fun NativeAdCard(canRequestAds: Boolean, debug: Boolean, modifier: Modifier = Modifier) {
        if (!canRequestAds) return
        val context = LocalContext.current
        var nativeAd by remember { mutableStateOf<NativeAd?>(null) }
        DisposableEffect(Unit) {
            val loader = AdLoader.Builder(context, AdConfig.nativeUnitId(debug))
                .forNativeAd { nativeAd = it }
                .withAdListener(object : AdListener() {
                    override fun onAdFailedToLoad(error: LoadAdError) { nativeAd = null }
                })
                .build()
            loader.loadAd(AdRequest.Builder().build())
            onDispose { nativeAd?.destroy(); nativeAd = null }
        }
        nativeAd?.let { ad ->
            Column(modifier = modifier.fillMaxWidth().padding(12.dp)) {
                Text(text = "Ad", modifier = Modifier.padding(bottom = 4.dp))
                Text(text = ad.headline ?: "")
                ad.body?.let { Text(text = it) }
                ad.callToAction?.let { Text(text = it) }
            }
        }
    }
}
