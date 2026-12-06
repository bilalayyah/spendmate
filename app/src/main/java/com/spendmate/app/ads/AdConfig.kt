package com.spendmate.app.ads

/**
 * AdMob configuration for SpendMate.
 * Production IDs were supplied by the owner (2026-12-06). Test IDs from Google are
 * used in debug builds so no real impressions are ever generated during development.
 * NEVER use the other app's pair from 11:10 that day — it belongs to a different app.
 */
object AdConfig {
    const val APP_ID = "ca-app-pub-7342625654735559~6775345531"
    const val BANNER_UNIT_ID = "ca-app-pub-7342625654735559/3380906331"
    const val INTERSTITIAL_UNIT_ID = "ca-app-pub-7342625654735559/8499490749"
    const val NATIVE_UNIT_ID = "ca-app-pub-7342625654735559/5079120485"

    // Google's official test ad units (https://developers.google.com/admob/android/test-ads).
    const val TEST_BANNER_UNIT_ID = "ca-app-pub-3940256099942544/6300978111"
    const val TEST_INTERSTITIAL_UNIT_ID = "ca-app-pub-3940256099942544/1033173712"
    const val TEST_NATIVE_UNIT_ID = "ca-app-pub-3940256099942544/2247696110"

    fun bannerUnitId(debug: Boolean) = if (debug) TEST_BANNER_UNIT_ID else BANNER_UNIT_ID
    fun interstitialUnitId(debug: Boolean) = if (debug) TEST_INTERSTITIAL_UNIT_ID else INTERSTITIAL_UNIT_ID
    fun nativeUnitId(debug: Boolean) = if (debug) TEST_NATIVE_UNIT_ID else NATIVE_UNIT_ID
}
