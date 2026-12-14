package com.example.myfinancetracker.ui.sms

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
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.myfinancetracker.data.model.ParseConfidence
import com.example.myfinancetracker.data.model.PendingTransactionEntity
import com.example.myfinancetracker.data.model.TransactionType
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Review queue") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") } },
                actions = {
                    IconButton(onClick = onOpenPaste) { Icon(Icons.Filled.ContentPaste, contentDescription = "Paste a message") }
                }
            )
        }
    ) { padding ->
        if (items.isEmpty()) {
            EmptyState(
                "Nothing to review. Messages that clearly match a known account are added automatically; " +
                    "ones that are uncertain show up here. You can also paste a message using the icon above.",
                modifier = Modifier.padding(padding)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp)
            ) {
                items(items, key = { it.id }) { pending ->
                    PendingRow(pending, onClick = { onOpenItem(pending.id) })
                }
            }
        }
    }
}

@Composable
private fun PendingRow(pending: PendingTransactionEntity, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    ) {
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
