package com.example.dailycalculator.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dailycalculator.data.local.entity.*
import com.example.dailycalculator.data.repository.FinanceSnapshot
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Side margin shared by every screen, so text lines up from top to bottom. */
val Gutter = 20.dp

fun number(value: Long): String = NumberFormat.getIntegerInstance(Locale.getDefault()).format(value).replace('\u202F', '\u00A0').replace('-', '−')
fun money(value: Long, currency: String): String = "${number(value)}\u00A0${if (currency == "MGA") "Ar" else currency}"

fun dayName(date: LocalDate, today: LocalDate = LocalDate.now()): String = when (date) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    // The interface is in English, so dates are too, whatever the phone language.
    else -> date.format(DateTimeFormatter.ofPattern(if (date.year == today.year) "EEE d MMM" else "d MMM yyyy", Locale.ENGLISH))
}
fun count(value: Int, noun: String) = "$value $noun${if (value == 1) "" else "s"}"

@Composable
fun Figure(text: String, size: TextUnit, modifier: Modifier = Modifier, color: Color = LocalContentColor.current) =
    Text(text, modifier, style = figureStyle.merge(TextStyle(fontSize = size, lineHeight = size * 1.05f)), color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)

@Composable
fun Page(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = Gutter)) {
        PageTitle(title)
        content()
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
fun PageTitle(text: String) = Text(text, Modifier.padding(top = 20.dp, bottom = 16.dp).semantics { heading() }, style = MaterialTheme.typography.headlineLarge)

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.padding(top = 28.dp, bottom = 8.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge)

@Composable
fun Hint(text: String, modifier: Modifier = Modifier) = Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
fun GlyphBadge(icon: ImageVector) = Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), Alignment.Center) {
    Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurface)
}

fun categoryIcon(category: Category?, type: TransactionType): ImageVector = when (category?.icon) {
    "restaurant" -> Icons.Default.Restaurant
    "directions_car" -> Icons.Default.DirectionsCar
    "home" -> Icons.Default.Home
    "shopping_bag" -> Icons.Default.ShoppingBag
    "medical_services" -> Icons.Default.MedicalServices
    "movie" -> Icons.Default.Movie
    "school" -> Icons.Default.School
    "receipt" -> Icons.Default.Receipt
    "payments" -> Icons.Default.Payments
    "work" -> Icons.Default.Work
    "store" -> Icons.Default.Store
    "card_giftcard" -> Icons.Default.CardGiftcard
    else -> when (type) { TransactionType.INCOME -> Icons.Default.SouthWest; TransactionType.EXPENSE -> Icons.Default.NorthEast; TransactionType.TRANSFER -> Icons.Default.SwapHoriz }
}

@Composable
fun TransactionRow(tx: FinancialTransaction, state: FinanceSnapshot, showDate: Boolean, onClick: () -> Unit) {
    val category = state.categories.firstOrNull { it.id == tx.categoryId }
    fun account(id: Long?) = state.accounts.firstOrNull { it.id == id }?.name ?: "Deleted account"
    val title = tx.description.ifBlank { category?.name ?: when (tx.type) { TransactionType.INCOME -> "Income"; TransactionType.EXPENSE -> "Expense"; TransactionType.TRANSFER -> "Transfer" } }
    val detail = buildList {
        add(if (tx.type == TransactionType.TRANSFER) "${account(tx.accountId)} to ${account(tx.toAccountId)}" else account(tx.accountId))
        if (showDate) add(dayName(LocalDate.ofEpochDay(tx.transactionDate)).let { if (it == "Today" || it == "Yesterday") it.lowercase() else it })
        if (tx.type == TransactionType.EXPENSE && !tx.countsTowardAllowance) add("not in allowance")
    }.joinToString(", ")
    val sign = when (tx.type) { TransactionType.INCOME -> "+"; TransactionType.EXPENSE -> "−"; TransactionType.TRANSFER -> "" }
    Row(Modifier.fillMaxWidth().clickable(onClickLabel = "Edit", onClick = onClick).padding(horizontal = Gutter, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        GlyphBadge(categoryIcon(category, tx.type))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Hint(detail)
        }
        Figure(sign + money(tx.amount, state.settings.currency), 22.sp, color = when (tx.type) {
            TransactionType.INCOME -> balanceColors.income; TransactionType.EXPENSE -> MaterialTheme.colorScheme.onSurface; TransactionType.TRANSFER -> MaterialTheme.colorScheme.onSurfaceVariant })
    }
}

@Composable
fun ConfirmDelete(title: String, text: String, dismiss: () -> Unit, delete: () -> Unit) = AlertDialog(dismiss, title = { Text(title) }, text = { Text(text) },
    confirmButton = { TextButton({ dismiss(); delete() }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
    dismissButton = { TextButton(dismiss) { Text("Cancel") } })

@Composable
fun <T> ChoiceRow(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.labelLarge) {
    SingleChoiceSegmentedButtonRow(modifier) {
        options.forEachIndexed { index, (value, label) ->
            SegmentedButton(selected == value, { onSelect(value) }, SegmentedButtonDefaults.itemShape(index, options.size), icon = {}) { Text(label, maxLines = 1, style = style) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateChooser(date: LocalDate, dismiss: () -> Unit, choose: (LocalDate) -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = date.toEpochDay() * 86_400_000L)
    DatePickerDialog(onDismissRequest = dismiss, confirmButton = { TextButton(onClick = { state.selectedDateMillis?.let { choose(LocalDate.ofEpochDay(Math.floorDiv(it, 86_400_000L))) } ?: dismiss() }) { Text("Choose") } },
        dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } }) { DatePicker(state) }
}
