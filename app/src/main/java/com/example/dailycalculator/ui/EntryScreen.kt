package com.example.dailycalculator.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dailycalculator.data.local.entity.*
import com.example.dailycalculator.data.repository.FinanceSnapshot
import com.example.dailycalculator.domain.AmountExpression
import com.example.dailycalculator.domain.FinanceMath
import java.time.LocalDate

private const val BACKSPACE = "Backspace"
private val keypad = listOf(
    listOf("C", "(", ")", "÷"), listOf("7", "8", "9", "×"), listOf("4", "5", "6", "-"),
    listOf("1", "2", "3", "+"), listOf("0", "000", BACKSPACE, "=")
)
private fun evaluate(expression: String) = runCatching { AmountExpression.evaluate(expression) }.getOrNull()
private fun readable(expression: String) = Regex("\\d+").replace(expression) { it.value.toLongOrNull()?.let(::number) ?: it.value }.replace('-', '−')

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EntryScreen(state: FinanceSnapshot, original: FinancialTransaction?, onClose: () -> Unit, onSave: (FinancialTransaction) -> Unit, onDelete: (Long) -> Unit) {
    var type by rememberSaveable { mutableStateOf(original?.type ?: TransactionType.EXPENSE) }
    var expression by rememberSaveable { mutableStateOf(original?.amount?.toString().orEmpty()) }
    var description by rememberSaveable { mutableStateOf(original?.description.orEmpty()) }
    var accountId by rememberSaveable { mutableStateOf(original?.accountId ?: state.accounts.firstOrNull()?.id) }
    var categoryId by rememberSaveable { mutableStateOf(original?.categoryId) }
    var day by rememberSaveable { mutableStateOf(original?.transactionDate ?: LocalDate.now().toEpochDay()) }
    var showDate by remember { mutableStateOf(false) }; var accountMenu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }; var finished by remember { mutableStateOf(false) }
    val amount = remember(expression) { evaluate(expression) }
    val income = type == TransactionType.INCOME
    val typing = WindowInsets.isImeVisible
    // Most used first, so the usual choice is on screen without scrolling.
    val categories = remember(type, state.categories, state.transactions) {
        val uses = state.transactions.groupingBy { it.categoryId }.eachCount()
        state.categories.filter { it.type == type }.sortedByDescending { uses[it.id] ?: 0 }
    }

    val form: @Composable ColumnScope.() -> Unit = {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClose) { Icon(Icons.Default.Close, "Close") }
            ChoiceRow(listOf(TransactionType.EXPENSE to "Expense", TransactionType.INCOME to "Income"), type, { if (it != type) { type = it; categoryId = null } }, Modifier.weight(1f).padding(horizontal = 8.dp))
            if (original != null) IconButton({ confirmDelete = true }) { Icon(Icons.Default.Delete, "Delete transaction") } else Spacer(Modifier.width(48.dp))
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            AmountDisplay(expression, amount, state.settings.currency)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Gutter), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                categories.forEach { category ->
                    FilterChip(categoryId == category.id, { categoryId = if (categoryId == category.id) null else category.id }, { Text(category.name) },
                        leadingIcon = { Icon(categoryIcon(category, type), null, Modifier.size(18.dp)) })
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) {
                    OutlinedButton({ accountMenu = true }, Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 12.dp)) {
                        Text(state.accounts.firstOrNull { it.id == accountId }?.name ?: "Choose account", Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis); Icon(Icons.Default.ArrowDropDown, null)
                    }
                    DropdownMenu(accountMenu, { accountMenu = false }) { state.accounts.forEach { account -> DropdownMenuItem({ Text(account.name) }, { accountId = account.id; accountMenu = false }) } }
                }
                OutlinedButton({ showDate = true }, Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 12.dp)) {
                    Text(dayName(LocalDate.ofEpochDay(day)), Modifier.weight(1f), maxLines = 1); Icon(Icons.Default.CalendarToday, null, Modifier.size(18.dp))
                }
            }
            OutlinedTextField(description, { description = it }, Modifier.fillMaxWidth().padding(horizontal = Gutter), placeholder = { Text("Add a note") }, singleLine = true)
            Spacer(Modifier.height(8.dp))
        }
    }
    val controls: @Composable (Dp) -> Unit = { keyHeight ->
        if (!typing) Keypad(keyHeight) { key ->
            expression = when (key) {
                "C" -> ""
                BACKSPACE -> expression.dropLast(1)
                "=" -> amount?.toString() ?: expression
                else -> if (expression.length < 60) expression + key else expression
            }
        }
        Button(
            onClick = {
                val account = accountId
                if (!finished && amount != null && account != null) {
                    finished = true
                    onSave(FinancialTransaction(id = original?.id ?: 0, accountId = account, categoryId = categoryId, type = type, amount = amount, description = description.trim(),
                        transactionDate = day, createdAt = original?.createdAt ?: System.currentTimeMillis()))
                }
            },
            enabled = state.accounts.any { it.id == accountId } && (amount ?: 0L) in 1..FinanceMath.MAX_AMOUNT,
            modifier = Modifier.fillMaxWidth().padding(start = Gutter, end = Gutter, top = 8.dp, bottom = 12.dp).height(54.dp)
        ) { Text(if (original != null) "Save changes" else if (income) "Save income" else "Save expense", style = MaterialTheme.typography.titleMedium) }
    }
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        if (maxWidth > maxHeight && maxHeight < 480.dp) Row {
            Column(Modifier.weight(1f).fillMaxHeight(), content = form)
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Bottom) { controls(38.dp) }
        } else Column {
            form()
            controls(50.dp)
        }
    }
    if (showDate) DateChooser(LocalDate.ofEpochDay(day), { showDate = false }) { day = it.toEpochDay(); showDate = false }
    if (confirmDelete && original != null) AlertDialog({ confirmDelete = false }, title = { Text("Delete this transaction?") }, text = { Text("Your balance and allowance will be recalculated without it.") },
        confirmButton = { TextButton({ confirmDelete = false; if (!finished) { finished = true; onDelete(original.id) } }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton({ confirmDelete = false }) { Text("Cancel") } })
}

