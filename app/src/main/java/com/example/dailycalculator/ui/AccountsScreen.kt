package com.example.dailycalculator.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dailycalculator.FinanceViewModel
import com.example.dailycalculator.data.local.entity.Account
import com.example.dailycalculator.data.repository.FinanceSnapshot

private const val KEEP_ACCOUNT = "This account has transactions. Keep it to preserve their history."

@Composable
fun AccountsScreen(state: FinanceSnapshot, model: FinanceViewModel) = Page("Accounts") {
    var edit by remember { mutableStateOf<Account?>(null) }
    var open by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Account?>(null) }
    val currency = state.settings.currency
    Hint("Total")
    Figure(money(state.totals.globalBalance, currency), 52.sp)
    Spacer(Modifier.height(16.dp))
    if (state.accounts.isEmpty()) Hint("Add the cash, bank or mobile money you spend from.", Modifier.padding(bottom = 16.dp))
    state.totals.balances.forEach { row ->
        HorizontalDivider()
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(row.account.name, style = MaterialTheme.typography.titleMedium)
                Figure(money(row.balance, currency), 30.sp)
                if (row.account.description.isNotBlank()) Hint(row.account.description)
                Hint("Started with ${money(row.account.initialBalance, currency)}")
            }
            IconButton({ edit = row.account; open = true }) { Icon(Icons.Default.Edit, "Edit account") }
            IconButton({ if (state.transactions.any { it.accountId == row.account.id || it.toAccountId == row.account.id }) model.run { error(KEEP_ACCOUNT) } else deleting = row.account }) { Icon(Icons.Default.Delete, "Delete account") }
        }
    }
    if (state.accounts.isNotEmpty()) HorizontalDivider(Modifier.padding(bottom = 20.dp))
    Button({ edit = null; open = true }, Modifier.fillMaxWidth().height(50.dp)) { Text("Add account") }
    deleting?.let { account -> ConfirmDelete("Delete ${account.name}?", "Its balance will no longer be part of your total. This cannot be undone.", { deleting = null }) {
        model.run { check(model.repository.deleteAccountSafely(account.id)) { KEEP_ACCOUNT } }
    } }
    if (open) AccountDialog(edit, currency, { open = false }) { account -> model.run { model.repository.saveAccount(account) }; open = false }
}

@Composable
private fun AccountDialog(initial: Account?, currency: String, dismiss: () -> Unit, save: (Account) -> Unit) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }; var amount by remember(initial) { mutableStateOf(initial?.initialBalance?.toString().orEmpty()) }; var description by remember(initial) { mutableStateOf(initial?.description.orEmpty()) }
    AlertDialog(onDismissRequest = dismiss, title = { Text(if (initial == null) "New account" else "Edit account") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
            OutlinedTextField(amount, { amount = it.filter { ch -> ch.isDigit() } }, label = { Text("Initial balance ($currency)") }, isError = !isAllowedInput(amount.ifBlank { "0" }), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
            OutlinedTextField(description, { description = it }, label = { Text("Description (optional)") })
        } }, confirmButton = { TextButton(onClick = { if (name.isNotBlank()) amount.ifBlank { "0" }.toLongOrNull()?.let { balance -> save(Account(id = initial?.id ?: 0, name = name.trim(), initialBalance = balance, description = description.trim(), createdAt = initial?.createdAt ?: System.currentTimeMillis())) } }, enabled = name.isNotBlank() && isAllowedInput(amount.ifBlank { "0" })) { Text("Save") } }, dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } })
}
