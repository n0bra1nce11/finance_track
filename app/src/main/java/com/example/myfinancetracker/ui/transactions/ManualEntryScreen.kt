package com.example.myfinancetracker.ui.transactions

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
import androidx.compose.material3.Button
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.myfinancetracker.data.model.AccountEntity
import com.example.myfinancetracker.data.model.TransactionType
import com.example.myfinancetracker.util.Categories
import com.example.myfinancetracker.util.DateUtil
import com.example.myfinancetracker.util.LoanCategories
import com.example.myfinancetracker.voice.VoiceEntryDraft
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualEntryScreen(
    editId: Long,
    presetAccountId: Long,
    viewModel: TransactionViewModel,
    onDone: () -> Unit,
    onBack: () -> Unit
) {
    val isNew = editId <= 0L
    val accounts by viewModel.accounts.collectAsState()

    var type by remember { mutableStateOf(TransactionType.EXPENSE) }
    var accountId by remember { mutableStateOf<Long?>(null) }
    var amountText by remember { mutableStateOf("") }
    var dateMillis by remember { mutableStateOf(DateUtil.now()) }
    var category by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var personName by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }
    var existingTransactionId by remember { mutableStateOf<Long?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(accounts) {
        if (accountId == null && accounts.isNotEmpty()) {
            accountId = if (presetAccountId > 0 && accounts.any { it.id == presetAccountId }) {
                presetAccountId
            } else accounts.first().id
        }
    }

    LaunchedEffect(editId) {
        if (!isNew) {
            viewModel.loadTransaction(editId)?.let { tx ->
                existingTransactionId = tx.id
                type = tx.type
                accountId = tx.accountId
                amountText = tx.amount.toString()
                dateMillis = tx.date
                category = tx.category.orEmpty()
                note = tx.note.orEmpty()
                personName = tx.counterparty.orEmpty()
            }
        } else {
            // A voice-parsed entry waiting to be confirmed, if the user got here by speaking
            // instead of tapping "+". Consumed once so reopening this screen later starts blank.
            VoiceEntryDraft.consume()?.let { draft ->
                draft.amount?.let { amountText = it.toString() }
                draft.type?.let { type = it }
                draft.accountId?.let { accountId = it }
                draft.category?.let { category = it }
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.errors.collect { message -> scope.launch { snackbarHostState.showSnackbar(message) } }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isNew) "Add transaction" else "Edit transaction") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") } }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) { Snackbar(it) } }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState())
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = type == TransactionType.EXPENSE,
                    onClick = { type = TransactionType.EXPENSE; category = "" },
                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                ) { Text("Expense") }
                SegmentedButton(
                    selected = type == TransactionType.INCOME,
                    onClick = { type = TransactionType.INCOME; category = "" },
                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                ) { Text("Income") }
            }

            AccountDropdown(
                accounts = accounts,
                selectedAccountId = accountId,
                onSelected = { accountId = it },
                modifier = Modifier.padding(top = 16.dp)
            )

            OutlinedTextField(
                value = amountText,
                onValueChange = { input -> if (input.matches(Regex("^\\d{0,10}(\\.\\d{0,2})?$"))) amountText = input },
                label = { Text("Amount (required)") },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )

            OutlinedTextField(
                value = DateUtil.formatDate(dateMillis),
                onValueChange = {},
                readOnly = true,
                label = { Text("Date") },
                trailingIcon = {
                    TextButton(onClick = { showDatePicker = true }) { Text("Change") }
                },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )

            Text("Category (optional)", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
            LazyRow {
                items(Categories.suggestionsFor(type)) { suggestion ->
                    FilterChip(
                        selected = category == suggestion,
                        onClick = { category = if (category == suggestion) "" else suggestion },
                        label = { Text(suggestion) },
                        modifier = Modifier.padding(end = 4.dp)
                    )
                }
            }
            OutlinedTextField(
                value = category,
                onValueChange = { category = it },
                label = { Text("Or type your own category") },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )

            if (LoanCategories.isLoanCategory(category)) {
                OutlinedTextField(
                    value = personName,
                    onValueChange = { personName = it },
                    label = {
                        Text(
                            if (category == LoanCategories.LEND) "Who did you lend this to? (required)"
                            else "Who did you borrow this from? (required)"
                        )
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
                Text(
                    "This will also show up in the Lending screen so you can track who owes what.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )

            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull()
                    val chosenAccountId = accountId
                    val needsPersonName = LoanCategories.isLoanCategory(category)
                    when {
                        amount == null || amount <= 0.0 -> scope.launch { snackbarHostState.showSnackbar("Enter a valid amount greater than zero") }
                        chosenAccountId == null -> scope.launch { snackbarHostState.showSnackbar("Choose an account") }
                        needsPersonName && personName.isBlank() -> scope.launch {
                            snackbarHostState.showSnackbar("Enter who this loan is with")
                        }
                        isNew -> viewModel.addManual(
                            chosenAccountId, amount, type, dateMillis, category, note,
                            personName.takeIf { needsPersonName }, onDone
                        )
                        else -> {
                            val id = existingTransactionId
                            if (id != null) {
                                scope.launch {
                                    viewModel.loadTransaction(id)?.let { original ->
                                        viewModel.updateTransaction(
                                            original.copy(
                                                accountId = chosenAccountId,
                                                amount = amount,
                                                type = type,
                                                date = dateMillis,
                                                category = category.ifBlank { null },
                                                note = note.ifBlank { null },
                                                counterparty = if (needsPersonName) personName.trim() else original.counterparty
                                            ),
                                            onDone
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp)
            ) { Text("Save") }
        }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { dateMillis = it }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) {
            androidx.compose.material3.DatePicker(state = state)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountDropdown(
    accounts: List<AccountEntity>,
    selectedAccountId: Long?,
    onSelected: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedName = accounts.firstOrNull { it.id == selectedAccountId }?.name ?: "Select account"

    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }, modifier = modifier) {
        TextField(
            readOnly = true,
            value = selectedName,
            onValueChange = {},
            label = { Text("Account / cash source") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor().fillMaxWidth()
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            accounts.forEach { acc ->
                DropdownMenuItem(text = { Text(acc.name) }, onClick = { onSelected(acc.id); expanded = false })
            }
        }
    }
}