@Composable
private fun AmountDisplay(expression: String, amount: Long?, currency: String) {
    val calculating = expression.any { !it.isDigit() }
    val shown = readable(expression).ifEmpty { "0" }
    val problem = when {
        expression.isEmpty() -> null
        amount == null -> if (calculating) "Finish the calculation" else "Amount is too large"
        amount > FinanceMath.MAX_AMOUNT -> "Amount is too large"
        amount <= 0 -> "Amount must be more than zero"
        else -> null
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 12.dp), horizontalAlignment = Alignment.End) {
        Figure(if (calculating) shown else "$shown\u00A0${if (currency == "MGA") "Ar" else currency}", if (shown.length > 20) 32.sp else if (shown.length > 11) 46.sp else 68.sp,
            color = if (expression.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
        Text(problem ?: if (calculating && amount != null) "= ${money(amount, currency)}" else "", style = MaterialTheme.typography.titleMedium,
            color = if (problem != null && !(calculating && amount == null)) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Keypad(keyHeight: Dp, press: (String) -> Unit) {
    Column(Modifier.padding(horizontal = Gutter), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        keypad.forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { row.forEachIndexed { column, key ->
            val scheme = MaterialTheme.colorScheme
            val operator = column == 3
            val digit = key.all(Char::isDigit)
            val label = when (key) { "C" -> "Clear"; "÷" -> "Divide"; "×" -> "Multiply"; "-" -> "Minus"; "+" -> "Plus"; "=" -> "Equals"; else -> key }
            Surface({ press(key) }, Modifier.weight(1f).height(keyHeight).semantics { contentDescription = label }, shape = MaterialTheme.shapes.medium,
                color = if (operator) scheme.secondaryContainer else if (digit) scheme.surfaceContainer else scheme.surfaceVariant,
                contentColor = if (operator) scheme.onSecondaryContainer else scheme.onSurface) {
                Box(contentAlignment = Alignment.Center) {
                    if (key == BACKSPACE) Icon(Icons.AutoMirrored.Filled.Backspace, null, Modifier.size(22.dp)) else Figure(if (key == "-") "−" else key, 28.sp)
                }
            }
        } } }
    }
}
