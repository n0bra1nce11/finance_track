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
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.myfinancetracker.data.model.TransferEntity
import com.example.myfinancetracker.ui.components.ConfirmDialog
import com.example.myfinancetracker.ui.components.DateField
import com.example.myfinancetracker.util.CurrencyFormat
import com.example.myfinancetracker.util.DateUtil

@Composable
fun TransferScreen(id: Long, viewModel: TransferViewModel, onBack: () -> Unit) {
    val accounts by viewModel.accounts.collectAsState()
    val transfers by viewModel.transfers.collectAsState()
    val error by viewModel.error.collectAsState()
    val saving by viewModel.saving.collectAsState()
    val existing = transfers?.firstOrNull { it.id == id }
    var editing by remember(id) { mutableStateOf(id <= 0) }
    var fromId by remember(id) { mutableStateOf<Long?>(null) }
    var toId by remember(id) { mutableStateOf<Long?>(null) }
    var amount by remember(id) { mutableStateOf("") }
    var date by remember(id) { mutableStateOf(DateUtil.now()) }
    var note by remember(id) { mutableStateOf("") }
    var loaded by remember(id) { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(existing, accounts) {
        if (!loaded && existing != null) {
            fromId = existing.fromAccountId
            toId = existing.toAccountId
            amount = CurrencyFormat.toInputText(existing.amount)
            date = existing.date
            note = existing.note.orEmpty()
            loaded = true
        } else if (id <= 0 && !loaded && accounts.isNotEmpty()) {
            fromId = accounts.firstOrNull { !it.archived }?.id
            loaded = true
        }
    }

    Scaffold(topBar = { TopAppBar(title = { Text(if (id <= 0) "Self bank transfer" else "Transfer details") }, navigationIcon = {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
    }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (id > 0 && existing == null) {
                Text(if (transfers == null) "Loading transfer…" else "Transfer unavailable", style = MaterialTheme.typography.titleMedium)
            } else if (!editing && existing != null) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Self bank transfer", style = MaterialTheme.typography.titleMedium)
                        Text(CurrencyFormat.format(existing.amount), style = MaterialTheme.typography.headlineMedium)
                        Text("${accounts.firstOrNull { it.id == existing.fromAccountId }?.name ?: "Unknown account"} → ${accounts.firstOrNull { it.id == existing.toAccountId }?.name ?: "Unknown account"}")
                        Text(DateUtil.formatDate(existing.date))
                        existing.note?.takeIf { it.isNotBlank() }?.let { Text(it) }
                        Text("Moves money between your accounts. It does not count as income or expense.", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Button(onClick = { editing = true }, modifier = Modifier.fillMaxWidth()) { Text("Edit transfer") }
                OutlinedButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) { Text("Delete transfer") }
            } else {
                Text("Move money between your own accounts without adding income or expense.", style = MaterialTheme.typography.bodyMedium)
                TransferAccountPicker("From account", accounts.filter { !it.archived || it.id == existing?.fromAccountId }, fromId) { fromId = it; localError = null }
                TransferAccountPicker("To account", accounts.filter { !it.archived || it.id == existing?.toAccountId }, toId) { toId = it; localError = null }
                OutlinedTextField(value = amount, onValueChange = { if (it.matches(Regex("^\\d{0,10}(\\.\\d{0,2})?$"))) amount = it }, label = { Text("Amount") }, modifier = Modifier.fillMaxWidth())
                DateField("Date", date, { date = it })
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note (optional)") }, modifier = Modifier.fillMaxWidth())
                (localError ?: error)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(enabled = !saving, onClick = {
                    viewModel.clearError()
                    val value = amount.toDoubleOrNull()
                    localError = when {
                        fromId == null || toId == null -> "Choose both accounts"
                        fromId == toId -> "Choose two different accounts"
                        value == null || !value.isFinite() || value <= 0.0 -> "Enter an amount greater than zero"
                        else -> null
                    }
                    if (localError == null) viewModel.save((existing ?: TransferEntity(fromAccountId = fromId!!, toAccountId = toId!!, amount = value!!, date = date)).copy(fromAccountId = fromId!!, toAccountId = toId!!, amount = value!!, date = date, note = note.ifBlank { null }), onBack)
                }, modifier = Modifier.fillMaxWidth()) { Text(if (saving) "Saving…" else "Save transfer") }
            }
        }
    }
    if (confirmDelete && existing != null) ConfirmDialog("Delete transfer?", "This removes the transfer from both account balances.", onConfirm = {
        confirmDelete = false
        viewModel.delete(existing, onBack)
    }, onDismiss = { confirmDelete = false })
}

@Composable
private fun TransferAccountPicker(label: String, accounts: List<AccountEntity>, selectedId: Long?, onSelected: (Long) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        TextField(readOnly = true, value = accounts.firstOrNull { it.id == selectedId }?.name ?: "Select account", onValueChange = {}, label = { Text(label) }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) }, modifier = Modifier.menuAnchor().fillMaxWidth())
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            accounts.forEach { account -> DropdownMenuItem(text = { Text(account.name + if (account.archived) " (archived)" else "") }, onClick = { onSelected(account.id); expanded = false }) }
        }
    }
}
