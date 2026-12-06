package com.spendmate.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.spendmate.app.SpendMateApp
import com.spendmate.app.data.Settings
import com.spendmate.app.data.TransactionEntity
import com.spendmate.app.domain.Finance
import com.spendmate.app.domain.TimeUtils
import com.spendmate.app.notifications.ThresholdAlerts
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class DashboardState(
    val dailyLimitMinor: Long = 0,
    val spentTodayMinor: Long = 0,
    val spentWeekMinor: Long = 0,
    val spentMonthMinor: Long = 0,
    val incomeMonthMinor: Long = 0,
    val remainingMinor: Long = 0,
    val usedPercent: Int = 0
)

sealed interface QuickAddResult {
    data object Added : QuickAddResult
    data object Invalid : QuickAddResult
    data object Duplicate : QuickAddResult
}

class SpendMateViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as SpendMateApp).repository
    private val settingsRepo = (app as SpendMateApp).settingsRepository

    val settings: StateFlow<Settings?> = repo.settings.let {
        // Collected in the UI with collectAsState; exposed as a cold flow holder.
        MutableStateFlow<Settings?>(null).also { state ->
            viewModelScope.launch { repo.settings.collect { s -> state.value = s } }
        }
    }
    val recentTransactions = repo.recentTransactions
    val categories = repo.categories
    val savingsGoals = repo.savingsGoals
    val recurringIncome = repo.recurringIncome

    private val _dashboard = MutableStateFlow(DashboardState())
    val dashboard: StateFlow<DashboardState> = _dashboard.asStateFlow()

    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var lastDeleted: TransactionEntity? = null

    init {
        viewModelScope.launch {
            repo.settings.collect { refreshDashboard(it) }
        }
    }

    suspend fun refreshDashboard(s: Settings) {
        val now = System.currentTimeMillis()
        val limit = repo.effectiveDailyLimit(s)
        val today = repo.spentInRange(TimeUtils.dayStart(now), TimeUtils.dayEnd(now))
        val week = repo.spentInRange(TimeUtils.weekStart(now), TimeUtils.dayEnd(now))
        val month = repo.spentInRange(TimeUtils.monthStart(now), TimeUtils.monthEnd(now))
        val income = repo.incomeInRange(TimeUtils.monthStart(now), TimeUtils.monthEnd(now))
        _dashboard.value = DashboardState(
            dailyLimitMinor = limit,
            spentTodayMinor = today,
            spentWeekMinor = week,
            spentMonthMinor = month,
            incomeMonthMinor = income,
            remainingMinor = Finance.remaining(limit, today),
            usedPercent = Finance.usedPercent(limit, today)
        )
    }

    fun quickAdd(input: String) {
        viewModelScope.launch {
            val s = settings.value ?: return@launch
            when (val id = repo.addQuickExpense(input, s)) {
                null -> {
                    // Distinguish invalid input from a duplicate by re-parsing.
                    val parsed = com.spendmate.app.domain.ExpenseParser.parse(input, s.currency)
                    _messages.emit(if (parsed == null) "Enter an amount, e.g. 2 or 15 taxi" else "Already added — duplicate ignored")
                }
                else -> {
                    refreshDashboard(s)
                    ThresholdAlerts.checkAndNotify(
                        getApplication(), settingsRepo,
                        _dashboard.value.spentTodayMinor, _dashboard.value.dailyLimitMinor
                    )
                    _messages.emit("Expense added")
                }
            }
        }
    }

    fun deleteTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            lastDeleted = repo.deleteTransaction(tx.id)
            settings.value?.let { refreshDashboard(it) }
            _messages.emit("Deleted — tap Undo to restore")
        }
    }

    fun undoDelete() {
        viewModelScope.launch {
            lastDeleted?.let { repo.restoreTransaction(it) }
            lastDeleted = null
            settings.value?.let { refreshDashboard(it) }
        }
    }

    fun updateSettings(transform: (Settings) -> Settings) {
        viewModelScope.launch {
            val current = settings.value ?: return@launch
            settingsRepo.update(transform, current)
        }
    }

    fun transferToSavings(goalId: Long, amountMinor: Long) {
        viewModelScope.launch {
            val s = settings.value ?: return@launch
            repo.transferToSavings(goalId, amountMinor, s)
            _messages.emit(if (amountMinor > 0) "Added to savings" else "Withdrawn from savings")
        }
    }

    suspend fun goalBalance(goalId: Long): Long = repo.goalBalance(goalId)
}
