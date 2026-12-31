package com.example.dailycalculator.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dailycalculator.data.local.entity.FinancialTransaction
import com.example.dailycalculator.data.repository.FinanceSnapshot
import com.example.dailycalculator.domain.FinanceMath
import java.time.LocalDate

private const val STRIP_DAYS = 14

@Composable
fun OverviewScreen(state: FinanceSnapshot, onTransaction: (FinancialTransaction) -> Unit, openSettings: () -> Unit, openAccounts: () -> Unit) {
    val currency = state.settings.currency
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AllowanceField(state, openSettings)
        Row(Modifier.fillMaxWidth().padding(horizontal = Gutter), verticalAlignment = Alignment.Bottom) {
            SectionTitle("In your accounts", Modifier.weight(1f))
            if (state.accounts.size > 1) Figure(money(state.totals.globalBalance, currency), 28.sp, Modifier.padding(bottom = 6.dp))
        }
        if (state.accounts.isEmpty()) Column(Modifier.padding(horizontal = Gutter)) {
            Hint("Add the cash, bank or mobile money you spend from.")
            Button(openAccounts, Modifier.padding(top = 12.dp)) { Text("Add an account") }
        }
        state.totals.balances.forEach { row ->
            Row(Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(row.account.name, Modifier.weight(1f).padding(end = 12.dp), style = MaterialTheme.typography.titleMedium)
                Figure(money(row.balance, currency), 22.sp)
            }
        }
        if (state.transactions.isNotEmpty()) {
            SectionTitle("Latest", Modifier.padding(horizontal = Gutter))
            state.transactions.take(5).forEach { tx -> TransactionRow(tx, state, showDate = true) { onTransaction(tx) } }
        }
        Spacer(Modifier.height(96.dp))
    }
}

@Composable
private fun AllowanceField(state: FinanceSnapshot, openSettings: () -> Unit) {
    val colors = balanceColors
    val currency = state.settings.currency
    val totals = state.totals
    val below = totals.allowance < 0
    val configured = state.targets.isNotEmpty() || state.settings.initialAllowance != 0L
    Surface(color = if (below) colors.fieldBelow else colors.fieldAbove, contentColor = colors.onField) {
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 24.dp, bottom = 20.dp)) {
            Column(Modifier.padding(horizontal = Gutter)) {
                Text(if (!configured) "How much can you spend a day?" else if (below) "You have overspent by" else "You can spend", style = MaterialTheme.typography.titleLarge)
                if (configured) {
                    HeroFigure(number(if (below) -totals.allowance else totals.allowance), if (currency == "MGA") "Ar" else currency, if (below) colors.figureBelow else colors.figureAbove)
                    Text(
                        if (totals.todayTarget > 0) "Spent ${money(totals.todayExpenses, currency)} of today’s ${money(totals.todayTarget, currency)}"
                        else "Spent ${money(totals.todayExpenses, currency)} today", style = MaterialTheme.typography.bodyLarge
                    )
                    if (totals.todayExempt > 0) Text("Plus ${money(totals.todayExempt, currency)} outside your allowance", style = MaterialTheme.typography.bodyLarge)
                    if (totals.todayIncome > 0) Text("Received ${money(totals.todayIncome, currency)} today", style = MaterialTheme.typography.bodyLarge)
                } else {
                    Text("Set a daily amount. What you don’t spend carries over to the next day.", Modifier.padding(top = 8.dp, bottom = 16.dp), style = MaterialTheme.typography.bodyLarge)
                    Button(openSettings, colors = ButtonDefaults.buttonColors(containerColor = colors.figureAbove, contentColor = colors.fieldAbove)) { Text("Set daily amount") }
                }
            }
            if (configured) AllowanceStrip(state)
        }
    }
}

/** Shrinks to fit, so a long amount stays on one line at any width and font scale. */
@Composable
private fun HeroFigure(amount: String, unit: String, color: Color) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val size = with(LocalDensity.current) { minOf(112.dp, (maxWidth - 40.dp) / (amount.length * 0.41f)).toSp() }
    Row(Modifier.semantics(mergeDescendants = true) {}) {
        Figure(amount, size, Modifier.alignByBaseline(), color)
        Figure(unit, minOf(size.value * .45f, 34f).sp, Modifier.alignByBaseline().padding(start = 8.dp), color)
    }
}

/** The last two weeks of allowance, rising above the line when money is left and hanging below it when overspent. */
@Composable
private fun AllowanceStrip(state: FinanceSnapshot) {
    val colors = balanceColors
    val today = LocalDate.now()
    val days = remember(state, today) {
        (STRIP_DAYS - 1 downTo 0).map { today.minusDays(it.toLong()) }.map { day ->
            if (day.toEpochDay() < state.settings.allowanceStartDate) null
            else FinanceMath.allowanceThrough(state.settings, state.targets, state.transactions, day)
        }
    }
    val belowDays = days.count { it != null && it < 0 }
    val description = "Allowance over the last ${count(days.count { it != null }, "day")}, below zero on $belowDays"
    Column(Modifier.padding(top = 20.dp)) {
        Canvas(Modifier.fillMaxWidth().height(92.dp).padding(horizontal = Gutter).semantics { contentDescription = description }) {
            val highest = (days.maxOfOrNull { it ?: 0L } ?: 0L).coerceAtLeast(0L).toFloat()
            val lowest = -(days.minOfOrNull { it ?: 0L } ?: 0L).coerceAtMost(0L).toFloat()
            val span = (highest + lowest).coerceAtLeast(1f)
            val line = 2.dp.toPx(); val gap = 3.dp.toPx(); val edge = 8.dp.toPx()
            val usable = size.height - line - 2 * gap - 2 * edge
            val zero = edge + gap + usable * (highest / span)
            val slot = size.width / STRIP_DAYS; val width = minOf(slot * .62f, 18.dp.toPx())
            days.forEachIndexed { index, value ->
                val left = slot * index + (slot - width) / 2
                val isToday = index == STRIP_DAYS - 1
                if (value == null || value == 0L) return@forEachIndexed
                val length = (usable * (kotlin.math.abs(value.toFloat()) / span)).coerceAtLeast(3.dp.toPx())
                if (value > 0) column(if (isToday) colors.stripAbove else colors.stripAbovePast, left, zero - gap - length, width, length, up = true)
                else column(if (isToday) colors.stripBelow else colors.stripBelowPast, left, zero + line + gap, width, length, up = false)
            }
            drawRect(colors.onField, Offset(0f, zero), Size(size.width, line))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = Gutter), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Two weeks ago", style = MaterialTheme.typography.labelMedium)
            Text("Today", style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** A column rounded only at the end that carries the value. */
fun DrawScope.column(color: Color, left: Float, top: Float, width: Float, height: Float, up: Boolean) {
    val round = CornerRadius(minOf(4.dp.toPx(), height, width / 2)); val flat = CornerRadius.Zero
    val rect = RoundRect(Rect(Offset(left, top), Size(width, height)), if (up) round else flat, if (up) round else flat, if (up) flat else round, if (up) flat else round)
    drawPath(androidx.compose.ui.graphics.Path().apply { addRoundRect(rect) }, color)
}
