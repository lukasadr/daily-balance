package com.example.dailycalculator.domain

import com.example.dailycalculator.data.local.entity.*
import java.math.MathContext
import java.math.RoundingMode
import java.time.LocalDate

data class AccountBalance(val account: Account, val balance: Long)
data class DashboardTotals(
    val balances: List<AccountBalance>, val globalBalance: Long,
    val todayIncome: Long, val todayExpenses: Long, val todayTarget: Long,
    val allowance: Long, val todayDifference: Long
)
data class CategorySpending(val name: String, val amount: Long)
data class SpendingStatistics(val income: Long, val expenses: Long, val categories: List<CategorySpending>, val dailyExpenses: Map<Long, Long>, val net: Long)

object FinanceMath {
    /** Upper bound for any single entered amount, keeping sums far away from Long overflow. */
    const val MAX_AMOUNT = 1_000_000_000_000L

    fun isAllowedAmount(amount: Long): Boolean = amount in -MAX_AMOUNT..MAX_AMOUNT

    fun requireAllowedAmount(amount: Long) = require(isAllowedAmount(amount)) { "Amount is too large" }

    fun validateTransaction(transaction: FinancialTransaction, accounts: List<Account>, categories: List<Category>) {
        require(transaction.amount > 0) { "Amount must be greater than zero" }
        requireAllowedAmount(transaction.amount)
        require(accounts.any { it.id == transaction.accountId }) { "Choose an existing account" }
        if (transaction.categoryId != null) require(categories.any { it.id == transaction.categoryId && it.type == transaction.type }) {
            "Choose a category for this transaction type"
        }
    }

    fun accountBalance(account: Account, transactions: Iterable<FinancialTransaction>): Long =
        transactions.asSequence().filter { it.accountId == account.id }.fold(account.initialBalance) { total, tx ->
            when (tx.type) {
                TransactionType.INCOME -> Math.addExact(total, tx.amount)
                TransactionType.EXPENSE -> Math.subtractExact(total, tx.amount)
            }
        }

    fun globalBalance(accounts: Iterable<Account>, transactions: Iterable<FinancialTransaction>): Long {
        val txs = transactions.toList()
        return accounts.fold(0L) { total, account -> Math.addExact(total, accountBalance(account, txs)) }
    }

    /** Initial allowance is the balance before the first configured day is credited. */
    fun allowanceThrough(
        settings: SpendingSettings,
        targets: List<DailyTarget>,
        expenses: Iterable<FinancialTransaction>,
        through: LocalDate
    ): Long {
        val start = LocalDate.ofEpochDay(settings.allowanceStartDate)
        if (through.isBefore(start)) return settings.initialAllowance
        val sorted = targets.filter { !LocalDate.ofEpochDay(it.effectiveDate).isAfter(through) }.sortedBy { it.effectiveDate }
        var activeTarget = sorted.lastOrNull { it.effectiveDate <= settings.allowanceStartDate }?.amount ?: 0L
        var cursor = settings.allowanceStartDate
        var total = settings.initialAllowance
        sorted.filter { it.effectiveDate > settings.allowanceStartDate }.forEach { target ->
            if (target.effectiveDate > cursor) {
                total = Math.addExact(total, Math.multiplyExact(activeTarget, target.effectiveDate - cursor))
                cursor = target.effectiveDate
            }
            activeTarget = target.amount
        }
        val endExclusive = through.toEpochDay() + 1
        total = Math.addExact(total, Math.multiplyExact(activeTarget, endExclusive - cursor))
        val spent = expenses.asSequence()
            .filter { it.type == TransactionType.EXPENSE && it.transactionDate in settings.allowanceStartDate..through.toEpochDay() }
            .fold(0L) { sum, tx -> Math.addExact(sum, tx.amount) }
        return Math.subtractExact(total, spent)
    }

    fun targetOn(date: LocalDate, settings: SpendingSettings, targets: List<DailyTarget>): Long {
        if (date.toEpochDay() < settings.allowanceStartDate) return 0
        return targets.filter { it.effectiveDate <= date.toEpochDay() }.maxByOrNull { it.effectiveDate }?.amount ?: 0
    }

