@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.myfinancetracker.ui.lending

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.myfinancetracker.data.model.TransactionEntity
import com.example.myfinancetracker.ui.components.EmptyState
import com.example.myfinancetracker.util.CurrencyFormat
import com.example.myfinancetracker.util.DateUtil
import com.example.myfinancetracker.util.LoanCategories

@Composable
fun LendingScreen(viewModel: LendingViewModel) {
    val state by viewModel.uiState.collectAsState()

    Scaffold(topBar = { TopAppBar(title = { Text("Lending") }) }) { padding ->
        if (state.groups.isEmpty()) {
            EmptyState(
                "Nothing here yet. When you add a transaction and pick \"Lend\" or \"Borrow\" as the " +
                    "category, it'll show up here grouped by who it's with.",
                modifier = Modifier.padding(padding)
            )
        } else {
            Column(Modifier.fillMaxSize().padding(padding)) {
                Card(Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("You are owed", style = MaterialTheme.typography.bodyMedium)
                            Text(CurrencyFormat.format(state.totalOwedToYou), style = MaterialTheme.typography.titleMedium)
                        }
                        Column {
                            Text("You owe", style = MaterialTheme.typography.bodyMedium)
                            Text(CurrencyFormat.format(state.totalYouOwe), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }

                LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                    items(state.groups, key = { it.personName }) { group ->
                        PersonGroupCard(group = group, onToggleSettled = viewModel::toggleSettled)
                    }
                }
            }
        }
    }
}

@Composable
private fun PersonGroupCard(group: LoanPersonGroup, onToggleSettled: (TransactionEntity) -> Unit) {
    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.padding(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(group.personName, style = MaterialTheme.typography.titleMedium)
                val balanceLabel = when {
                    group.netBalance > 0 -> "Owes you ${CurrencyFormat.format(group.netBalance)}"
                    group.netBalance < 0 -> "You owe ${CurrencyFormat.format(-group.netBalance)}"
                    else -> "Settled"
                }
                Text(balanceLabel, style = MaterialTheme.typography.bodyMedium)
            }
            group.transactions.forEach { tx ->
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        val directionLabel = if (tx.category == LoanCategories.LEND) "You lent" else "They lent you"
                        Text(
                            "$directionLabel ${CurrencyFormat.format(tx.amount)} · ${DateUtil.formatDate(tx.date)}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        tx.note?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (tx.isSettled) "Settled" else "Outstanding", style = MaterialTheme.typography.labelSmall)
                        Checkbox(checked = tx.isSettled, onCheckedChange = { onToggleSettled(tx) })
                    }
                }
            }
        }
    }
}
