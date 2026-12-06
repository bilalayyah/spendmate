package com.spendmate.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.widget.RemoteViews
import com.spendmate.app.MainActivity
import com.spendmate.app.R
import com.spendmate.app.data.AppDatabase
import com.spendmate.app.data.SettingsRepository
import com.spendmate.app.domain.Finance
import com.spendmate.app.domain.TimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Refreshes all three home-screen widgets after every expense, deletion and
 * budget change. The ring is drawn as a bitmap so RemoteViews can show a real
 * circular progress indicator. Colours follow the budget status thresholds.
 */
object WidgetUpdater {
    fun refreshAll(context: Context) {
        CoroutineScope(Dispatchers.IO).launch {
            val settings = SettingsRepository(context).settings.first()
            val db = AppDatabase.get(context)
            val now = System.currentTimeMillis()
            val spent = db.transactionDao().expenseSum(TimeUtils.dayStart(now), TimeUtils.dayEnd(now))
            val limit = if (settings.dailyLimitMinor > 0) {
                settings.dailyLimitMinor
            } else {
                val days = Finance.remainingBudgetDays(TimeUtils.todayDayOfMonth(), TimeUtils.daysInMonth())
                Finance.suggestedDailyBudget(
                    settings.monthlyIncomeMinor,
                    SettingsRepository(context).fixedExpenses(settings),
                    settings.savingsTargetMinor, days
                )
            }
            val remaining = Finance.remaining(limit, spent)
            val pct = Finance.usedPercent(limit, spent)
            val remainingPct = (100 - pct).coerceIn(0, 100)
            val status = Finance.status(limit, spent)
            val color = when (status) {
                Finance.BudgetStatus.GREEN -> Color.parseColor("#2E7D32")
                Finance.BudgetStatus.ORANGE -> Color.parseColor("#EF6C00")
                Finance.BudgetStatus.RED -> Color.parseColor("#C62828")
                Finance.BudgetStatus.DARK_RED -> Color.parseColor("#7F0000")
            }
            val currency = settings.currency
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val openApp = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val providers = listOf(
                MoneyWidgetSmall::class.java, MoneyWidgetMedium::class.java, MoneyWidgetLarge::class.java
            )
            for (provider in providers) {
                val ids = appWidgetManager.getAppWidgetIds(ComponentName(context, provider))
                for (id in ids) {
                    val views = RemoteViews(context.packageName, R.layout.widget_money)
                    views.setTextViewText(R.id.widget_title, "SPENDMATE")
                    views.setTextViewText(
                        R.id.widget_remaining,
                        "${Finance.formatMinor(remaining, currency)} LEFT"
                    )
                    views.setTextViewText(R.id.widget_percent, "$remainingPct% REMAINING")
                    views.setTextViewText(
                        R.id.widget_detail,
                        "Daily Budget: ${Finance.formatMinor(limit, currency)}  •  Spent Today: ${Finance.formatMinor(spent, currency)}"
                    )
                    views.setImageViewBitmap(R.id.widget_ring, drawRing(pct, color))
                    views.setOnClickPendingIntent(R.id.widget_root, openApp)
                    appWidgetManager.updateAppWidget(id, views)
                }
            }
        }
    }

    /** 200x200 ring bitmap: progress arc over a light track. */
    fun drawRing(percentUsed: Int, color: Int): Bitmap {
        val size = 200
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val track = Paint().apply {
            isAntiAlias = true; style = Paint.Style.STROKE; strokeWidth = 22f
            this.color = Color.parseColor("#E0E0E0")
        }
        val arc = Paint().apply {
            isAntiAlias = true; style = Paint.Style.STROKE; strokeWidth = 22f
            strokeCap = Paint.Cap.ROUND; this.color = color
        }
        val rect = RectF(16f, 16f, size - 16f, size - 16f)
        canvas.drawOval(rect, track)
        val sweep = (percentUsed.coerceIn(0, 100) / 100f) * 360f
        canvas.drawArc(rect, -90f, sweep, false, arc)
        return bmp
    }
}
