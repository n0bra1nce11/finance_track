@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.myfinancetracker.ui.accounts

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
import com.example.myfinancetracker.util.CurrencyFormat
import kotlinx.coroutines.launch

@Composable
fun AccountsScreen(
    viewModel: AccountsViewModel,
    onAddAccount: () -> Unit,
    onEditAccount: (Long) -> Unit
) {
    val accounts by viewModel.accounts.collectAsState()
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
        if (accounts.isEmpty()) {
            EmptyState("No accounts yet.", modifier = Modifier.padding(padding))
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp)
            ) {
                items(accounts, key = { it.id }) { account ->
                    AccountRow(
                        account = account,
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
            }
        }
    }

    accountPendingDelete?.let { account ->
        ConfirmDialog(
            title = "Delete ${account.name}?",
            message = if (deleteWarningCount > 0) {
                "This account has $deleteWarningCount recorded transaction(s). Deleting the account will permanently delete those transactions too. This cannot be undone."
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
private fun AccountRow(
    account: AccountEntity,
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
                val subtitle = listOfNotNull(
                    account.bankName,
                    account.openingBalance?.let { "Opening balance ${CurrencyFormat.format(it)}" }
                ).joinToString(" · ").ifEmpty { if (isCash) "Built-in cash source" else "No bank name set" }
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (account.archived) {
                    AssistChip(onClick = {}, label = { Text("Archived") })
                }
            }
            if (!isCash) {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Account options")
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(text = { Text("Edit") }, onClick = { menuExpanded = false; onEdit() })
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
