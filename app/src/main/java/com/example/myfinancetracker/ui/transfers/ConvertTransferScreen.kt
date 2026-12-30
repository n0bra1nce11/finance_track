@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.myfinancetracker.ui.transfers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.myfinancetracker.data.model.AccountEntity
import com.example.myfinancetracker.data.model.TransactionEntity
import com.example.myfinancetracker.data.model.TransactionType
import com.example.myfinancetracker.ui.transactions.TransactionViewModel
import com.example.myfinancetracker.util.CurrencyFormat
import com.example.myfinancetracker.util.DateUtil

@Composable
fun ConvertTransferScreen(transactionId: Long, viewModel: TransactionViewModel, onDone: () -> Unit, onBack: () -> Unit) {
    val accounts by viewModel.accounts.collectAsState()
    val converting by viewModel.converting.collectAsState()
    var transaction by remember(transactionId) { mutableStateOf<TransactionEntity?>(null) }
    var candidates by remember(transactionId) { mutableStateOf<List<TransactionEntity>>(emptyList()) }
    var otherAccountId by remember(transactionId) { mutableStateOf<Long?>(null) }
    var counterpartId by remember(transactionId) { mutableStateOf<Long?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(transactionId) {
        transaction = viewModel.loadTransaction(transactionId)
        candidates = viewModel.transferCounterparts(transactionId)
    }
    LaunchedEffect(viewModel) { viewModel.errors.collect { error = it } }
    val tx = transaction
    val otherAccounts = accounts.filter { it.id != tx?.accountId }
    val matching = candidates.filter { it.accountId == otherAccountId }

    Scaffold(topBar = { TopAppBar(title = { Text("Make self bank transfer") }, navigationIcon = {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
    }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (tx == null) {
                Text("Loading transaction…")
            } else {
                val isExpense = tx.type == TransactionType.EXPENSE
                Text("Move ${CurrencyFormat.format(tx.amount)} between your own accounts. This replaces the ${if (isExpense) "expense" else "income"} entry, so it stops affecting income, expense and net.", style = MaterialTheme.typography.bodyLarge)
                Text("${if (isExpense) "From" else "To"}: ${accounts.firstOrNull { it.id == tx.accountId }?.name ?: "Original account"}", style = MaterialTheme.typography.titleMedium)
                OtherAccountPicker(if (isExpense) "To account" else "From account", otherAccounts, otherAccountId) {
                    otherAccountId = it
                    counterpartId = null
                    error = null
                }
                if (matching.isNotEmpty()) {
                    Text("Matching ${if (isExpense) "income" else "expense"} entries in this account", style = MaterialTheme.typography.titleMedium)
                    Text("If the other bank already added this same transfer, select that entry too. Both entries will be replaced by one transfer.", style = MaterialTheme.typography.bodyMedium)
                    matching.forEach { candidate ->
                        Row(Modifier.fillMaxWidth()) {
                            Checkbox(checked = counterpartId == candidate.id, onCheckedChange = { counterpartId = if (it) candidate.id else null })
                            Text("${CurrencyFormat.format(candidate.amount)} · ${DateUtil.formatDate(candidate.date)}${candidate.counterparty?.let { " · $it" } ?: ""}", modifier = Modifier.padding(top = 12.dp))
                        }
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(onClick = {
                    val selected = otherAccountId
                    if (selected == null) error = "Choose your other account"
                    else viewModel.convertToTransfer(transactionId, selected, counterpartId, onDone)
                }, enabled = !converting, modifier = Modifier.fillMaxWidth()) { Text(if (converting) "Saving…" else "Save as self bank transfer") }
            }
        }
    }
}

@Composable
private fun OtherAccountPicker(label: String, accounts: List<AccountEntity>, selectedId: Long?, onSelected: (Long) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        TextField(value = accounts.firstOrNull { it.id == selectedId }?.name ?: "Select account", onValueChange = {}, readOnly = true,
            label = { Text(label) }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) }, modifier = Modifier.menuAnchor().fillMaxWidth())
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            accounts.forEach { account -> DropdownMenuItem(text = { Text(account.name) }, onClick = { onSelected(account.id); expanded = false }) }
        }
    }
}
