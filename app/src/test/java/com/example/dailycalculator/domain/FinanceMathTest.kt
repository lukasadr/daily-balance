package com.example.dailycalculator.domain

import com.example.dailycalculator.data.local.entity.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class FinanceMathTest {
    private val start = LocalDate.of(2026, 1, 1)
    private val settings = SpendingSettings(initialAllowance = 0, allowanceStartDate = start.toEpochDay())
    private val targets = listOf(DailyTarget(id = 1, effectiveDate = start.toEpochDay(), amount = 20_000))
    private fun tx(id: Long, type: TransactionType, amount: Long, date: LocalDate, account: Long = 1) =
        FinancialTransaction(id = id, accountId = account, type = type, amount = amount, transactionDate = date.toEpochDay())
    private fun allowance(rows: List<FinancialTransaction>, day: LocalDate, targetRows: List<DailyTarget> = targets, config: SpendingSettings = settings) =
        FinanceMath.allowanceThrough(config, targetRows, rows, day)

    @Test fun accountBalanceUsesInitialIncomeAndExpenses() {
        val account = Account(id = 1, name = "Wallet", initialBalance = 100_000)
        val transactions = listOf(tx(1, TransactionType.INCOME, 15_000, start), tx(2, TransactionType.EXPENSE, 32_000, start.plusDays(1)))
        assertEquals(83_000L, FinanceMath.accountBalance(account, transactions))
    }

    @Test fun multipleAccountsAndGlobalBalanceAreIndependent() {
        val accounts = listOf(Account(id = 1, name = "Cash", initialBalance = 100), Account(id = 2, name = "Bank", initialBalance = 900))
        val rows = listOf(tx(1, TransactionType.EXPENSE, 30, start, 1), tx(2, TransactionType.INCOME, 50, start, 2))
        assertEquals(70L, FinanceMath.accountBalance(accounts[0], rows))
        assertEquals(950L, FinanceMath.accountBalance(accounts[1], rows))
        assertEquals(1_020L, FinanceMath.globalBalance(accounts, rows))
    }

    @Test fun underspendingCarriesForwardAndNoTransactionDaysAccumulate() {
        assertEquals(5_000L, allowance(listOf(tx(1, TransactionType.EXPENSE, 15_000, start)), start))
        assertEquals(40_000L, allowance(emptyList(), start.plusDays(1)))
    }

    @Test fun overspendingCreatesNegativeAllowanceThenIsRecovered() {
        val rows = listOf(tx(1, TransactionType.EXPENSE, 15_000, start), tx(2, TransactionType.EXPENSE, 35_000, start.plusDays(1)), tx(3, TransactionType.EXPENSE, 10_000, start.plusDays(2)))
        assertEquals(-10_000L, allowance(rows, start.plusDays(1)))
        assertEquals(0L, allowance(rows, start.plusDays(2)))
        assertEquals(15_000L, allowance(rows + tx(4, TransactionType.EXPENSE, 5_000, start.plusDays(3)), start.plusDays(3)))
    }

    @Test fun incomeDoesNotChangeAllowanceAndAccountDoesNotMatter() {
        val expense = tx(1, TransactionType.EXPENSE, 5_000, start, account = 42)
        val before = allowance(listOf(expense), start)
        val afterIncome = allowance(listOf(expense, tx(2, TransactionType.INCOME, 500_000, start)), start)
        assertEquals(15_000L, before)
        assertEquals(before, afterIncome)
    }

    @Test fun historicalExpenseEditsAndDeletesRecalculateFromTransactions() {
        val original = tx(1, TransactionType.EXPENSE, 5_000, start)
        assertEquals(55_000L, allowance(listOf(original), start.plusDays(2)))
        assertEquals(35_000L, allowance(listOf(original.copy(amount = 25_000)), start.plusDays(2)))
        assertEquals(60_000L, allowance(emptyList(), start.plusDays(2)))
    }

    @Test fun changingTargetUsesEffectiveDateWithoutRewritingEarlierDays() {
        val changed = targets + DailyTarget(id = 2, effectiveDate = start.plusDays(2).toEpochDay(), amount = 10_000)
        assertEquals(40_000L, allowance(emptyList(), start.plusDays(1), changed))
        assertEquals(50_000L, allowance(emptyList(), start.plusDays(2), changed))
        assertEquals(70_000L, allowance(emptyList(), start.plusDays(4), changed))
    }

    @Test fun allowanceStartDateAndInitialAmountAreRespected() {
        val config = SpendingSettings(initialAllowance = 7_000, allowanceStartDate = start.plusDays(2).toEpochDay())
        val rows = listOf(tx(1, TransactionType.EXPENSE, 50_000, start), tx(2, TransactionType.EXPENSE, 3_000, start.plusDays(2)))
        val activeTarget = listOf(DailyTarget(id = 1, effectiveDate = start.plusDays(2).toEpochDay(), amount = 10_000))
        assertEquals(7_000L, allowance(rows, start.plusDays(1), targetRows = activeTarget, config = config))
        assertEquals(14_000L, allowance(rows, start.plusDays(2), targetRows = activeTarget, config = config))
    }

    @Test fun editingAccountAssociationMovesImpactToNewAccount() {
        val first = Account(id = 1, name = "A", initialBalance = 1_000)
        val second = Account(id = 2, name = "B", initialBalance = 1_000)
        val expense = tx(1, TransactionType.EXPENSE, 200, start)
        assertEquals(800L, FinanceMath.accountBalance(first, listOf(expense)))
        val moved = expense.copy(accountId = 2)
        assertEquals(1_000L, FinanceMath.accountBalance(first, listOf(moved)))
        assertEquals(800L, FinanceMath.accountBalance(second, listOf(moved)))
    }

    @Test fun validatesPositiveAmountsAndExistingAccounts() {
        val account = Account(id = 1, name = "Cash", initialBalance = 0)
        val category = Category(id = 1, name = "Salary", type = TransactionType.INCOME)
        val valid = tx(1, TransactionType.EXPENSE, 1, start)
        FinanceMath.validateTransaction(valid, listOf(account), emptyList())
        assertThrows(IllegalArgumentException::class.java) { FinanceMath.validateTransaction(valid.copy(amount = 0), listOf(account), emptyList()) }
        assertThrows(IllegalArgumentException::class.java) { FinanceMath.validateTransaction(valid.copy(accountId = 2), listOf(account), emptyList()) }
        assertThrows(IllegalArgumentException::class.java) { FinanceMath.validateTransaction(valid.copy(categoryId = category.id), listOf(account), listOf(category)) }
    }

    @Test fun calculatorEvaluatesWholeNumberExpressions() {
        assertEquals(20_500L, AmountExpression.evaluate("5000+12000+3500"))
        assertEquals(17_000L, AmountExpression.evaluate("(5000+12000)*3/3"))
    }

    @Test fun calculatorRoundsUnevenDivisionToNearestWholeAmount() {
        assertEquals(3L, AmountExpression.evaluate("10/3"))
        assertEquals(10L, AmountExpression.evaluate("10/3*3"))
        assertEquals(3L, AmountExpression.evaluate("5/2"))
        assertEquals(1L, AmountExpression.evaluate("1/3*3/2"))
        assertThrows(ArithmeticException::class.java) { AmountExpression.evaluate("1/0") }
    }

    @Test fun rejectsAmountsAboveTheLimit() {
        val account = Account(id = 1, name = "Cash", initialBalance = 0)
        val max = tx(1, TransactionType.EXPENSE, FinanceMath.MAX_AMOUNT, start)
        FinanceMath.validateTransaction(max, listOf(account), emptyList())
        assertThrows(IllegalArgumentException::class.java) {
            FinanceMath.validateTransaction(max.copy(amount = FinanceMath.MAX_AMOUNT + 1), listOf(account), emptyList())
        }
        assertFalse(FinanceMath.isAllowedAmount(Long.MIN_VALUE))
    }

    @Test fun transferMovesMoneyWithoutChangingTotalAllowanceOrStatistics() {
        val accounts = listOf(Account(id = 1, name = "Bank", initialBalance = 1_000), Account(id = 2, name = "Cash", initialBalance = 100), Account(id = 3, name = "Other", initialBalance = 5))
        val rows = listOf(tx(1, TransactionType.TRANSFER, 400, start).copy(toAccountId = 2))
        assertEquals(listOf(600L, 500L, 5L), accounts.map { FinanceMath.accountBalance(it, rows) })
        assertEquals(1_105L, FinanceMath.globalBalance(accounts, rows))
        assertEquals(20_000L, allowance(rows, start))
        val stats = FinanceMath.spendingStatistics(rows, emptyList(), start, start)
        assertEquals(listOf(0L, 0L, 0L), listOf(stats.income, stats.expenses, stats.net))
        FinanceMath.validateTransaction(rows[0], accounts, emptyList())
        listOf(rows[0].copy(toAccountId = 1), rows[0].copy(toAccountId = null), rows[0].copy(toAccountId = 9), rows[0].copy(type = TransactionType.EXPENSE)).forEach {
            assertThrows(IllegalArgumentException::class.java) { FinanceMath.validateTransaction(it, accounts, emptyList()) }
        }
    }

    @Test fun exemptExpenseLowersBalanceButNotAllowance() {
        val account = Account(id = 1, name = "Bank", initialBalance = 500_000)
        val rows = listOf(tx(1, TransactionType.EXPENSE, 300_000, start).copy(countsTowardAllowance = false), tx(2, TransactionType.EXPENSE, 5_000, start))
        assertEquals(195_000L, FinanceMath.accountBalance(account, rows))
        assertEquals(15_000L, allowance(rows, start))
        val totals = FinanceMath.totals(listOf(account), rows, settings, targets, start)
        assertEquals(listOf(5_000L, 300_000L, 15_000L), listOf(totals.todayExpenses, totals.todayExempt, totals.todayDifference))
        val stats = FinanceMath.spendingStatistics(rows, emptyList(), start, start)
        assertEquals(305_000L, stats.expenses)
        assertEquals(300_000L, stats.exempt)
        assertEquals(mapOf(start.toEpochDay() to 5_000L), stats.dailyExpenses)
    }
}
