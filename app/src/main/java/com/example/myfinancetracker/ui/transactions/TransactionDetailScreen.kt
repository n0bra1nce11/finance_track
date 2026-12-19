@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.myfinancetracker.ui.transactions

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import com.example.myfinancetracker.data.model.TransactionEntity
import com.example.myfinancetracker.data.model.TransactionSource
import com.example.myfinancetracker.data.model.TransactionType
import com.example.myfinancetracker.ui.components.ConfirmDialog
import com.example.myfinancetracker.ui.components.accountNameFor
import com.example.myfinancetracker.util.CurrencyFormat
import com.example.myfinancetracker.util.DateUtil
import com.example.myfinancetracker.util.LoanCategories

@Composable
fun TransactionDetailScreen(
    transactionId: Long,
    viewModel: TransactionViewModel,
    onEdit: (Long) -> Unit,
    onDeleted: () -> Unit,
    onBack: () -> Unit
) {
    var transaction by remember { mutableStateOf<TransactionEntity?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val accounts by viewModel.accounts.collectAsState()

    LaunchedEffect(transactionId) {
        transaction = viewModel.loadTransaction(transactionId)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Transaction") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") } },
                actions = {
                    IconButton(onClick = { onEdit(transactionId) }) { Icon(Icons.Filled.Edit, contentDescription = "Edit") }
                    IconButton(onClick = { showDeleteConfirm = true }) { Icon(Icons.Filled.Delete, contentDescription = "Delete") }
                }
            )
        }
    ) { padding ->
        val tx = transaction
        if (tx == null) {
            Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) { Text("Loading…") }
        } else {
            Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            CurrencyFormat.formatSigned(tx.amount, tx.type == TransactionType.INCOME),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(DateUtil.formatDateTime(tx.date), style = MaterialTheme.typography.bodyMedium)
                        HorizontalDivider(Modifier.padding(vertical = 12.dp))
                        DetailRow("Account", accountNameFor(accounts, tx.accountId))
                        DetailRow("Type", if (tx.type == TransactionType.INCOME) "Income" else "Expense")
                        tx.category?.let { DetailRow("Category", it) }
                        tx.counterparty?.let {
                            DetailRow(if (LoanCategories.isLoanCategory(tx.category)) "Person" else "Counterparty", it)
                        }
                        if (LoanCategories.isLoanCategory(tx.category)) {
                            DetailRow("Loan status", if (tx.isSettled) "Settled" else "Outstanding")
                        }
                        tx.referenceId?.let { DetailRow("Reference", it) }
                        tx.smsSender?.let { DetailRow("SMS sender", it) }
                        tx.note?.let { DetailRow("Note", it) }
                        DetailRow("Source", sourceLabel(tx.source))
                        tx.originalMessage?.let {
                            HorizontalDivider(Modifier.padding(vertical = 12.dp))
                            Text("Original message (kept at your request)", style = MaterialTheme.typography.titleMedium)
                            Text(it, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        ConfirmDialog(
            title = "Delete this transaction?",
            message = "This cannot be undone.",
            onConfirm = {
                transaction?.let { viewModel.deleteTransaction(it, onDeleted) }
                showDeleteConfirm = false
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column(Modifier.padding(vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

private fun sourceLabel(source: TransactionSource): String = when (source) {
    TransactionSource.MANUAL -> "Entered manually"
    TransactionSource.SMS_AUTO -> "Added automatically from a bank SMS (high confidence match)"
    TransactionSource.SMS_REVIEWED -> "Added from a bank SMS after your review"
}
