package com.spendmate.app.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.spendmate.app.MainActivity
import com.spendmate.app.R
import com.spendmate.app.data.AppDatabase
import com.spendmate.app.data.SettingsRepository
import com.spendmate.app.domain.Finance
import com.spendmate.app.domain.TimeUtils
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.concurrent.TimeUnit

const val CHANNEL_BUDGET = "spendmate_budget"
const val CHANNEL_SUMMARY = "spendmate_summary"

object NotificationHelper {
    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_BUDGET, "Budget reminders", NotificationManager.IMPORTANCE_DEFAULT)
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_SUMMARY, "Daily summary", NotificationManager.IMPORTANCE_LOW)
        )
    }

    fun show(context: Context, channel: String, id: Int, title: String, body: String) {
        ensureChannels(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pending = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(id, notification) }
    }
}

/**
 * Daily worker: morning budget reminder (08:00) and evening summary (21:00).
 * A single daily worker checks the hour and fires the matching message, so no
 * duplicate notifications are produced. Threshold alerts (50/80/100%) are sent
 * from the app right after an expense is saved, once per day per threshold.
 */
class DailyReminderWorker(appContext: Context, params: WorkerParameters) :
    CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val settingsRepo = SettingsRepository(applicationContext)
        val settings = settingsRepo.settings.first()
        if (!settings.notificationsEnabled) return Result.success()
        val db = AppDatabase.get(applicationContext)
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val currency = settings.currency
        val now = System.currentTimeMillis()
        val spent = db.transactionDao().expenseSum(TimeUtils.dayStart(now), TimeUtils.dayEnd(now))

        if (hour in 7..9 && settings.morningReminderEnabled) {
            val limit = SpendLimitHelper.effectiveLimit(applicationContext, settings)
            NotificationHelper.show(
                applicationContext, CHANNEL_BUDGET, 1001,
                "Good morning",
                "Your daily spending budget is ${Finance.formatMinor(limit, currency)}. Spend wisely!"
            )
        }
        if (hour in 20..22 && settings.eveningSummaryEnabled) {
            val limit = SpendLimitHelper.effectiveLimit(applicationContext, settings)
            val verdict = if (spent <= limit) "You stayed within budget." else "You went over budget."
            NotificationHelper.show(
                applicationContext, CHANNEL_SUMMARY, 1002,
                "Today's spending: ${Finance.formatMinor(spent, currency)}",
                verdict
            )
        }
        return Result.success()
    }

    companion object {
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<DailyReminderWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(1, TimeUnit.HOURS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "spendmate_daily_reminder", ExistingPeriodicWorkPolicy.KEEP, request
            )
        }
    }
}

private object SpendLimitHelper {
    suspend fun effectiveLimit(context: Context, settings: com.spendmate.app.data.Settings): Long {
        if (settings.dailyLimitMinor > 0) return settings.dailyLimitMinor
        val days = Finance.remainingBudgetDays(TimeUtils.todayDayOfMonth(), TimeUtils.daysInMonth())
        return Finance.suggestedDailyBudget(
            settings.monthlyIncomeMinor,
            SettingsRepository(context).fixedExpenses(settings),
            settings.savingsTargetMinor, days
        )
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            DailyReminderWorker.schedule(context)
        }
    }
}
