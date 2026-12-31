package com.example.dailycalculator.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.dailycalculator.FinanceViewModel
import com.example.dailycalculator.data.BackupCodec
import com.example.dailycalculator.data.BackupData
import com.example.dailycalculator.data.local.entity.*
import com.example.dailycalculator.data.repository.FinanceSnapshot
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(state: FinanceSnapshot, model: FinanceViewModel) = Page("Settings") {
    var showTargetDate by remember { mutableStateOf(false) }; var showStartDate by remember { mutableStateOf(false) }; var showCategories by remember { mutableStateOf(false) }
    var targetDate by remember { mutableStateOf(LocalDate.now()) }
    var daily by remember(state.settings, state.targets) { mutableStateOf(state.targets.lastOrNull { it.effectiveDate <= LocalDate.now().toEpochDay() }?.amount?.toString().orEmpty()) }
    var initialAllowance by remember(state.settings) { mutableStateOf(state.settings.initialAllowance.toString()) }
    val currency = state.settings.currency
    val valid = isAllowedInput(daily) && isAllowedInput(initialAllowance)

    Text("Daily allowance", style = MaterialTheme.typography.titleLarge)
    Hint("The amount you give yourself each day. What’s left carries over.", Modifier.padding(top = 4.dp, bottom = 12.dp))
    OutlinedTextField(daily, { daily = it.filter(Char::isDigit) }, Modifier.fillMaxWidth(), label = { Text("Amount per day ($currency)") }, isError = daily.isNotEmpty() && !isAllowedInput(daily),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
    SettingRow("Applies from", dayName(targetDate)) { showTargetDate = true }
    OutlinedTextField(initialAllowance, { value -> initialAllowance = value.filterIndexed { index, ch -> ch.isDigit() || (ch == '-' && index == 0) } }, Modifier.fillMaxWidth(), label = { Text("Carried in at the start ($currency)") },
        isError = !isAllowedInput(initialAllowance), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
    SettingRow("Counting since", dayName(LocalDate.ofEpochDay(state.settings.allowanceStartDate))) { showStartDate = true }
    Button({ model.run(success = "Allowance saved") {
        model.repository.saveAllowanceConfiguration(daily.toLong(), targetDate, state.settings.copy(initialAllowance = initialAllowance.toLong()))
    } }, Modifier.fillMaxWidth().height(50.dp), enabled = valid) { Text("Save allowance") }

    SectionTitle("Appearance")
    ChoiceRow(listOf("system" to "System", "light" to "Light", "dark" to "Dark"), state.preferences.theme, { value -> model.run { model.repository.setTheme(value) } }, Modifier.fillMaxWidth())

    SectionTitle("Currency")
    ChoiceRow(listOf("MGA", "USD", "EUR").map { it to it }, currency, { value -> model.run { model.repository.saveSettings(state.settings.copy(currency = value)) } }, Modifier.fillMaxWidth())
    Hint("Changes the label only. Amounts are not converted.", Modifier.padding(top = 6.dp))

    SectionTitle("Categories")
    SettingRow("Edit categories", state.categories.size.toString()) { showCategories = true }

    SectionTitle("Backup")
    Hint("Everything stays on this phone. Save a backup file to keep a copy or move to another phone.", Modifier.padding(bottom = 12.dp))
    val context = LocalContext.current
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> if (uri != null) model.run {
        val json = BackupCodec.encode(BackupData(state.accounts, state.categories, state.transactions, state.settings, state.targets, state.preferences.theme))
        withContext(Dispatchers.IO) {
            context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) } ?: error("Could not create export")
        }
    } }
    var pendingRestore by remember { mutableStateOf<BackupData?>(null) }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) model.run {
        pendingRestore = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.use(BackupCodec::read) ?: error("Could not open the backup")
        }
    } }
    // Some file providers do not label .json files as JSON.
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton({ export.launch("daily-balance-backup.json") }, Modifier.weight(1f)) { Text("Save backup") }
        OutlinedButton({ import.launch(arrayOf("application/json", "text/*", "application/octet-stream")) }, Modifier.weight(1f)) { Text("Restore backup") }
    }
    if (showTargetDate) DateChooser(targetDate, { showTargetDate = false }) { targetDate = it; showTargetDate = false }
    if (showStartDate) DateChooser(LocalDate.ofEpochDay(state.settings.allowanceStartDate), { showStartDate = false }) { date ->
        model.run { model.repository.saveSettings(state.settings.copy(allowanceStartDate = date.toEpochDay())) }; showStartDate = false
    }
    pendingRestore?.let { backup ->
        AlertDialog(onDismissRequest = { pendingRestore = null }, title = { Text("Replace all data?") },
            text = { Text("The backup has ${count(backup.accounts.size, "account")} and ${count(backup.transactions.size, "transaction")}. " +
                "It will replace everything in the app now, including ${count(state.accounts.size, "account")} and ${count(state.transactions.size, "transaction")}. This cannot be undone.") },
            confirmButton = { TextButton(onClick = { pendingRestore = null; model.run(success = "Backup restored") { model.repository.restore(backup) } }) { Text("Replace") } },
            dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text("Cancel") } })
    }
    if (showCategories) CategoryManager(state, model) { showCategories = false }
}

fun isAllowedInput(text: String) = text.toLongOrNull()?.let(com.example.dailycalculator.domain.FinanceMath::isAllowedAmount) == true

@Composable
private fun SettingRow(label: String, value: String, onClick: () -> Unit) =
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.titleMedium); Icon(Icons.Default.ArrowDropDown, null)
    }

@Composable
private fun CategoryManager(snapshot: FinanceSnapshot, model: FinanceViewModel, dismiss: () -> Unit) {
    var type by remember { mutableStateOf(TransactionType.EXPENSE) }; var name by remember { mutableStateOf("") }
    var deleting by remember { mutableStateOf<Category?>(null) }
    AlertDialog(onDismissRequest = dismiss, title = { Text("Categories") }, text = { Column(Modifier.heightIn(max = 500.dp).verticalScroll(rememberScrollState())) {
        ChoiceRow(listOf(TransactionType.EXPENSE to "Expense", TransactionType.INCOME to "Income"), type, { type = it }, Modifier.fillMaxWidth())
        Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(name, { name = it }, Modifier.weight(1f), label = { Text("New category") }, singleLine = true)
            IconButton({ model.run { model.repository.saveCategory(Category(name = name.trim(), type = type)) }; name = "" }, enabled = name.isNotBlank()) { Icon(Icons.Default.Add, "Add category") }
        }
        snapshot.categories.filter { it.type == type }.forEach { category -> Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(categoryIcon(category, type), null, Modifier.size(20.dp)); Text(category.name, Modifier.weight(1f).padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge)
            IconButton({ deleting = category }) { Icon(Icons.Default.Delete, "Delete ${category.name}") }
        } }
    } }, confirmButton = { TextButton(dismiss) { Text("Done") } })
    deleting?.let { category ->
        val used = snapshot.transactions.count { it.categoryId == category.id }
        ConfirmDelete("Delete ${category.name}?", if (used == 0) "No transactions use it." else "${count(used, "transaction")} will stay in your history without a category.", { deleting = null }) {
            model.run { model.repository.deleteCategory(category) }
        }
    }
}
