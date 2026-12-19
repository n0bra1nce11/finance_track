package com.example.myfinancetracker.ui.dashboard

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.myfinancetracker.data.model.AccountEntity
import com.example.myfinancetracker.data.model.TransactionType
import com.example.myfinancetracker.ui.components.EmptyState
import com.example.myfinancetracker.ui.components.SummaryCard
import com.example.myfinancetracker.ui.components.TransactionRow
import com.example.myfinancetracker.ui.components.accountNameFor
import com.example.myfinancetracker.voice.VoiceEntryDraft
import com.example.myfinancetracker.voice.VoiceEntryParser
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onAddManual: () -> Unit,
    onOpenTransaction: (Long) -> Unit,
    onOpenReviewQueue: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (spoken.isNullOrBlank()) {
                scope.launch { snackbarHostState.showSnackbar("Didn't catch that — try again") }
            } else {
                val draft = VoiceEntryParser.parse(spoken, state.accounts)
                if (draft.isEmpty) {
                    scope.launch {
                        snackbarHostState.showSnackbar("Couldn't find an amount or direction in that — add it manually instead")
                    }
                } else {
                    VoiceEntryDraft.set(draft)
                    onAddManual()
                }
            }
        }
    }

    fun launchVoiceEntry() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Try: \"Add 1000 as income from Laxmi Bank\"")
        }
        // resolveActivity() is only a hint, not a guarantee — some devices report a handler
        // exists but then refuse to actually start it (a missing <queries> declaration, a
        // restricted/locked-down voice-input app, OEM quirks). Never let that crash the app.
        try {
            if (intent.resolveActivity(context.packageManager) != null) {
                speechLauncher.launch(intent)
            } else {
                scope.launch { snackbarHostState.showSnackbar("Voice input isn't available on this device") }
            }
        } catch (e: Exception) {
            scope.launch { snackbarHostState.showSnackbar("Couldn't open voice input on this device — add the transaction manually instead") }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My Finance Tracker") },
                actions = {
                    if (state.pendingReviewCount > 0) {
                        IconButton(onClick = onOpenReviewQueue) {
                            BadgedBox(badge = { Badge { Text(state.pendingReviewCount.toString()) } }) {
                                Icon(Icons.Filled.NotificationsActive, contentDescription = "Transactions to review")
                            }
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) { Snackbar(it) } },
        floatingActionButton = {
            Column(horizontalAlignment = Alignment.End) {
                SmallFloatingActionButton(onClick = { launchVoiceEntry() }) {
                    Icon(Icons.Filled.Mic, contentDescription = "Add transaction by voice")
                }
                Spacer(Modifier.height(12.dp))
                FloatingActionButton(onClick = onAddManual) {
                    Icon(Icons.Filled.Add, contentDescription = "Add transaction")
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            SummaryCard(
                totalIncome = state.totalIncome,
                totalExpense = state.totalExpense,
                net = state.net,
                modifier = Modifier.padding(16.dp)
            )

            FilterRow(
                accounts = state.accounts,
                selectedAccountId = state.filter.accountId,
                selectedType = state.filter.type,
                onAccountSelected = viewModel::setAccountFilter,
                onTypeSelected = viewModel::setTypeFilter
            )

            if (state.transactions.isEmpty()) {
                EmptyState("No transactions in this period yet. Add one with the + button, or wait for a bank SMS to arrive.")
            } else {
                LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                    items(state.transactions, key = { it.id }) { tx ->
                        TransactionRow(
                            transaction = tx,
                            accountName = accountNameFor(state.accounts, tx.accountId),
                            onClick = { onOpenTransaction(tx.id) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterRow(
    accounts: List<AccountEntity>,
    selectedAccountId: Long?,
    selectedType: TransactionType?,
    onAccountSelected: (Long?) -> Unit,
    onTypeSelected: (TransactionType?) -> Unit
) {
    var accountMenuExpanded by remember { mutableStateOf(false) }
    val selectedAccountName = accounts.firstOrNull { it.id == selectedAccountId }?.name ?: "All accounts"

    Column(Modifier.padding(horizontal = 16.dp)) {
        ExposedDropdownMenuBox(
            expanded = accountMenuExpanded,
            onExpandedChange = { accountMenuExpanded = it }
        ) {
            TextField(
                readOnly = true,
                value = selectedAccountName,
                onValueChange = {},
                label = { Text("Account") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = accountMenuExpanded) },
                modifier = Modifier.menuAnchor().fillMaxWidth()
            )
            DropdownMenu(
                expanded = accountMenuExpanded,
                onDismissRequest = { accountMenuExpanded = false }
            ) {
                DropdownMenuItem(text = { Text("All accounts") }, onClick = {
                    onAccountSelected(null); accountMenuExpanded = false
                })
                accounts.forEach { acc ->
                    DropdownMenuItem(text = { Text(acc.name) }, onClick = {
                        onAccountSelected(acc.id); accountMenuExpanded = false
                    })
                }
            }
        }

        Row(
            Modifier.padding(top = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedType == null,
                onClick = { onTypeSelected(null) },
                label = { Text("All") }
            )
            FilterChip(
                selected = selectedType == TransactionType.INCOME,
                onClick = { onTypeSelected(TransactionType.INCOME) },
                label = { Text("Income") }
            )
            FilterChip(
                selected = selectedType == TransactionType.EXPENSE,
                onClick = { onTypeSelected(TransactionType.EXPENSE) },
                label = { Text("Expense") }
            )
        }
    }
}
