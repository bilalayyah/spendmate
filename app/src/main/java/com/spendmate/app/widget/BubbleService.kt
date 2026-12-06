package com.spendmate.app.widget

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import com.spendmate.app.R
import com.spendmate.app.data.AppDatabase
import com.spendmate.app.data.SettingsRepository
import com.spendmate.app.domain.Finance
import com.spendmate.app.domain.TimeUtils
import com.spendmate.app.notifications.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Optional floating budget bubble. DISABLED BY DEFAULT.
 * Started only when the user enables it in Settings AND grants overlay
 * permission (SYSTEM_ALERT_WINDOW). Shows the remaining daily budget and
 * opens the app on tap. Stops itself when disabled.
 */
class BubbleService : Service() {
    private var windowManager: WindowManager? = null
    private var bubbleView: TextView? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        showBubble()
        return START_STICKY
    }

    private fun showBubble() {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager = wm
        if (bubbleView != null) return
        val view = TextView(this).apply {
            text = "…"
            textSize = 13f
            setPadding(24, 16, 24, 16)
            setBackgroundResource(android.R.drawable.dialog_holo_light_frame)
            setOnClickListener {
                val open = Intent(this@BubbleService, com.spendmate.app.MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                startActivity(open)
            }
        }
        bubbleView = view
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.END; y = 200 }
        runCatching { wm.addView(view, params) }
        refreshText()
    }

    private fun refreshText() {
        CoroutineScope(Dispatchers.IO).launch {
            val settings = SettingsRepository(this@BubbleService).settings.first()
            val db = AppDatabase.get(this@BubbleService)
            val now = System.currentTimeMillis()
            val spent = db.transactionDao().expenseSum(TimeUtils.dayStart(now), TimeUtils.dayEnd(now))
            val limit = if (settings.dailyLimitMinor > 0) settings.dailyLimitMinor else 0L
            val remaining = Finance.remaining(limit, spent)
            CoroutineScope(Dispatchers.Main).launch {
                bubbleView?.text = "${Finance.formatMinor(remaining, settings.currency)} left"
            }
        }
    }

    override fun onDestroy() {
        bubbleView?.let { runCatching { windowManager?.removeView(it) } }
        bubbleView = null
        super.onDestroy()
    }

    companion object {
        fun startIfEnabled(context: Context) {
            CoroutineScope(Dispatchers.IO).launch {
                val enabled = SettingsRepository(context).settings.first().bubbleEnabled
                if (!enabled) return@launch
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) return@launch
                context.startService(Intent(context, BubbleService::class.java))
            }
        }
    }
}
