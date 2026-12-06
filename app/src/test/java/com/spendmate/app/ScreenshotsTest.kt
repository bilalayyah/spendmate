package com.spendmate.app

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.spendmate.app.data.SavingsGoalEntity
import com.spendmate.app.data.TransactionEntity
import com.spendmate.app.data.TransactionType
import com.spendmate.app.ui.DashboardState
import com.spendmate.app.ui.screens.HomeScreen
import com.spendmate.app.ui.screens.SavingsScreen
import com.spendmate.app.ui.theme.SpendMateTheme
import org.junit.Rule
import org.junit.Test

/**
 * Paparazzi screenshot tests: they render the REAL Compose screens on the JVM
 * (no emulator needed) and produce PNGs under build/paparazzi — these are the
 * Play Store screenshots, taken from the actual implemented UI.
 * Run with: ./gradlew verifyPaparazziDebug (writes new snapshots on first run).
 */
class ScreenshotsTest {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_6_PRO,
        theme = "android:Theme.Material.Light.NoActionBar"
    )

    private fun sampleTx() = listOf(
        TransactionEntity(
            id = 1, amountMinor = 200, description = "tea",
            categoryId = 1, type = TransactionType.EXPENSE,
            timestampMillis = System.currentTimeMillis()
        ),
        TransactionEntity(
            id = 2, amountMinor = 1500, description = "taxi",
            categoryId = 3, type = TransactionType.EXPENSE,
            timestampMillis = System.currentTimeMillis() - 3_600_000
        ),
        TransactionEntity(
            id = 3, amountMinor = 2500, description = "groceries",
            categoryId = 2, type = TransactionType.EXPENSE,
            timestampMillis = System.currentTimeMillis() - 7_200_000
        )
    )

    @Test
    fun homeLight() {
        paparazzi.snapshot {
            SpendMateTheme(themeMode = "LIGHT") {
                HomeScreen(
                    dashboard = DashboardState(
                        dailyLimitMinor = 5000, spentTodayMinor = 1800,
                        spentWeekMinor = 12400, spentMonthMinor = 48200,
                        incomeMonthMinor = 500000, remainingMinor = 3200, usedPercent = 36
                    ),
                    currency = "AED",
                    recent = sampleTx(),
                    categoryNames = mapOf(1L to "Food & Drinks", 2L to "Groceries", 3L to "Transport"),
                    onQuickAdd = {}, onDelete = {}
                )
            }
        }
    }

    @Test
    fun homeDark() {
        paparazzi.snapshot {
            SpendMateTheme(themeMode = "DARK") {
                HomeScreen(
                    dashboard = DashboardState(
                        dailyLimitMinor = 5000, spentTodayMinor = 4700,
                        spentWeekMinor = 21000, spentMonthMinor = 61000,
                        incomeMonthMinor = 500000, remainingMinor = 300, usedPercent = 94
                    ),
                    currency = "AED",
                    recent = sampleTx(),
                    categoryNames = mapOf(1L to "Food & Drinks", 2L to "Groceries", 3L to "Transport"),
                    onQuickAdd = {}, onDelete = {}
                )
            }
        }
    }

    @Test
    fun savings() {
        paparazzi.snapshot {
            SpendMateTheme(themeMode = "LIGHT") {
                SavingsScreen(
                    goals = listOf(
                        SavingsGoalEntity(id = 1, name = "New Phone", targetMinor = 200000, createdMillis = 0),
                        SavingsGoalEntity(id = 2, name = "Emergency Fund", targetMinor = 500000, createdMillis = 0)
                    ),
                    balances = mapOf(1L to 65000L, 2L to 120000L),
                    currency = "AED",
                    onAddGoal = { _, _ -> }, onTransfer = { _, _ -> }
                )
            }
        }
    }
}
