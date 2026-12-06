package com.spendmate.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "spendmate_settings")

/** All user settings. Financial figures are minor units. -1 daily limit means "auto". */
data class Settings(
    val onboardingDone: Boolean = false,
    val currency: String = "AED",
    val monthlyIncomeMinor: Long = 0,
    val rentMinor: Long = 0,
    val billsMinor: Long = 0,
    val transportBudgetMinor: Long = 0,
    val foodBudgetMinor: Long = 0,
    val savingsTargetMinor: Long = 0,
    val dailyLimitMinor: Long = -1,
    val carryForwardUnused: Boolean = true,
    val resetDayOfMonth: Int = 1,
    val notificationsEnabled: Boolean = true,
    val morningReminderEnabled: Boolean = true,
    val eveningSummaryEnabled: Boolean = true,
    val thresholdAlertsEnabled: Boolean = true,
    val bubbleEnabled: Boolean = false,
    val biometricEnabled: Boolean = false,
    val pinHash: String = "",
    val pinSalt: String = "",
    val themeMode: String = "SYSTEM", // SYSTEM, LIGHT, DARK
    val lastNotifiedDate: String = "",
    val notified50: Boolean = false,
    val notified80: Boolean = false,
    val notified100: Boolean = false
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val ONBOARDING = booleanPreferencesKey("onboarding_done")
        val CURRENCY = stringPreferencesKey("currency")
        val INCOME = longPreferencesKey("monthly_income_minor")
        val RENT = longPreferencesKey("rent_minor")
        val BILLS = longPreferencesKey("bills_minor")
        val TRANSPORT = longPreferencesKey("transport_minor")
        val FOOD = longPreferencesKey("food_minor")
        val SAVINGS = longPreferencesKey("savings_target_minor")
        val DAILY_LIMIT = longPreferencesKey("daily_limit_minor")
        val CARRY = booleanPreferencesKey("carry_forward")
        val RESET_DAY = intPreferencesKey("reset_day")
        val NOTIFS = booleanPreferencesKey("notifications_enabled")
        val MORNING = booleanPreferencesKey("morning_reminder")
        val EVENING = booleanPreferencesKey("evening_summary")
        val THRESHOLDS = booleanPreferencesKey("threshold_alerts")
        val BUBBLE = booleanPreferencesKey("bubble_enabled")
        val BIOMETRIC = booleanPreferencesKey("biometric_enabled")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val THEME = stringPreferencesKey("theme_mode")
        val LAST_NOTIFIED = stringPreferencesKey("last_notified_date")
        val N50 = booleanPreferencesKey("notified_50")
        val N80 = booleanPreferencesKey("notified_80")
        val N100 = booleanPreferencesKey("notified_100")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        Settings(
            onboardingDone = p[Keys.ONBOARDING] ?: false,
            currency = p[Keys.CURRENCY] ?: "AED",
            monthlyIncomeMinor = p[Keys.INCOME] ?: 0,
            rentMinor = p[Keys.RENT] ?: 0,
            billsMinor = p[Keys.BILLS] ?: 0,
            transportBudgetMinor = p[Keys.TRANSPORT] ?: 0,
            foodBudgetMinor = p[Keys.FOOD] ?: 0,
            savingsTargetMinor = p[Keys.SAVINGS] ?: 0,
            dailyLimitMinor = p[Keys.DAILY_LIMIT] ?: -1,
            carryForwardUnused = p[Keys.CARRY] ?: true,
            resetDayOfMonth = p[Keys.RESET_DAY] ?: 1,
            notificationsEnabled = p[Keys.NOTIFS] ?: true,
            morningReminderEnabled = p[Keys.MORNING] ?: true,
            eveningSummaryEnabled = p[Keys.EVENING] ?: true,
            thresholdAlertsEnabled = p[Keys.THRESHOLDS] ?: true,
            bubbleEnabled = p[Keys.BUBBLE] ?: false,
            biometricEnabled = p[Keys.BIOMETRIC] ?: false,
            pinHash = p[Keys.PIN_HASH] ?: "",
            pinSalt = p[Keys.PIN_SALT] ?: "",
            themeMode = p[Keys.THEME] ?: "SYSTEM",
            lastNotifiedDate = p[Keys.LAST_NOTIFIED] ?: "",
            notified50 = p[Keys.N50] ?: false,
            notified80 = p[Keys.N80] ?: false,
            notified100 = p[Keys.N100] ?: false
        )
    }

    suspend fun update(transform: (Settings) -> Settings, current: Settings) {
        val next = transform(current)
        context.dataStore.edit { p ->
            p[Keys.ONBOARDING] = next.onboardingDone
            p[Keys.CURRENCY] = next.currency
            p[Keys.INCOME] = next.monthlyIncomeMinor
            p[Keys.RENT] = next.rentMinor
            p[Keys.BILLS] = next.billsMinor
            p[Keys.TRANSPORT] = next.transportBudgetMinor
            p[Keys.FOOD] = next.foodBudgetMinor
            p[Keys.SAVINGS] = next.savingsTargetMinor
            p[Keys.DAILY_LIMIT] = next.dailyLimitMinor
            p[Keys.CARRY] = next.carryForwardUnused
            p[Keys.RESET_DAY] = next.resetDayOfMonth
            p[Keys.NOTIFS] = next.notificationsEnabled
            p[Keys.MORNING] = next.morningReminderEnabled
            p[Keys.EVENING] = next.eveningSummaryEnabled
            p[Keys.THRESHOLDS] = next.thresholdAlertsEnabled
            p[Keys.BUBBLE] = next.bubbleEnabled
            p[Keys.BIOMETRIC] = next.biometricEnabled
            p[Keys.PIN_HASH] = next.pinHash
            p[Keys.PIN_SALT] = next.pinSalt
            p[Keys.THEME] = next.themeMode
            p[Keys.LAST_NOTIFIED] = next.lastNotifiedDate
            p[Keys.N50] = next.notified50
            p[Keys.N80] = next.notified80
            p[Keys.N100] = next.notified100
        }
    }

    /** Fixed monthly outgoings used by the suggested-budget formula. */
    fun fixedExpenses(s: Settings): Long =
        s.rentMinor + s.billsMinor + s.transportBudgetMinor + s.foodBudgetMinor
}
