@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.example.myfinancetracker.ui.sms

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.myfinancetracker.data.model.ParseConfidence
import com.example.myfinancetracker.data.model.PendingTransactionEntity
import com.example.myfinancetracker.data.model.TransactionType
import com.example.myfinancetracker.ui.components.ConfirmDialog
import com.example.myfinancetracker.ui.components.EmptyState
import com.example.myfinancetracker.util.CurrencyFormat
import com.example.myfinancetracker.util.DateUtil

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmsReviewListScreen(
    viewModel: SmsReviewViewModel,
    onOpenItem: (Long) -> Unit,
    onOpenPaste: () -> Unit,
    onBack: () -> Unit
) {
    val items by viewModel.pendingItems.collectAsState()
    val selectedIds by viewModel.selectedIds.collectAsState()
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }
    val selectionMode = selectedIds.isNotEmpty()

    Scaffold(
        topBar = {
            if (selectionMode) {
                TopAppBar(
                    title = { Text("${selectedIds.size} selected") },
                    navigationIcon = {
                        IconButton(onClick = { viewModel.clearSelection() }) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel selection")
                        }
                    },
                    actions = {
                        IconButton(onClick = { viewModel.selectAll() }) {
                            Icon(Icons.Filled.SelectAll, contentDescription = "Select all")
                        }
                        IconButton(onClick = { showBulkDeleteConfirm = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Dismiss selected")
                        }
                    }
                )
            } else {
                TopAppBar(
                    title = { Text("Review queue") },
                    navigationIcon = {
                        IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") }
                    },
                    actions = {
                        IconButton(onClick = onOpenPaste) {
                            Icon(Icons.Filled.ContentPaste, contentDescription = "Paste a message")
                        }
                    }
                )
            }
        }
    ) { padding ->
        if (items.isEmpty()) {
            EmptyState(
                "Nothing to review. Messages that clearly match a known account are added automatically; " +
                    "ones that are uncertain show up here. You can also paste a message using the icon above.",
                modifier = Modifier.padding(padding)
            )
        } else {
            Column(Modifier.fillMaxSize().padding(padding)) {
                if (!selectionMode) {
                    Text(
                        "Long-press an item to select several at once and dismiss them together.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp)
                ) {
                    items(items, key = { it.id }) { pending ->
                        PendingRow(
                            pending = pending,
                            selectionMode = selectionMode,
                            isSelected = pending.id in selectedIds,
                            onClick = {
                                if (selectionMode) viewModel.toggleSelection(pending.id) else onOpenItem(pending.id)
                            },
                            onLongClick = { viewModel.toggleSelection(pending.id) }
                        )
                    }
                }
            }
        }
    }

    if (showBulkDeleteConfirm) {
        ConfirmDialog(
            title = "Dismiss ${selectedIds.size} item(s)?",
            message = "These messages will be removed from the review queue without creating any transactions. This cannot be undone.",
            confirmLabel = "Dismiss",
            onConfirm = {
                showBulkDeleteConfirm = false
                viewModel.dismissSelected {}
            },
            onDismiss = { showBulkDeleteConfirm = false }
        )
    }
}

@Composable
private fun PendingRow(
    pending: PendingTransactionEntity,
    selectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (selectionMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onClick() },
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
            Column(Modifier.padding(12.dp)) {
                val amountLabel = pending.amount?.let { CurrencyFormat.format(it) } ?: "Amount unclear"
                val typeLabel = when (pending.type) {
                    TransactionType.INCOME -> "Income"
                    TransactionType.EXPENSE -> "Expense"
                    null -> "Type unclear"
                }
                Text("$amountLabel · $typeLabel", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "From ${pending.smsSender?.ifBlank { "unknown sender" } ?: "pasted message"} · ${DateUtil.formatDate(pending.detectedAt)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(Modifier.padding(top = 6.dp)) {
                    if (pending.confidence == ParseConfidence.LOW) {
                        AssistChip(onClick = {}, label = { Text("Needs details") }, modifier = Modifier.padding(end = 6.dp))
                    }
                    if (pending.possibleDuplicateOfTransactionId != null) {
                        AssistChip(onClick = {}, label = { Text("Possible duplicate") })
                    }
                    if (pending.suggestedAccountId == null) {
                        AssistChip(onClick = {}, label = { Text("No account match") })
                    }
                }
            }
        }
    }
}
