@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.myfinancetracker.ui.lending

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.myfinancetracker.data.model.LoanEntity
import com.example.myfinancetracker.data.model.LoanType
import com.example.myfinancetracker.data.model.LoanRepaymentEntity
import com.example.myfinancetracker.reminders.LoanReminders
import com.example.myfinancetracker.ui.components.EmptyState
import com.example.myfinancetracker.util.CurrencyFormat
import com.example.myfinancetracker.util.DateUtil
import com.example.myfinancetracker.util.FinanceCalculations

@Composable
fun LendingScreen(
    viewModel: LendingViewModel,
    onAddLoan: (LoanType) -> Unit,
    onOpenLoan: (Long) -> Unit,
    onOpenRepayments: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val repayments by viewModel.repayments.collectAsState()

    Scaffold(topBar = { TopAppBar(title = { Text("Lending") }) }) { padding ->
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
            OutlinedButton(onClick = onOpenRepayments, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Text("Manage repayments")
            }

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(onClick = { onAddLoan(LoanType.LEND) }, modifier = Modifier.weight(1f)) {
                    Text("+ Lend")
                }
                OutlinedButton(onClick = { onAddLoan(LoanType.BORROW) }, modifier = Modifier.weight(1f)) {
                    Text("+ Borrow")
                }
            }

            if (state.groups.isEmpty()) {
                EmptyState(
                    "Nothing here yet. Use the buttons above to record money you've lent someone or " +
                        "borrowed from someone — it's tracked here only, separately from your accounts."
                )
            } else {
                LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                    items(state.groups, key = { it.personName }) { group ->
                        PersonGroupCard(group = group, repayments = repayments, onToggleSettled = viewModel::toggleSettled, onOpenLoan = onOpenLoan)
                    }
                }
            }
        }
    }
}

@Composable
private fun PersonGroupCard(
    group: LoanPersonGroup,
    repayments: List<LoanRepaymentEntity>,
    onToggleSettled: (LoanEntity) -> Unit,
    onOpenLoan: (Long) -> Unit
) {
    val context = LocalContext.current
    val today = DateUtil.epochDay(DateUtil.now())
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
            group.loans.forEach { loan ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .clickable { onOpenLoan(loan.id) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        val directionLabel = if (loan.type == LoanType.LEND) "You lent" else "They lent you"
                        Text(
                            "$directionLabel ${CurrencyFormat.format(loan.amount)} · ${DateUtil.formatDate(loan.date)}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        val repaid = repayments.filter { it.loanId == loan.id }.sumOf { it.amount }
                        if (repaid > 0) Text("Repaid ${CurrencyFormat.format(repaid)} · Remaining ${CurrencyFormat.format(FinanceCalculations.remainingLoan(loan, repayments))}",
                            style = MaterialTheme.typography.bodySmall)
                        LoanReminders.dueLabel(loan, today)?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (LoanReminders.isOverdue(loan, today)) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        loan.note?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (loan.type == LoanType.LEND && !loan.isSettled) {
                            IconButton(onClick = { shareReminder(context, LoanReminders.shareMessage(loan, today)) }) {
                                Icon(Icons.Filled.Share, contentDescription = "Send ${loan.personName} a reminder")
                            }
                        }
                        Text(if (loan.isSettled) "Settled" else "Outstanding", style = MaterialTheme.typography.labelSmall)
                        Checkbox(checked = loan.isSettled, onCheckedChange = { onToggleSettled(loan) })
                    }
                }
            }
        }
    }
}

/** Opens the share sheet. The user picks the app and recipient, and can edit the text before sending. */
private fun shareReminder(context: Context, message: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, message)
    context.startActivity(Intent.createChooser(send, "Send reminder"))
}
