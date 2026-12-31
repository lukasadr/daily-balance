package com.example.dailycalculator.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dailycalculator.data.repository.FinanceSnapshot
import com.example.dailycalculator.domain.FinanceMath
import java.time.LocalDate

private data class DaySpending(val date: LocalDate, val spent: Long, val target: Long)

@Composable
fun StatsScreen(state: FinanceSnapshot) = Page("Stats") {
    val today = LocalDate.now()
    val currency = state.settings.currency
    var period by rememberSaveable { mutableStateOf("Month") }
    ChoiceRow(listOf("Week" to "This week", "Month" to "This month", "All" to "All time"), period, { period = it }, Modifier.fillMaxWidth())
    val start = when (period) {
        "Week" -> today.minusDays(today.dayOfWeek.value - 1L)
        "Month" -> today.withDayOfMonth(1)
        else -> LocalDate.ofEpochDay(minOf(state.transactions.minOfOrNull { it.transactionDate } ?: today.toEpochDay(), today.toEpochDay()))
    }
    val stats = remember(state, start, today) { FinanceMath.spendingStatistics(state.transactions, state.categories, start, today) }
    Row(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f)) { Hint("Spent"); Figure(money(stats.expenses, currency), 38.sp) }
        Column(Modifier.weight(1f)) { Hint("Received"); Figure(money(stats.income, currency), 38.sp) }
    }
    Text(if (stats.net >= 0) "You kept ${money(stats.net, currency)}" else "You spent ${money(-stats.net, currency)} more than you received", Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyLarge)

    SectionTitle("Day by day")
    val from = if (period == "All") maxOf(start, today.minusDays(29)) else start
    val days = remember(stats, from, today, state.targets, state.settings) {
        (from.toEpochDay()..today.toEpochDay()).map { day -> DaySpending(LocalDate.ofEpochDay(day), stats.dailyExpenses[day] ?: 0L, FinanceMath.targetOn(LocalDate.ofEpochDay(day), state.settings, state.targets)) }
    }
    SpendingChart(days, currency)
    if (stats.exempt > 0) Hint("Leaves out ${money(stats.exempt, currency)} that doesn’t count towards your allowance.", Modifier.padding(top = 8.dp))

    SectionTitle("Where it went")
    if (stats.categories.isEmpty()) Hint("Nothing spent in this period.")
    val largest = stats.categories.firstOrNull()?.amount ?: 1L
    stats.categories.forEach { row ->
        Column(Modifier.padding(vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Text(row.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium); Figure(money(row.amount, currency), 22.sp) }
            Box(Modifier.padding(top = 6.dp).fillMaxWidth((row.amount.toDouble() / largest).toFloat().coerceIn(.01f, 1f)).height(8.dp).clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)).background(balanceColors.spending))
        }
    }
}

/** Daily spending against each day's target. Tap a day to read it. */
@Composable
private fun SpendingChart(days: List<DaySpending>, currency: String) {
    val colors = balanceColors
    val scheme = MaterialTheme.colorScheme
    var picked by remember(days) { mutableIntStateOf(days.lastIndex) }
    val day = days[picked.coerceIn(days.indices)]
    val hasTarget = days.any { it.target > 0 }
    Text("${dayName(day.date)}: ${money(day.spent, currency)}" + if (day.target > 0) " of ${money(day.target, currency)}" else "", style = MaterialTheme.typography.titleMedium)
    val description = "Spending for ${count(days.size, "day")}, over the daily amount on ${days.count { it.target > 0 && it.spent > it.target }}"
    Canvas(Modifier.fillMaxWidth().height(150.dp).padding(top = 12.dp).semantics { contentDescription = description }
        .pointerInput(days) { detectTapGestures { picked = (it.x / size.width * days.size).toInt().coerceIn(days.indices) } }) {
        val top = maxOf(days.maxOf { it.spent }, days.maxOf { it.target }, 1L).toFloat()
        val slot = size.width / days.size; val gap = 2.dp.toPx(); val width = minOf(slot - gap, 24.dp.toPx())
        val base = size.height - 1.dp.toPx(); val usable = base - 4.dp.toPx()
        drawRect(scheme.surfaceVariant, Offset(slot * picked, 0f), androidx.compose.ui.geometry.Size(slot, base))
        days.forEachIndexed { index, value ->
            val height = usable * (value.spent / top)
            if (value.spent > 0) column(if (value.target > 0 && value.spent > value.target) colors.overspending else colors.spending, slot * index + (slot - width) / 2, base - height.coerceAtLeast(2.dp.toPx()), width, height.coerceAtLeast(2.dp.toPx()), up = true)
        }
        if (hasTarget) days.forEachIndexed { index, value -> if (value.target > 0) {
            val y = base - usable * (value.target / top)
            drawLine(scheme.onSurface, Offset(slot * index, y), Offset(slot * (index + 1), y), 1.5.dp.toPx())
        } }
        drawLine(scheme.outlineVariant, Offset(0f, base), Offset(size.width, base), 1.dp.toPx())
    }
    if (days.size > 1) Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) { Hint(dayName(days.first().date)); Hint("Today") }
    if (hasTarget) Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Legend(colors.spending, "Within"); Legend(colors.overspending, "Over"); Legend(scheme.onSurface, "Daily amount", 2)
    }
}

@Composable
private fun Legend(color: androidx.compose.ui.graphics.Color, label: String, height: Int = 12) = Row(verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(12.dp, height.dp).background(color)); Spacer(Modifier.width(6.dp)); Hint(label)
}
