package com.example.myfinancetracker.ui.dashboard

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Schedule
import android.net.Uri
import java.io.IOException
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.TextButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.myfinancetracker.data.model.AccountEntity
import com.example.myfinancetracker.data.model.TransactionType
import com.example.myfinancetracker.ui.components.EmptyState
import com.example.myfinancetracker.ui.components.SummaryCard
import com.example.myfinancetracker.ui.components.TransactionRow
import com.example.myfinancetracker.voice.VoiceEntryDraft
import com.example.myfinancetracker.voice.VoiceEntryParser
import com.example.myfinancetracker.util.CurrencyFormat
import com.example.myfinancetracker.util.DateUtil
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onAddManual: () -> Unit,
    onOpenTransaction: (Long) -> Unit,
    onOpenReviewQueue: () -> Unit,
    onOpenTools: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val query by viewModel.query.collectAsState()
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri: Uri? ->
        if (uri != null) scope.launch {
            try {
                val csv = viewModel.exportCurrentCsv()
                context.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter()?.use { it.write(csv) }
                    ?: throw IOException("Could not open destination")
                snackbarHostState.showSnackbar("CSV exported")
            } catch (e: Exception) { snackbarHostState.showSnackbar("CSV export failed") }
        }
    }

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
        try {
            speechLauncher.launch(intent)
        } catch (e: ActivityNotFoundException) {
            scope.launch { snackbarHostState.showSnackbar("This phone has no voice input app. Add the transaction with + instead.") }
        }
    }

    fun closeSearch() {
        searchOpen = false
        viewModel.setQuery("")
    }
    BackHandler(enabled = searchOpen) { closeSearch() }

    Scaffold(
        topBar = {
            if (searchOpen) {
                SearchBar(query = query, onQueryChange = viewModel::setQuery, onClose = { closeSearch() })
            } else {
                TopAppBar(
                    title = { Text("My Finance Tracker") },
                    actions = {
                        IconButton(onClick = { csvLauncher.launch("finance-transactions-${java.time.LocalDate.now()}.csv") }) {
                            Icon(Icons.Filled.FileDownload, contentDescription = "Export filtered CSV")
                        }
                        IconButton(onClick = { searchOpen = true }) {
                            Icon(Icons.Filled.Search, contentDescription = "Search transactions")
                        }
                        if (state.pendingReviewCount > 0) {
                            IconButton(onClick = onOpenReviewQueue) {
                                BadgedBox(badge = { Badge { Text(state.pendingReviewCount.toString()) } }) {
                                    Icon(Icons.Filled.NotificationsActive, contentDescription = "Transactions to review")
                                }
                            }
                        }
                        if (state.dueRecurringCount > 0) {
                            IconButton(onClick = onOpenTools) {
                                BadgedBox(badge = { Badge { Text(state.dueRecurringCount.toString()) } }) {
                                    Icon(Icons.Filled.Schedule, contentDescription = "Recurring drafts due")
                                }
                            }
                        }
                    }
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) { Snackbar(it) } },
        floatingActionButton = {
            // Hidden while searching: with the keyboard open they'd cover the results.
            if (!searchOpen) Column(horizontalAlignment = Alignment.End) {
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
        // One scrolling list, so the summary and filters don't squeeze the transactions on small
        // screens. The bottom padding keeps the last row clear of the two floating buttons.
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 152.dp)
        ) {
            item(key = "summary") {
                SummaryCard(
                    title = if (state.filter.isSearching) "Search results, all dates" else state.filter.period.label,
                    totalIncome = state.totalIncome,
                    totalExpense = state.totalExpense,
                    net = state.net,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
            item(key = "filters") {
                Column {
                    if (!state.filter.isSearching) {
                        PeriodRow(selected = state.filter.period, onSelected = viewModel::setPeriod)
                    }
                    FilterRow(
                        accounts = state.accounts,
                        selectedAccountId = state.filter.accountId,
                        selectedType = state.filter.type,
                        onAccountSelected = viewModel::setAccountFilter,
                        onTypeSelected = viewModel::setTypeFilter
                    )
                }
            }
            if (state.transactions.isEmpty() && state.transfers.isEmpty() && !state.isLoading) {
                item(key = "empty") {
                    EmptyState(
                        if (state.filter.isSearching) "No transactions match \"${state.filter.query.trim()}\"."
                        else "No transactions in this period yet. Add one with the + button, or wait for a bank SMS to arrive."
                    )
                }
            }
            items(state.transactions, key = { it.id }) { tx ->
                TransactionRow(
                    transaction = tx,
                    accountName = state.accountNames[tx.accountId] ?: "Unknown account",
                    onClick = { onOpenTransaction(tx.id) }
                )
            }
            if (state.transfers.isNotEmpty()) item(key = "transfer_heading") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Transfers", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = onOpenTools) { Text("Manage") }
                }
            }
            items(state.transfers, key = { "transfer-${it.id}" }) { transfer ->
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Text("${state.accountNames[transfer.fromAccountId]} → ${state.accountNames[transfer.toAccountId]} · ${CurrencyFormat.format(transfer.amount)}")
                        Text(DateUtil.formatDate(transfer.date) + (transfer.note?.let { " · $it" } ?: ""), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchBar(query: String, onQueryChange: (String) -> Unit, onClose: () -> Unit) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    TopAppBar(
        title = {
            TextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Category, note, name, account") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent
                ),
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester)
            )
        },
        navigationIcon = {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close search")
            }
        },
        actions = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) { Icon(Icons.Filled.Close, contentDescription = "Clear search") }
            }
        }
    )
}

@Composable
private fun PeriodRow(selected: Period, onSelected: (Period) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Period.entries.forEach { period ->
            FilterChip(selected = period == selected, onClick = { onSelected(period) }, label = { Text(period.label) })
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

    Column {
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
