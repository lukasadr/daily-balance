package com.example.dailycalculator.data.local.dao

import androidx.room.*
import com.example.dailycalculator.data.local.entity.*
import kotlinx.coroutines.flow.Flow

@Dao
interface FinanceDao {
    @Query("SELECT * FROM Account ORDER BY createdAt, id") fun accounts(): Flow<List<Account>>
    @Query("SELECT * FROM Account ORDER BY createdAt, id") suspend fun allAccounts(): List<Account>
    @Query("SELECT * FROM Account WHERE id = :id") suspend fun account(id: Long): Account?
    @Insert suspend fun insertAccount(account: Account): Long
    @Update suspend fun updateAccount(account: Account)
    @Delete suspend fun deleteAccount(account: Account)
    @Query("SELECT COUNT(*) FROM FinancialTransaction WHERE accountId = :accountId OR toAccountId = :accountId") suspend fun transactionCount(accountId: Long): Int

    @Query("SELECT * FROM Category ORDER BY type, name") fun categories(): Flow<List<Category>>
    @Query("SELECT * FROM Category ORDER BY type, name") suspend fun allCategories(): List<Category>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertCategories(categories: List<Category>)
    @Insert suspend fun insertCategory(category: Category): Long
    @Update suspend fun updateCategory(category: Category)
    @Delete suspend fun deleteCategory(category: Category)

    @Query("SELECT * FROM FinancialTransaction ORDER BY transactionDate DESC, createdAt DESC, id DESC") fun transactions(): Flow<List<FinancialTransaction>>
    @Query("SELECT * FROM FinancialTransaction ORDER BY transactionDate DESC, createdAt DESC, id DESC") suspend fun allTransactions(): List<FinancialTransaction>
    @Query("SELECT * FROM FinancialTransaction WHERE id = :id") suspend fun transaction(id: Long): FinancialTransaction?
    @Insert suspend fun insertTransaction(transaction: FinancialTransaction): Long
    @Update suspend fun updateTransaction(transaction: FinancialTransaction)
    @Delete suspend fun deleteTransaction(transaction: FinancialTransaction)
    @Query("SELECT * FROM FinancialTransaction WHERE transactionDate BETWEEN :from AND :through ORDER BY transactionDate DESC, createdAt DESC") fun transactionsBetween(from: Long, through: Long): Flow<List<FinancialTransaction>>

    @Query("SELECT * FROM SpendingSettings WHERE id = 1") fun settings(): Flow<SpendingSettings?>
    @Query("SELECT * FROM SpendingSettings WHERE id = 1") suspend fun getSettings(): SpendingSettings?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putSettings(settings: SpendingSettings)

    @Query("SELECT * FROM DailyTarget ORDER BY effectiveDate") fun targets(): Flow<List<DailyTarget>>
    @Query("SELECT * FROM DailyTarget ORDER BY effectiveDate") suspend fun allTargets(): List<DailyTarget>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putTarget(target: DailyTarget)
    @Query("DELETE FROM DailyTarget WHERE id = :id") suspend fun deleteTarget(id: Long)

    @Insert suspend fun insertAccounts(accounts: List<Account>)
    @Insert suspend fun insertAllCategories(categories: List<Category>)
    @Insert suspend fun insertTransactions(transactions: List<FinancialTransaction>)
    @Insert suspend fun insertTargets(targets: List<DailyTarget>)
    @Query("DELETE FROM FinancialTransaction") suspend fun clearTransactions()
    @Query("DELETE FROM Account") suspend fun clearAccounts()
    @Query("DELETE FROM Category") suspend fun clearCategories()
    @Query("DELETE FROM DailyTarget") suspend fun clearTargets()

    /** Replaces all stored data, or changes nothing if any row cannot be inserted. */
    @Transaction
    suspend fun replaceAll(
        accounts: List<Account>, categories: List<Category>, transactions: List<FinancialTransaction>,
        settings: SpendingSettings, targets: List<DailyTarget>
    ) {
        clearTransactions(); clearAccounts(); clearCategories(); clearTargets()
        insertAccounts(accounts); insertAllCategories(categories); insertTransactions(transactions)
        insertTargets(targets); putSettings(settings)
    }

    @Transaction
    suspend fun seedDefaults(today: Long) {
        // Existing settings mean defaults were already seeded; do not restore categories the user deleted.
        if (getSettings() != null) return
        putSettings(SpendingSettings(allowanceStartDate = today))
        insertCategories(listOf(
            Category(name = "Food", type = TransactionType.EXPENSE, icon = "restaurant"),
            Category(name = "Transportation", type = TransactionType.EXPENSE, icon = "directions_car"),
            Category(name = "Housing", type = TransactionType.EXPENSE, icon = "home"),
            Category(name = "Shopping", type = TransactionType.EXPENSE, icon = "shopping_bag"),
            Category(name = "Health", type = TransactionType.EXPENSE, icon = "medical_services"),
            Category(name = "Entertainment", type = TransactionType.EXPENSE, icon = "movie"),
            Category(name = "Education", type = TransactionType.EXPENSE, icon = "school"),
            Category(name = "Bills", type = TransactionType.EXPENSE, icon = "receipt"),
            Category(name = "Other", type = TransactionType.EXPENSE, icon = "category"),
            Category(name = "Salary", type = TransactionType.INCOME, icon = "payments"),
            Category(name = "Freelance", type = TransactionType.INCOME, icon = "work"),
            Category(name = "Business", type = TransactionType.INCOME, icon = "store"),
            Category(name = "Gifts", type = TransactionType.INCOME, icon = "card_giftcard"),
            Category(name = "Other income", type = TransactionType.INCOME, icon = "add")
        ))
    }
}
