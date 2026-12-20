@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.myfinancetracker.ui.lending

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.myfinancetracker.data.model.LoanEntity
import com.example.myfinancetracker.data.model.LoanType
import com.example.myfinancetracker.ui.components.ConfirmDialog
import com.example.myfinancetracker.util.DateUtil
import kotlinx.coroutines.launch

@Composable
fun LoanEntryScreen(
    editId: Long,
    presetType: LoanType,
    viewModel: LendingViewModel,
    onDone: () -> Unit,
    onBack: () -> Unit
) {
    val isNew = editId <= 0L

    var type by remember { mutableStateOf(presetType) }
    var personName by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var dateMillis by remember { mutableStateOf(DateUtil.now()) }
    var note by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var existingLoan by remember { mutableStateOf<LoanEntity?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(editId) {
        if (!isNew) {
            viewModel.getLoan(editId)?.let { loan ->
                existingLoan = loan
                type = loan.type
                personName = loan.personName
                amountText = loan.amount.toString()
                dateMillis = loan.date
                note = loan.note.orEmpty()
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.errors.collect { message -> scope.launch { snackbarHostState.showSnackbar(message) } }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isNew) "Add loan" else "Edit loan") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") } },
                actions = {
                    if (!isNew) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete")
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) { Snackbar(it) } }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState())
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = type == LoanType.LEND,
                    onClick = { type = LoanType.LEND },
                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                ) { Text("I lent money") }
                SegmentedButton(
                    selected = type == LoanType.BORROW,
                    onClick = { type = LoanType.BORROW },
                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                ) { Text("I borrowed money") }
            }

            OutlinedTextField(
                value = personName,
                onValueChange = { personName = it },
                label = {
                    Text(if (type == LoanType.LEND) "Who did you lend this to? (required)" else "Who did you borrow this from? (required)")
                },
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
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
                trailingIcon = { TextButton(onClick = { showDatePicker = true }) { Text("Change") } },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )

            Text(
                "This is tracked separately from your accounts and transactions — it won't affect any " +
                    "account balance or your income/expense totals.",
                modifier = Modifier.padding(top = 12.dp)
            )

            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull()
                    when {
                        amount == null || amount <= 0.0 -> scope.launch { snackbarHostState.showSnackbar("Enter a valid amount greater than zero") }
                        personName.isBlank() -> scope.launch { snackbarHostState.showSnackbar("Enter who this is with") }
                        isNew -> viewModel.addLoan(personName, amount, type, dateMillis, note, onDone)
                        else -> existingLoan?.let { original ->
                            viewModel.updateLoan(
                                original.copy(
                                    personName = personName.trim(),
                                    amount = amount,
                                    type = type,
                                    date = dateMillis,
                                    note = note.ifBlank { null }
                                ),
                                onDone
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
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

    if (showDeleteConfirm) {
        ConfirmDialog(
            title = "Delete this entry?",
            message = "This cannot be undone.",
            onConfirm = {
                showDeleteConfirm = false
                existingLoan?.let { viewModel.deleteLoan(it, onDone) }
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}