    fun total(transactions: Iterable<FinancialTransaction>, type: TransactionType): Long =
        transactions.asSequence().filter { it.type == type }.fold(0L) { sum, tx -> Math.addExact(sum, tx.amount) }

    fun spendingStatistics(
        transactions: List<FinancialTransaction>, categories: List<Category>, from: LocalDate, through: LocalDate
    ): SpendingStatistics {
        val inRange = transactions.filter { it.transactionDate in from.toEpochDay()..through.toEpochDay() }
        val expenses = inRange.filter { it.type == TransactionType.EXPENSE }
        val categoryNames = categories.associate { it.id to it.name }
        val categoryTotals = linkedMapOf<String, Long>()
        expenses.forEach { tx ->
            val name = categoryNames[tx.categoryId] ?: "Uncategorized"
            categoryTotals[name] = Math.addExact(categoryTotals[name] ?: 0L, tx.amount)
        }
        val daily = linkedMapOf<Long, Long>()
        expenses.forEach { tx -> daily[tx.transactionDate] = Math.addExact(daily[tx.transactionDate] ?: 0L, tx.amount) }
        val income = total(inRange, TransactionType.INCOME)
        val expenseTotal = total(expenses, TransactionType.EXPENSE)
        return SpendingStatistics(income, expenseTotal,
            categoryTotals.map { CategorySpending(it.key, it.value) }.sortedByDescending { it.amount }, daily, Math.subtractExact(income, expenseTotal))
    }

    fun totals(
        accounts: List<Account>, transactions: List<FinancialTransaction>,
        settings: SpendingSettings, targets: List<DailyTarget>, today: LocalDate
    ): DashboardTotals {
        val todayRows = transactions.filter { it.transactionDate == today.toEpochDay() }
        val income = todayRows.filter { it.type == TransactionType.INCOME }.sumAmounts()
        val spent = todayRows.filter { it.type == TransactionType.EXPENSE }.sumAmounts()
        val target = targetOn(today, settings, targets)
        val balances = accounts.map { AccountBalance(it, accountBalance(it, transactions)) }
        return DashboardTotals(balances, balances.fold(0L) { sum, row -> Math.addExact(sum, row.balance) }, income, spent, target,
            allowanceThrough(settings, targets, transactions, today), Math.subtractExact(target, spent))
    }

    private fun Iterable<FinancialTransaction>.sumAmounts(): Long = fold(0L) { sum, tx -> Math.addExact(sum, tx.amount) }
}

object AmountExpression {
    fun evaluate(expression: String): Long {
        val parser = Parser(expression.replace("×", "*").replace("÷", "/").replace(" ", ""))
        val value = parser.expression()
        require(parser.atEnd()) { "Incomplete expression" }
        // Round once at the end, so 10/3*3 is 10. The first step absorbs the precision lost by division.
        return value.setScale(20, RoundingMode.HALF_UP).setScale(0, RoundingMode.HALF_UP).longValueExact()
    }

    private class Parser(private val text: String) {
        private var pos = 0
        fun atEnd() = pos == text.length
        fun expression(): java.math.BigDecimal {
            var value = term()
            while (pos < text.length && (text[pos] == '+' || text[pos] == '-')) {
                val op = text[pos++]
                val right = term()
                value = if (op == '+') value.add(right) else value.subtract(right)
            }
            return value
        }
        private fun term(): java.math.BigDecimal {
            var value = factor()
            while (pos < text.length && (text[pos] == '*' || text[pos] == '/')) {
                val op = text[pos++]
                val right = factor()
                value = if (op == '*') value.multiply(right) else value.divide(right, MathContext.DECIMAL128)
            }
            return value
        }
        private fun factor(): java.math.BigDecimal {
            if (pos < text.length && text[pos] == '-') { pos++; return factor().negate() }
            if (pos < text.length && text[pos] == '(') {
                pos++
                val nested = expression()
                require(pos < text.length && text[pos] == ')') { "Missing closing parenthesis" }
                pos++
                return nested
            }
            val start = pos
            while (pos < text.length && text[pos].isDigit()) pos++
            require(pos > start) { "Enter a valid amount" }
            return text.substring(start, pos).toBigDecimal()
        }
    }
}
