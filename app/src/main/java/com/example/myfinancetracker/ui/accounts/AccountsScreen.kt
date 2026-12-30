@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.myfinancetracker.ui.accounts

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.myfinancetracker.data.model.AccountEntity
import com.example.myfinancetracker.data.model.AccountType
import com.example.myfinancetracker.ui.components.ConfirmDialog
import com.example.myfinancetracker.ui.components.EmptyState
import com.example.myfinancetracker.util.AccountBalance
import com.example.myfinancetracker.util.AccountTotal
import com.example.myfinancetracker.util.CurrencyFormat
import com.example.myfinancetracker.util.DateUtil
import kotlinx.coroutines.launch

@Composable
fun AccountsScreen(
    viewModel: AccountsViewModel,
    onAddAccount: () -> Unit,
    onEditAccount: (Long) -> Unit
) {
    val accounts by viewModel.accounts.collectAsState()
    val balances by viewModel.balances.collectAsState()
    val total by viewModel.total.collectAsState()
    val scope = rememberCoroutineScope()
    var accountPendingDelete by remember { mutableStateOf<AccountEntity?>(null) }
    var deleteWarningCount by remember { mutableIntStateOf(0) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Accounts") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddAccount) {
                Icon(Icons.Filled.Add, contentDescription = "Add bank account")
            }
        }
    ) { padding ->
        LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp)
            ) {
                item(key = "total") {
                    TotalCard(total, accounts.firstOrNull { !it.archived && balances[it.id]?.balance == null }?.id?.let { id -> { onEditAccount(id) } })
                }
                if (accounts.isEmpty()) item(key = "empty") { EmptyState("No accounts yet. Add a bank account to get started.") }
                item(key = "active-heading") { Text("Active accounts", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp)) }
                items(accounts.filterNot { it.archived }, key = { it.id }) { account ->
                    AccountRow(
                        account = account,
                        balance = balances[account.id],
                        onEdit = { onEditAccount(account.id) },
                        onArchiveToggle = {
                            if (account.archived) viewModel.unarchiveAccount(account)
                            else viewModel.archiveAccount(account)
                        },
                        onRequestDelete = {
                            scope.launch {
                                deleteWarningCount = viewModel.transactionCount(account.id)
                                accountPendingDelete = account
                            }
                        }
                    )
                }
                if (accounts.any { it.archived }) {
                    item(key = "archived-heading") { Text("Archived accounts", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 24.dp, bottom = 8.dp)) }
                    items(accounts.filter { it.archived }, key = { it.id }) { account ->
                        AccountRow(account, balances[account.id], { onEditAccount(account.id) },
                            { viewModel.unarchiveAccount(account) },
                            { scope.launch { deleteWarningCount = viewModel.transactionCount(account.id); accountPendingDelete = account } })
                    }
                }
            }
    }

    accountPendingDelete?.let { account ->
        ConfirmDialog(
            title = "Delete ${account.name}?",
            message = if (deleteWarningCount > 0) {
                "This account has $deleteWarningCount linked transaction(s) or transfer(s). Deleting the account will permanently delete those records too. This cannot be undone."
            } else {
                "This will permanently remove the account. This cannot be undone."
            },
            onConfirm = {
                viewModel.deleteAccountPermanently(account) {}
                accountPendingDelete = null
            },
            onDismiss = { accountPendingDelete = null }
        )
    }
}

@Composable
private fun TotalCard(total: AccountTotal, onEditMissing: (() -> Unit)?) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Text(if (total.knownTotal == null) "Total unavailable" else if (total.missingCount > 0) "Known balance total" else "Total across active accounts", style = MaterialTheme.typography.titleMedium)
            if (total.knownTotal != null) Text(CurrencyFormat.format(total.knownTotal), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 8.dp))
            Text("Active banks + Cash" + if (total.missingCount > 0) " · Incomplete" else "", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (total.missingCount > 0) {
                Text("${total.missingCount} ${if (total.missingCount == 1) "account needs" else "accounts need"} an opening balance", style = MaterialTheme.typography.bodyMedium)
                if (onEditMissing != null) TextButton(onClick = onEditMissing) { Text("Add opening balance") }
            }
        }
    }
}

@Composable
private fun AccountRow(
    account: AccountEntity,
    balance: AccountBalance?,
    onEdit: () -> Unit,
    onArchiveToggle: () -> Unit,
    onRequestDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val isCash = account.type == AccountType.CASH

    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth().padding(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(account.name, style = MaterialTheme.typography.bodyLarge)
                val subtitle = if (isCash) "Built-in cash source" else account.bankName ?: "No bank name set"
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (balance != null) BalanceText(account, balance)
                if (account.archived) {
                    AssistChip(onClick = {}, label = { Text("Archived") })
                }
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Options for ${account.name}")
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(text = { Text("Edit") }, onClick = { menuExpanded = false; onEdit() })
                    // The built-in cash account can be edited but never archived or deleted.
                    if (isCash) return@DropdownMenu
                    DropdownMenuItem(
                        text = { Text(if (account.archived) "Unarchive" else "Archive") },
                        onClick = { menuExpanded = false; onArchiveToggle() }
                    )
                    DropdownMenuItem(text = { Text("Delete") }, onClick = { menuExpanded = false; onRequestDelete() })
                }
            }
        }
    }
}

@Composable
private fun BalanceText(account: AccountEntity, balance: AccountBalance) {
    val amount = balance.balance
    val explanation = when {
        amount == null -> "Net recorded movement, including transfers. Edit the account to add an opening balance."
        account.openingBalanceDate == null -> "Calculated balance"
        else -> "Calculated balance: ${CurrencyFormat.format(account.openingBalance ?: 0.0)} on " +
            "${DateUtil.formatDate(account.openingBalanceDate)}, plus everything recorded since"
    }
    Text(
        if (amount == null) "Balance unknown" else CurrencyFormat.format(amount),
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(top = 8.dp)
    )
    if (amount == null) Text("Recorded movement: ${CurrencyFormat.format(balance.recordedNet)}", style = MaterialTheme.typography.bodyMedium)
    Text(explanation, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
