package com.example.myfinancetracker.ui.sms

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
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
import com.example.myfinancetracker.data.model.PendingTransactionEntity
import com.example.myfinancetracker.data.model.TransactionEntity
import com.example.myfinancetracker.data.model.TransactionType
import com.example.myfinancetracker.ui.components.DateField
import com.example.myfinancetracker.util.CurrencyFormat
import com.example.myfinancetracker.util.DateUtil
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmsReviewDetailScreen(
    pendingId: Long,
    viewModel: SmsReviewViewModel,
    onDone: () -> Unit,
    onBack: () -> Unit
) {
    var pending by remember { mutableStateOf<PendingTransactionEntity?>(null) }
    var duplicate by remember { mutableStateOf<TransactionEntity?>(null) }
    val accounts by viewModel.accounts.collectAsState()
    val savingTransfer by viewModel.savingTransfer.collectAsState()

    var type by remember { mutableStateOf<TransactionType?>(null) }
    var amountText by remember { mutableStateOf("") }
    var dateMillis by remember { mutableStateOf(DateUtil.now()) }
    var accountId by remember { mutableStateOf<Long?>(null) }
    var category by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var keepOriginal by remember { mutableStateOf(false) }
    var isTransfer by remember { mutableStateOf(false) }
    var transferFromId by remember { mutableStateOf<Long?>(null) }
    var transferToId by remember { mutableStateOf<Long?>(null) }
    var transferCounterparts by remember { mutableStateOf<List<TransactionEntity>>(emptyList()) }
    var selectedCounterpartId by remember { mutableStateOf<Long?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(pendingId) {
        viewModel.getPending(pendingId)?.let { item ->
            pending = item
            type = item.type
            amountText = item.amount?.let(CurrencyFormat::toInputText).orEmpty()
            dateMillis = item.date ?: item.detectedAt
            accountId = item.suggestedAccountId
            if (item.type == TransactionType.EXPENSE) transferFromId = item.suggestedAccountId
            if (item.type == TransactionType.INCOME) transferToId = item.suggestedAccountId
            category = viewModel.suggestCategory(item.smsSender, item.counterparty).orEmpty()
            item.possibleDuplicateOfTransactionId?.let { duplicate = viewModel.getDuplicateTransaction(it) }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.errors.collect { message -> scope.launch { snackbarHostState.showSnackbar(message) } }
    }

    LaunchedEffect(pending?.id, isTransfer, transferFromId, transferToId, amountText, dateMillis) {
        val item = pending
        val from = transferFromId
        val to = transferToId
        val amount = amountText.toDoubleOrNull()
        transferCounterparts = if (item != null && isTransfer && from != null && to != null && amount != null && amount > 0) {
            viewModel.pendingTransferCounterparts(item.id, from, to, amount, dateMillis)
        } else emptyList()
        if (transferCounterparts.none { it.id == selectedCounterpartId }) selectedCounterpartId = null
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Review transaction") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") } }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) { Snackbar(it) } }
    ) { padding ->
        val item = pending
        if (item == null) {
            Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) { Text("Loading…") }
            return@Scaffold
        }

        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState())
        ) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text("Original message", style = MaterialTheme.typography.titleMedium)
                    Text(item.rawMessageBody, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "From ${item.smsSender?.ifBlank { "unknown" } ?: "pasted text"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            duplicate?.let { dup ->
                Card(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Possible duplicate", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                        Text(
                            "An existing transaction of ${CurrencyFormat.format(dup.amount)} on ${DateUtil.formatDate(dup.date)} " +
                                "looks similar. Review before adding — you can still add this as a separate transaction if it is genuinely different.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            Text("Confirm or correct the details below", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp))

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                SegmentedButton(
                    selected = !isTransfer && type == TransactionType.EXPENSE,
                    onClick = { type = TransactionType.EXPENSE; isTransfer = false },
                    shape = SegmentedButtonDefaults.itemShape(0, 3)
                ) { Text("Expense") }
                SegmentedButton(
                    selected = !isTransfer && type == TransactionType.INCOME,
                    onClick = { type = TransactionType.INCOME; isTransfer = false },
                    shape = SegmentedButtonDefaults.itemShape(1, 3)
                ) { Text("Income") }
                SegmentedButton(
                    selected = isTransfer,
                    onClick = { isTransfer = true },
                    shape = SegmentedButtonDefaults.itemShape(2, 3)
                ) { Text("Transfer") }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { input -> if (input.matches(Regex("^\\d{0,10}(\\.\\d{0,2})?$"))) amountText = input },
                label = { Text("Amount") },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )

            DateField(
                label = "Date",
                dateMillis = dateMillis,
                onDateChange = { dateMillis = it },
                modifier = Modifier.padding(top = 8.dp)
            )

            if (isTransfer) {
                Text("Self bank transfer moves money between your accounts without adding income or expense.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
                AccountPicker(accounts, transferFromId, { transferFromId = it }, Modifier.padding(top = 8.dp), "From account")
                AccountPicker(accounts, transferToId, { transferToId = it }, Modifier.padding(top = 8.dp), "To account")
                if (transferCounterparts.isNotEmpty()) {
                    Text("Matching entry already recorded by the other bank", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
                    Text("Select it to replace both records with one transfer.", style = MaterialTheme.typography.bodyMedium)
                    transferCounterparts.forEach { candidate ->
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Checkbox(checked = selectedCounterpartId == candidate.id, onCheckedChange = { selectedCounterpartId = if (it) candidate.id else null })
                            Text("${CurrencyFormat.format(candidate.amount)} · ${DateUtil.formatDate(candidate.date)}")
                        }
                    }
                }
            } else {
                AccountPicker(accounts, accountId, { accountId = it }, Modifier.padding(top = 8.dp))
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category (optional)") },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
            }
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )

            Row(
                modifier = Modifier.padding(top = 8.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                Checkbox(checked = keepOriginal, onCheckedChange = { keepOriginal = it })
                Text("Keep the original message text with this transaction")
            }

            Button(
                enabled = !savingTransfer,
                onClick = {
                    val amount = amountText.toDoubleOrNull()
                    val chosenType = type
                    val chosenAccountId = accountId
                    when {
                        amount == null || amount <= 0.0 -> scope.launch { snackbarHostState.showSnackbar("Enter a valid amount") }
                        isTransfer && (transferFromId == null || transferToId == null) -> scope.launch { snackbarHostState.showSnackbar("Choose both bank accounts") }
                        isTransfer && transferFromId == transferToId -> scope.launch { snackbarHostState.showSnackbar("Choose two different accounts") }
                        isTransfer -> viewModel.acceptTransfer(item, transferFromId!!, transferToId!!, amount, dateMillis, note.ifBlank { null }, keepOriginal, selectedCounterpartId, onDone)
                        chosenType == null -> scope.launch { snackbarHostState.showSnackbar("Choose income or expense") }
                        chosenAccountId == null -> scope.launch { snackbarHostState.showSnackbar("Choose which account this belongs to") }
                        else -> viewModel.accept(
                            item, chosenAccountId, amount, chosenType, dateMillis,
                            category.ifBlank { null }, note.ifBlank { null }, keepOriginal, onDone
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
            ) { Text(if (savingTransfer) "Saving…" else if (isTransfer) "Save self bank transfer" else "Add transaction") }

            OutlinedButton(
                onClick = { viewModel.dismiss(item, onDone) },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            ) { Text("Not a transaction — dismiss") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountPicker(
    accounts: List<AccountEntity>,
    selectedAccountId: Long?,
    onSelected: (Long) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Account"
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedName = accounts.firstOrNull { it.id == selectedAccountId }?.name ?: "Select account"

    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }, modifier = modifier) {
        TextField(
            readOnly = true,
            value = selectedName,
            onValueChange = {},
            label = { Text(label) },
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
