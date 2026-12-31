package com.example.dailycalculator.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.unit.dp
import com.example.dailycalculator.data.local.entity.*
import com.example.dailycalculator.data.repository.FinanceSnapshot
import com.example.dailycalculator.domain.FinanceMath
import java.time.LocalDate

@Composable
fun HistoryScreen(state: FinanceSnapshot, onTransaction: (FinancialTransaction) -> Unit) {
    var account by rememberSaveable { mutableStateOf<Long?>(null) }; var category by rememberSaveable { mutableStateOf<Long?>(null) }
    var type by rememberSaveable { mutableStateOf<TransactionType?>(null) }
    var from by rememberSaveable { mutableStateOf<Long?>(null) }; var through by rememberSaveable { mutableStateOf<Long?>(null) }
    var choosing by remember { mutableStateOf<String?>(null) }
    val days = remember(state.transactions, account, category, type, from, through) {
        state.transactions.filter { (account == null || it.accountId == account || it.toAccountId == account) && (type == null || it.type == type) && (category == null || it.categoryId == category) &&
            (from == null || it.transactionDate >= from!!) && (through == null || it.transactionDate <= through!!) }.groupBy { it.transactionDate }.toList()
    }
    val filtering = account != null || category != null || type != null || from != null || through != null
    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(bottom = 96.dp)) {
        item { Box(Modifier.padding(horizontal = Gutter)) { PageTitle("History") } }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = Gutter), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (filtering) IconButton({ account = null; category = null; type = null; from = null; through = null }) { Icon(Icons.Default.FilterAltOff, "Clear filters") }
                MenuChip("Type", listOf(TransactionType.EXPENSE to "Expenses", TransactionType.INCOME to "Income", TransactionType.TRANSFER to "Transfers"), type) { type = it }
                MenuChip("Account", state.accounts.map { it.id to it.name }, account) { account = it }
                MenuChip("Category", state.categories.map { it.id to it.name }, category) { category = it }
                FilterChip(from != null, { choosing = "from" }, { Text(from?.let { "From ${dayName(LocalDate.ofEpochDay(it))}" } ?: "From") })
                FilterChip(through != null, { choosing = "through" }, { Text(through?.let { "Until ${dayName(LocalDate.ofEpochDay(it))}" } ?: "Until") })
            }
        }
        if (days.isEmpty()) item { Hint(if (filtering) "Nothing matches these filters. Clear one to see more." else "Your expenses and income will be listed here by day.", Modifier.padding(horizontal = Gutter, vertical = 24.dp)) }
        days.forEach { (day, rows) ->
            item(key = "day$day") {
                val spent = FinanceMath.total(rows, TransactionType.EXPENSE); val received = FinanceMath.total(rows, TransactionType.INCOME)
                Row(Modifier.fillMaxWidth().padding(horizontal = Gutter), verticalAlignment = Alignment.Bottom) {
                    SectionTitle(dayName(LocalDate.ofEpochDay(day)), Modifier.weight(1f))
                    Hint(if (spent > 0) "Spent ${money(spent, state.settings.currency)}" else if (received > 0) "Received ${money(received, state.settings.currency)}" else "", Modifier.padding(bottom = 9.dp))
                }
            }
            items(rows, key = { it.id }) { tx -> TransactionRow(tx, state, showDate = false) { onTransaction(tx) } }
        }
    }
    choosing?.let { edge ->
        val current = (if (edge == "from") from else through)?.let(LocalDate::ofEpochDay) ?: LocalDate.now()
        DateChooser(current, { choosing = null }) { if (edge == "from") from = it.toEpochDay() else through = it.toEpochDay(); choosing = null }
    }
}

@Composable
private fun <T> MenuChip(label: String, values: List<Pair<T, String>>, selected: T?, onSelect: (T?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        FilterChip(selected != null, { expanded = true }, { Text(values.firstOrNull { it.first == selected }?.second ?: label) }, trailingIcon = { Icon(Icons.Default.ArrowDropDown, null) })
        DropdownMenu(expanded, { expanded = false }) {
            DropdownMenuItem({ Text("All") }, { onSelect(null); expanded = false })
            values.forEach { (value, name) -> DropdownMenuItem({ Text(name) }, { onSelect(value); expanded = false }) }
        }
    }
}
