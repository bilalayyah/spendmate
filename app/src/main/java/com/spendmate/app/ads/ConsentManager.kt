package com.spendmate.app.ads

import android.app.Activity
import android.content.Context
import com.google.android.ump.ConsentDebugSettings
import com.google.android.ump.ConsentForm
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Google User Messaging Platform (UMP) consent flow.
 * Ads are requested ONLY when consent allows it (status OBTAINED, or NOT_REQUIRED
 * outside regions that require consent). No fake consent screens are used.
 */
class ConsentManager(context: Context, private val debug: Boolean = false) {
    private val consentInfo: ConsentInformation = UserMessagingPlatform.getConsentInformation(context)

    /** True when an ad request is permitted under the current consent state. */
    fun canRequestAds(): Boolean =
        consentInfo.consentStatus == ConsentInformation.ConsentStatus.OBTAINED ||
            consentInfo.consentStatus == ConsentInformation.ConsentStatus.NOT_REQUIRED

    /** Update consent info on launch; show the form when UMP says it is required. */
    suspend fun updateAndShowIfRequired(activity: Activity) {
        val paramsBuilder = ConsentRequestParameters.Builder()
        if (debug) {
            paramsBuilder.setConsentDebugSettings(
                ConsentDebugSettings.Builder(activity)
                    .setDebugGeography(ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_EEA)
                    .addTestDeviceHashedId("TEST-DEVICE-HASHED-ID")
                    .build()
            )
        }
        val updated = suspendCancellableCoroutine { cont ->
            consentInfo.requestConsentInfoUpdate(
                activity, paramsBuilder.build(),
                { cont.resume(true) },
                { cont.resume(false) }
            )
        }
        if (!updated) return
        if (consentInfo.isConsentFormAvailable) {
            loadAndShowForm(activity)
        }
    }

    /** Opens the Privacy Options form (called from Settings where required). */
    fun showPrivacyOptions(activity: Activity, onDone: () -> Unit = {}) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { onDone() }
    }

    private suspend fun loadAndShowForm(activity: Activity) {
        val form = suspendCancellableCoroutine { cont ->
            UserMessagingPlatform.loadConsentForm(
                activity,
                { f: ConsentForm -> cont.resume(f) },
                { cont.resume(null) }
            )
        } ?: return
        if (consentInfo.consentStatus == ConsentInformation.ConsentStatus.REQUIRED) {
            suspendCancellableCoroutine { cont ->
                form.show(activity) { cont.resume(Unit) }
            }
        }
    }
}
