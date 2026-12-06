package com.spendmate.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context

abstract class MoneyWidgetBase : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.refreshAll(context)
    }
}

class MoneyWidgetSmall : MoneyWidgetBase()
class MoneyWidgetMedium : MoneyWidgetBase()
class MoneyWidgetLarge : MoneyWidgetBase()
