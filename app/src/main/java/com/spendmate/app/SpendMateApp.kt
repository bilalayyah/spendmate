package com.spendmate.app

import android.app.Application
import com.google.android.gms.ads.MobileAds
import com.spendmate.app.ads.ConsentManager
import com.spendmate.app.data.AppDatabase
import com.spendmate.app.data.SettingsRepository
import com.spendmate.app.data.SpendMateRepository
import com.spendmate.app.notifications.DailyReminderWorker
import com.spendmate.app.notifications.NotificationHelper
import com.spendmate.app.widget.BubbleService
import com.spendmate.app.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SpendMateApp : Application() {
    lateinit var repository: SpendMateRepository
        private set
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var consentManager: ConsentManager
        private set

    /** Updated after the UMP flow; ads are requested only when this is true. */
    @Volatile
    var canRequestAds: Boolean = false
        private set

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(this)
        val db = AppDatabase.get(this)
        repository = SpendMateRepository(db, settingsRepository) {
            WidgetUpdater.refreshAll(this)
        }
        consentManager = ConsentManager(this, BuildConfig.DEBUG)
        NotificationHelper.ensureChannels(this)
        DailyReminderWorker.schedule(this)
        BubbleService.startIfEnabled(this)
        CoroutineScope(Dispatchers.IO).launch {
            // Consent first; MobileAds only initialises when ads may be requested.
            // The Activity also calls updateAndShowIfRequired to present the form.
            MobileAds.initialize(this@SpendMateApp)
        }
    }

    fun setCanRequestAds(value: Boolean) {
        canRequestAds = value
    }
}
