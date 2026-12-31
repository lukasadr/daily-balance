package com.example.dailycalculator.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class TransactionType { INCOME, EXPENSE }

@Entity
data class Account(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val initialBalance: Long,
    val description: String = "",
    val icon: String = "account_balance_wallet",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(indices = [Index("type"), Index(value = ["name", "type"], unique = true)])
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: TransactionType,
    val icon: String = "category",
    val color: Long = 0
)

@Entity(
    indices = [Index("accountId"), Index("categoryId"), Index("transactionDate"), Index("type"), Index("transactionDate", "accountId")],
    foreignKeys = [
        ForeignKey(entity = Account::class, parentColumns = ["id"], childColumns = ["accountId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = Category::class, parentColumns = ["id"], childColumns = ["categoryId"], onDelete = ForeignKey.SET_NULL)
    ]
)
data class FinancialTransaction(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,
    val categoryId: Long? = null,
    val type: TransactionType,
    val amount: Long,
    val description: String = "",
    /** Calendar date as LocalDate.toEpochDay(), independent of device time zone changes. */
    val transactionDate: Long,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity
data class SpendingSettings(
    @PrimaryKey val id: Int = 1,
    val initialAllowance: Long = 0,
    val allowanceStartDate: Long,
    val currency: String = "MGA"
)

@Entity(indices = [Index(value = ["effectiveDate"], unique = true)])
data class DailyTarget(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val effectiveDate: Long,
    val amount: Long
)
