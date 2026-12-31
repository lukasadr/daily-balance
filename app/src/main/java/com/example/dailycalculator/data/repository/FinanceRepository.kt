package com.example.dailycalculator.data.repository

import androidx.room.withTransaction
import com.example.dailycalculator.data.BackupData
import com.example.dailycalculator.data.local.AppDatabase
import com.example.dailycalculator.data.local.dao.FinanceDao
import com.example.dailycalculator.data.local.entity.*
import com.example.dailycalculator.domain.FinanceMath
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.delay
import java.time.LocalDate

data class FinanceSnapshot(
    val accounts: List<Account>, val categories: List<Category>, val transactions: List<FinancialTransaction>,
    val settings: SpendingSettings, val targets: List<DailyTarget>, val preferences: com.example.dailycalculator.data.UserPreferences,
    val totals: com.example.dailycalculator.domain.DashboardTotals
)
private data class FinanceData(
    val accounts: List<Account>, val categories: List<Category>, val transactions: List<FinancialTransaction>,
    val settings: SpendingSettings?, val targets: List<DailyTarget>
)

class FinanceRepository(private val database: AppDatabase, private val dao: FinanceDao, private val prefs: com.example.dailycalculator.data.PreferencesStore) {
    private val data = combine(dao.accounts(), dao.categories(), dao.transactions(), dao.settings(), dao.targets()) { accounts, categories, txs, settings, targets ->
        FinanceData(accounts, categories, txs, settings, targets)
    }
    private val preferencesAndData = combine(data, prefs.preferences) { data, preferences -> data to preferences }
    private val today = flow {
        while (true) {
            val date = LocalDate.now()
            emit(date)
            val next = date.plusDays(1).atStartOfDay()
            val millis = java.time.Duration.between(java.time.LocalDateTime.now(), next).toMillis().coerceAtLeast(1)
            delay(millis)
        }
    }
    val snapshot = combine(preferencesAndData, today) { (data, preferences), date ->
        val settings = data.settings
        if (settings == null) null else FinanceSnapshot(data.accounts, data.categories, data.transactions, settings, data.targets, preferences,
            FinanceMath.totals(data.accounts, data.transactions, settings, data.targets, date))
    }

    suspend fun initialize() = dao.seedDefaults(LocalDate.now().toEpochDay())
    suspend fun saveAccount(account: Account) = database.withTransaction {
        require(account.name.isNotBlank()) { "Account name is required" }
        FinanceMath.requireAllowedAmount(account.initialBalance)
        if (account.id == 0L) { dao.insertAccount(account); Unit } else {
            require(dao.account(account.id) != null) { "Account no longer exists" }
            dao.updateAccount(account)
        }
    }
    suspend fun deleteAccountSafely(id: Long): Boolean = database.withTransaction {
        val account = dao.account(id) ?: return@withTransaction false
        if (dao.transactionCount(id) != 0) return@withTransaction false
        dao.deleteAccount(account); true
    }
    suspend fun saveCategory(category: Category) = database.withTransaction {
        require(category.name.isNotBlank()) { "Category name is required" }
        if (category.id == 0L) { dao.insertCategory(category); Unit } else dao.updateCategory(category)
    }
    suspend fun deleteCategory(category: Category) = dao.deleteCategory(category)
    suspend fun saveTransaction(tx: FinancialTransaction) = database.withTransaction {
        com.example.dailycalculator.domain.FinanceMath.validateTransaction(tx, dao.allAccounts(), dao.allCategories())
        if (tx.id == 0L) { dao.insertTransaction(tx); Unit } else {
            require(dao.transaction(tx.id) != null) { "Transaction no longer exists" }
            dao.updateTransaction(tx.copy(updatedAt = System.currentTimeMillis()))
        }
    }
    suspend fun deleteTransaction(id: Long) { dao.transaction(id)?.let { dao.deleteTransaction(it) } }
    suspend fun saveSettings(settings: SpendingSettings) = dao.putSettings(settings)
    suspend fun saveAllowanceConfiguration(amount: Long, effectiveDate: LocalDate, settings: SpendingSettings) = database.withTransaction {
        require(amount >= 0) { "Daily target cannot be negative" }
        FinanceMath.requireAllowedAmount(amount)
        FinanceMath.requireAllowedAmount(settings.initialAllowance)
        val previous = dao.allTargets().firstOrNull { it.effectiveDate == effectiveDate.toEpochDay() }
        dao.putTarget(DailyTarget(id = previous?.id ?: 0, effectiveDate = effectiveDate.toEpochDay(), amount = amount))
        dao.putSettings(settings)
    }
    suspend fun setTheme(theme: String) = prefs.setTheme(theme)
    suspend fun restore(backup: BackupData) {
        dao.replaceAll(backup.accounts, backup.categories, backup.transactions, backup.settings, backup.targets)
        prefs.setTheme(backup.theme)
    }
    suspend fun allData() = Triple(dao.allAccounts(), dao.allCategories(), dao.allTransactions())
}
