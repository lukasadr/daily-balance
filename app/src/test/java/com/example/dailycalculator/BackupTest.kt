package com.example.dailycalculator

import android.app.Application
import androidx.room.Room
import com.example.dailycalculator.data.BackupCodec
import com.example.dailycalculator.data.BackupData
import com.example.dailycalculator.data.PreferencesStore
import com.example.dailycalculator.data.local.AppDatabase
import com.example.dailycalculator.data.local.entity.*
import com.example.dailycalculator.data.repository.FinanceRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class BackupTest {
    private val backup = BackupData(
        accounts = listOf(Account(7, "Épargne", -500, "main", createdAt = 1), Account(9, "Cash", 100, createdAt = 2)),
        categories = listOf(Category(40, "Food", TransactionType.EXPENSE), Category(41, "Salary", TransactionType.INCOME)),
        transactions = listOf(
            FinancialTransaction(12, 9, null, TransactionType.EXPENSE, 30, "", 20_001, 5, 6),
            FinancialTransaction(11, 7, 41, TransactionType.INCOME, 5_000_000_000, "pay \"x\"", 20_000, 3, 4),
            FinancialTransaction(10, 7, null, TransactionType.TRANSFER, 40, "", 19_999, 1, 2, toAccountId = 9),
            FinancialTransaction(8, 7, 40, TransactionType.EXPENSE, 900, "Rent", 19_998, 1, 2, countsTowardAllowance = false)
        ),
        settings = SpendingSettings(initialAllowance = -50, allowanceStartDate = 20_000, currency = "EUR"),
        targets = listOf(DailyTarget(3, 20_000, 1_000)), theme = "dark"
    )

    private fun rejects(data: BackupData) {
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.decode(BackupCodec.encode(data)) }
    }

    @Test fun roundTripPreservesEverything() {
        assertEquals(backup, BackupCodec.read(BackupCodec.encode(backup).byteInputStream()))
    }

    @Test fun rejectsFilesThatAreNotUsableBackups() {
        val json = BackupCodec.encode(backup)
        listOf("", "hello", "[]", "{}", """{"formatVersion":1}""", json.dropLast(20),
            json.replace("\"formatVersion\": 2", "\"formatVersion\": 3"),
            json.replace("\"amount\": 30", "\"amount\": 30.5")
        ).forEach { text ->
            assertNotEquals(json, text)
            assertThrows(IllegalArgumentException::class.java) { BackupCodec.decode(text) }
        }
    }

    @Test fun rejectsInconsistentData() {
        rejects(backup.copy(accounts = backup.accounts.take(1)))
        rejects(backup.copy(accounts = backup.accounts + backup.accounts[0]))
        rejects(backup.copy(categories = backup.categories + backup.categories[0].copy(id = 99)))
        rejects(backup.copy(transactions = listOf(backup.transactions[0].copy(id = 0))))
        rejects(backup.copy(transactions = listOf(backup.transactions[0].copy(transactionDate = Long.MAX_VALUE))))
        rejects(backup.copy(accounts = backup.accounts.map { it.copy(initialBalance = Long.MAX_VALUE) }))
        rejects(backup.copy(targets = backup.targets + backup.targets[0].copy(id = 4)))
        rejects(backup.copy(settings = backup.settings.copy(currency = "???")))
        rejects(backup.copy(theme = "???"))
    }

    @Test fun restoresBackupsMadeBeforeTransfersExisted() {
        val old = backup.copy(transactions = backup.transactions.take(2))
        val json = org.json.JSONObject(BackupCodec.encode(old)).put("formatVersion", 1)
        val rows = json.getJSONArray("transactions")
        repeat(rows.length()) { rows.getJSONObject(it).remove("toAccountId"); rows.getJSONObject(it).remove("countsTowardAllowance") }
        assertEquals(old, BackupCodec.decode(json.toString()))
    }

    @Test fun accountsOnEitherSideOfATransferCannotBeDeleted() = withRepository { _, repository ->
        repository.restore(backup.copy(transactions = backup.transactions.filter { it.type == TransactionType.TRANSFER }))
        assertFalse(repository.deleteAccountSafely(7))
        assertFalse(repository.deleteAccountSafely(9))
    }

    private fun withRepository(test: suspend (AppDatabase, FinanceRepository) -> Unit) {
        val context = RuntimeEnvironment.getApplication()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try { runBlocking { test(db, FinanceRepository(db, db.financeDao(), PreferencesStore(context))) } } finally { db.close() }
    }

    @Test fun restoreReplacesExistingData() = withRepository { db, repository ->
        val dao = db.financeDao()
        repository.initialize()
        val old = dao.insertAccount(Account(name = "Old", initialBalance = 1))
        dao.insertTransaction(FinancialTransaction(accountId = old, type = TransactionType.EXPENSE, amount = 1, transactionDate = 20_000))
        repository.restore(backup)
        repository.initialize()
        val restored = repository.snapshot.first { it != null }!!
        assertEquals(backup, BackupData(restored.accounts, restored.categories, restored.transactions, restored.settings, restored.targets, restored.preferences.theme))
    }

    @Test fun failedRestoreKeepsExistingData() = withRepository { db, repository ->
        val dao = db.financeDao()
        repository.initialize()
        dao.insertAccount(Account(name = "Old", initialBalance = 1))
        val categories = dao.allCategories()
        val broken = backup.copy(accounts = emptyList())
        assertTrue(runCatching { repository.restore(broken) }.isFailure)
        assertEquals(listOf("Old"), dao.allAccounts().map { it.name })
        assertEquals(categories, dao.allCategories())
    }

    @Test fun deletedDefaultCategoriesStayDeleted() = withRepository { db, repository ->
        repository.initialize()
        val food = db.financeDao().allCategories().first { it.name == "Food" }
        repository.deleteCategory(food)
        repository.initialize()
        assertTrue(db.financeDao().allCategories().none { it.name == "Food" })
    }
}
