package com.spendmate.app.notifications

import android.content.Context
import com.spendmate.app.data.Settings
import com.spendmate.app.data.SettingsRepository
import com.spendmate.app.domain.Finance
import com.spendmate.app.domain.TimeUtils
import kotlinx.coroutines.flow.first

/**
 * Threshold alerts, called after every expense is saved.
 * Each threshold fires at most once per day (tracked in settings), so the user
 * is never spammed. Respects the notification permission via the caller, which
 * only invokes this when notifications are enabled.
 */
object ThresholdAlerts {
    suspend fun checkAndNotify(
        context: Context,
        settingsRepo: SettingsRepository,
        spentMinor: Long,
        dailyLimitMinor: Long
    ) {
        val settings: Settings = settingsRepo.settings.first()
        if (!settings.notificationsEnabled || !settings.thresholdAlertsEnabled) return
        if (dailyLimitMinor <= 0) return
        val today = TimeUtils.dateKey()
        val currency = settings.currency
        val pct = spentMinor.toDouble() / dailyLimitMinor.toDouble()

        // New day: reset the once-per-day flags.
        var s = settings
        if (settings.lastNotifiedDate != today) {
            s = settings.copy(lastNotifiedDate = today, notified50 = false, notified80 = false, notified100 = false)
        }
        fun save(next: Settings) {
            // Fire-and-forget from a worker scope; the caller runs this in a coroutine.
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                settingsRepo.update({ next }, settings)
            }
        }
        when {
            pct >= 1.0 && !s.notified100 -> {
                NotificationHelper.show(context, CHANNEL_BUDGET, 2003, "Budget reached", "You have reached today's spending limit.")
                save(s.copy(notified100 = true))
            }
            pct >= 0.80 && !s.notified80 -> {
                val left = dailyLimitMinor - spentMinor
                NotificationHelper.show(context, CHANNEL_BUDGET, 2002, "Warning!", "Only ${Finance.formatMinor(left, currency)} remaining.")
                save(s.copy(notified80 = true))
            }
            pct >= 0.50 && !s.notified50 -> {
                NotificationHelper.show(context, CHANNEL_BUDGET, 2001, "Halfway there", "You have used half of today's budget.")
                save(s.copy(notified50 = true))
            }
        }
    }
}
