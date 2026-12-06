package com.spendmate.app

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.spendmate.app.backup.BackupManager
import com.spendmate.app.data.AppDatabase
import com.spendmate.app.data.Settings
import com.spendmate.app.data.SettingsRepository
import com.spendmate.app.data.SpendMateRepository
import com.spendmate.app.data.TransactionType
import com.spendmate.app.domain.TimeUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * Database scenarios from the master prompt, run against a real Room database
 * under Robolectric: TEST 5 (savings transfer is not an expense), TEST 6
 * (close/reopen persistence), TEST 9 (backup/restore round-trip), plus
 * duplicate-submission protection and widget math inputs.
 */
@RunWith(RobolectricTestRunner::class)
class RepositoryTest {
    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repo: SpendMateRepository
    private val settings = Settings(currency = "AED", dailyLimitMinor = 5000)

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = SpendMateRepository(db, SettingsRepository(context))
    }

    @After
    fun tearDown() {
        db.close()
    }

    // TEST 5: Transfer AED 100 to savings -> savings +100, expense total unchanged.
    @Test
    fun test5_savingsTransferIsNotExpense() = runBlocking {
        val goalId = repo.addSavingsGoal("New Phone", 200_000, null)
        val before = repo.spentInRange(TimeUtils.dayStart(), TimeUtils.dayEnd())
        repo.transferToSavings(goalId, 10_000, settings)
        assertEquals(10_000L, repo.goalBalance(goalId))
        assertEquals(before, repo.spentInRange(TimeUtils.dayStart(), TimeUtils.dayEnd()))
        // Withdrawal reduces the balance and still never touches expenses.
        repo.transferToSavings(goalId, -4_000, settings)
        assertEquals(6_000L, repo.goalBalance(goalId))
        assertEquals(before, repo.spentInRange(TimeUtils.dayStart(), TimeUtils.dayEnd()))
    }

    // TEST 6: Close and reopen -> all records remain intact (file-backed DB).
    @Test
    fun test6_persistenceAcrossReopen() = runBlocking {
        val file = File(context.cacheDir, "persist-test.db")
        val fileDb = Room.databaseBuilder(context, AppDatabase::class.java, file.absolutePath)
            .allowMainThreadQueries()
            .build()
        val fileRepo = SpendMateRepository(fileDb, SettingsRepository(context))
        fileRepo.addQuickExpense("2 tea", settings)
        fileRepo.addQuickExpense("15 taxi", settings)
        fileRepo.addSavingsGoal("Emergency Fund", 500_000, null)
        fileDb.close()

        val reopened = Room.databaseBuilder(context, AppDatabase::class.java, file.absolutePath)
            .allowMainThreadQueries()
            .build()
        val reopenedRepo = SpendMateRepository(reopened, SettingsRepository(context))
        assertEquals(2, reopened.transactionDao().count())
        assertEquals(1700L, reopenedRepo.spentInRange(TimeUtils.dayStart(), TimeUtils.dayEnd()))
        assertEquals(1, reopened.savingsGoals.first().size)
        reopened.close()
        file.delete()
    }

    // TEST 9: Export and restore backup -> records, categories, settings, goals restored.
    @Test
    fun test9_backupRestore() = runBlocking {
        repo.addQuickExpense("2 tea", settings)
        repo.addQuickExpense("15 taxi", settings)
        val goalId = repo.addSavingsGoal("Travel", 100_000, null)
        repo.transferToSavings(goalId, 5_000, settings)

        val backupFile = File(context.cacheDir, "spendmate-test-backup.json")
        val uri = Uri.fromFile(backupFile)
        assertTrue(BackupManager(context).exportJson(uri))
        assertTrue(backupFile.length() > 0)

        // Wipe and restore into a fresh database.
        val fresh = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val freshRepo = SpendMateRepository(fresh, SettingsRepository(context))
        val restored = BackupManager(context).importJson(uri)
        assertEquals(3, restored) // 2 expenses + 1 transfer
        assertEquals(1700L, freshRepo.spentInRange(TimeUtils.dayStart(), TimeUtils.dayEnd()))
        assertEquals(5_000L, freshRepo.goalBalance(goalId))
        fresh.close()
    }

    // Duplicate submission protection: same line twice within 2 seconds -> one row.
    @Test
    fun duplicateProtection() = runBlocking {
        assertNotNull(repo.addQuickExpense("2 tea", settings))
        assertNull(repo.addQuickExpense("2 tea", settings))
        assertEquals(1, db.transactionDao().count())
    }

    // Quick-add end to end: "2" then "10" then "40" (tests 1-3 at the DB level).
    @Test
    fun quickAddSequence() = runBlocking {
        repo.addQuickExpense("2", settings)
        assertEquals(200L, repo.spentInRange(TimeUtils.dayStart(), TimeUtils.dayEnd()))
        repo.addQuickExpense("10", settings)
        assertEquals(1200L, repo.spentInRange(TimeUtils.dayStart(), TimeUtils.dayEnd()))
        repo.addQuickExpense("40", settings)
        assertEquals(5200L, repo.spentInRange(TimeUtils.dayStart(), TimeUtils.dayEnd()))
        // Delete the 40 and we are back to 12 (test 4).
        val all = repo.allTransactions.first()
        val forty = all.first { it.amountMinor == 4000L }
        repo.deleteTransaction(forty.id)
        assertEquals(1200L, repo.spentInRange(TimeUtils.dayStart(), TimeUtils.dayEnd()))
        // Undo restores it.
        repo.restoreTransaction(forty)
        assertEquals(5200L, repo.spentInRange(TimeUtils.dayStart(), TimeUtils.dayEnd()))
    }

    // Income rows never count as expenses.
    @Test
    fun incomeIsSeparate() = runBlocking {
        repo.addIncome(500_000, "Salary", "Other", settings)
        assertEquals(0L, repo.spentInRange(TimeUtils.dayStart(), TimeUtils.dayEnd()))
        assertEquals(500_000L, repo.incomeInRange(TimeUtils.dayStart(), TimeUtils.dayEnd()))
        val tx = repo.allTransactions.first().first()
        assertEquals(TransactionType.INCOME, tx.type)
    }
}
