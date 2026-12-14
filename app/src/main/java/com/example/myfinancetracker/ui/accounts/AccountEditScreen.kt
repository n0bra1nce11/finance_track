package com.example.myfinancetracker.ui.accounts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.myfinancetracker.data.model.AccountEntity
import com.example.myfinancetracker.data.model.AccountType
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountEditScreen(
    accountId: Long,
    viewModel: AccountsViewModel,
    onDone: () -> Unit,
    onBack: () -> Unit
) {
    val isNew = accountId <= 0L
    var name by remember { mutableStateOf("") }
    var bankName by remember { mutableStateOf("") }
    var last4 by remember { mutableStateOf("") }
    var openingBalanceText by remember { mutableStateOf("") }
    val patterns = remember { mutableStateListOf<String>() }
    var newPattern by remember { mutableStateOf("") }
    var existingAccount by remember { mutableStateOf<AccountEntity?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(accountId) {
        if (!isNew) {
            viewModel.getAccount(accountId)?.let { acc ->
                existingAccount = acc
                name = acc.name
                bankName = acc.bankName.orEmpty()
                last4 = acc.accountLast4.orEmpty()
                openingBalanceText = acc.openingBalance?.toString().orEmpty()
            }
            patterns.addAll(viewModel.identifierPatterns(accountId))
        }
    }

    LaunchedEffect(Unit) {
        viewModel.errors.collect { message ->
            scope.launch { snackbarHostState.showSnackbar(message) }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isNew) "Add bank account" else "Edit account") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) { Snackbar(it) } }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Account name (required)") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = bankName,
                onValueChange = { bankName = it },
                label = { Text("Bank name (optional)") },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )
            OutlinedTextField(
                value = last4,
                onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) last4 = it },
                label = { Text("Last digits of account number (optional, helps SMS matching)") },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )
            OutlinedTextField(
                value = openingBalanceText,
                onValueChange = { openingBalanceText = it },
                label = { Text("Opening balance (optional — leave blank if unknown)") },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )
            Text(
                "Transactions you record are the app's ledger. The opening balance is only a starting point you provide — this app never fetches a live balance from your bank.",
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
            )

            Text("SMS senders for this account (optional)", style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
            Text(
                "Add the sender ID banks use, e.g. HDFCBK or VM-ICICIB. When a message from a matching sender arrives, it will be linked to this account.",
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium
            )
            LazyRow(modifier = Modifier.padding(top = 8.dp)) {
                items(patterns) { pattern ->
                    InputChip(
                        selected = false,
                        onClick = {},
                        label = { Text(pattern) },
                        trailingIcon = {
                            IconButton(onClick = { patterns.remove(pattern) }) {
                                Icon(Icons.Filled.Close, contentDescription = "Remove")
                            }
                        },
                        modifier = Modifier.padding(end = 4.dp)
                    )
                }
            }
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = newPattern,
                    onValueChange = { newPattern = it },
                    label = { Text("Sender ID") },
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = {
                    val trimmed = newPattern.trim()
                    if (trimmed.isNotEmpty() && !patterns.contains(trimmed)) patterns.add(trimmed)
                    newPattern = ""
                }) { Text("Add") }
            }

            Button(
                onClick = {
                    val opening = openingBalanceText.toDoubleOrNull()
                    if (isNew) {
                        viewModel.createAccount(name, bankName, last4.ifBlank { null }, opening, patterns.toList(), onDone)
                    } else {
                        existingAccount?.let { acc ->
                            val updated = acc.copy(
                                name = name,
                                bankName = bankName.ifBlank { null },
                                accountLast4 = last4.ifBlank { null },
                                openingBalance = opening,
                                openingBalanceDate = if (opening != null) System.currentTimeMillis() else null
                            )
                            viewModel.updateAccount(updated, patterns.toList(), onDone)
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp)
            ) { Text("Save") }
        }
    }
}
