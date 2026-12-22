@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.myfinancetracker.ui.lending

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.myfinancetracker.data.model.LoanEntity
import com.example.myfinancetracker.data.model.LoanType
import com.example.myfinancetracker.notifications.NotificationHelper
import com.example.myfinancetracker.ui.components.ConfirmDialog
import com.example.myfinancetracker.ui.components.DateField
import com.example.myfinancetracker.util.CurrencyFormat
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
    var dueDateMillis by remember { mutableStateOf<Long?>(null) }
    var note by remember { mutableStateOf("") }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var existingLoan by remember { mutableStateOf<LoanEntity?>(null) }

    val context = LocalContext.current
    var notificationsEnabled by remember { mutableStateOf(NotificationHelper.areEnabled(context)) }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationsEnabled = NotificationHelper.areEnabled(context)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(editId) {
        if (!isNew) {
            viewModel.getLoan(editId)?.let { loan ->
                existingLoan = loan
                type = loan.type
                personName = loan.personName
                amountText = CurrencyFormat.toInputText(loan.amount)
                dateMillis = loan.date
                dueDateMillis = loan.dueDate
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

            DateField(
                label = if (type == LoanType.LEND) "Date lent" else "Date borrowed",
                dateMillis = dateMillis,
                onDateChange = { dateMillis = it },
                modifier = Modifier.padding(top = 8.dp)
            )

            DateField(
                label = "Due date (optional)",
                dateMillis = dueDateMillis,
                onDateChange = {
                    dueDateMillis = it
                    if (!notificationsEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
                onClear = { dueDateMillis = null },
                modifier = Modifier.padding(top = 8.dp)
            )
            dueDateMillis?.let { due ->
                val isFuture = DateUtil.epochDay(due) > DateUtil.epochDay(DateUtil.now())
                Text(
                    when {
                        notificationsEnabled && isFuture -> "You'll get a reminder on this day, then once a week until you mark it settled."
                        notificationsEnabled -> "You'll get a reminder once a week until you mark it settled."
                        else -> "Notifications are off for this app, so you won't be reminded. The due date still shows in the Lending tab."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (notificationsEnabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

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
                        isNew -> viewModel.addLoan(personName, amount, type, dateMillis, dueDateMillis, note, onDone)
                        else -> existingLoan?.let { original ->
                            viewModel.updateLoan(
                                original.copy(
                                    personName = personName.trim(),
                                    amount = amount,
                                    type = type,
                                    date = dateMillis,
                                    dueDate = dueDateMillis,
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
