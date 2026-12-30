@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.myfinancetracker.ui.tools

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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.myfinancetracker.data.model.*
import com.example.myfinancetracker.ui.components.DateField
import com.example.myfinancetracker.util.AccountBalances
import com.example.myfinancetracker.util.CurrencyFormat
import com.example.myfinancetracker.util.DateUtil
import com.example.myfinancetracker.util.FinanceCalculations
import java.time.Instant
import java.time.ZoneId

private val sections = listOf("Transfers", "Repayments", "Budgets", "Recurring", "Reconcile", "Rules")

@Composable
fun FinanceToolsScreen(viewModel: FinanceToolsViewModel, initialSection: String, onBack: () -> Unit) {
    var section by remember { mutableStateOf(initialSection.takeIf { it in sections } ?: sections.first()) }
    val message by viewModel.message.collectAsState()
    val accounts by viewModel.accounts.collectAsState()
    val transactions by viewModel.transactions.collectAsState()
    val loans by viewModel.loans.collectAsState()
    val transfers by viewModel.transfers.collectAsState()
    val repayments by viewModel.repayments.collectAsState()
    val budgets by viewModel.budgets.collectAsState()
    val recurring by viewModel.recurring.collectAsState()
    val reconciliations by viewModel.reconciliations.collectAsState()
    val rules by viewModel.rules.collectAsState()

    Scaffold(topBar = { TopAppBar(title = { Text("Finance tools") }, navigationIcon = {
        TextButton(onClick = onBack) { Text("Back") }
    }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(12.dp)) {
                items(sections) { name -> FilterChip(selected = name == section, onClick = { section = name }, label = { Text(name) }) }
            }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                key(section) {
                    when (section) {
                        "Transfers" -> TransferSection(accounts, transfers, viewModel)
                        "Repayments" -> RepaymentSection(loans, repayments, viewModel)
                        "Budgets" -> BudgetSection(budgets, transactions, viewModel)
                        "Recurring" -> RecurringSection(accounts, recurring, viewModel)
                        "Reconcile" -> ReconcileSection(accounts, transactions, transfers, reconciliations, viewModel)
                        "Rules" -> RulesSection(rules, viewModel)
                    }
                }
            }
        }
    }
    if (message != null) AlertDialog(onDismissRequest = viewModel::clearMessage, title = { Text("Finance tools") },
        text = { Text(message.orEmpty()) }, confirmButton = { TextButton(onClick = viewModel::clearMessage) { Text("OK") } })
}

@Composable
private fun AccountChoice(label: String, accounts: List<AccountEntity>, selected: Long?, onSelect: (Long) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        BoxChoice(text = accounts.firstOrNull { it.id == selected }?.name ?: "Select account", expanded = open,
            onOpen = { open = true }, onDismiss = { open = false }) {
            accounts.forEach { account -> DropdownMenuItem(text = { Text(account.name) }, onClick = { onSelect(account.id); open = false }) }
        }
    }
}

@Composable
private fun BoxChoice(text: String, expanded: Boolean, onOpen: () -> Unit, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.Box {
        OutlinedButton(onClick = onOpen, modifier = Modifier.fillMaxWidth()) { Text(text) }
        DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) { content() }
    }
}

@Composable
private fun MoneyInput(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
}

@Composable
private fun SectionHeading(title: String, explanation: String) {
    Text(title, style = MaterialTheme.typography.titleLarge)
    Text(explanation, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
}

@Composable
private fun TransferSection(accounts: List<AccountEntity>, transfers: List<TransferEntity>, vm: FinanceToolsViewModel) {
    var editing by remember { mutableStateOf<TransferEntity?>(null) }
    var from by remember { mutableStateOf<Long?>(null) }
    var to by remember { mutableStateOf<Long?>(null) }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var date by remember { mutableLongStateOf(DateUtil.now()) }
    val active = accounts.filterNot { it.archived }
    SectionHeading("Account transfers", "Move money between sources without counting it as income or expense.")
    AccountChoice("From", active, from) { from = it }
    AccountChoice("To", active, to) { to = it }
    MoneyInput("Amount", amount) { amount = it }
    DateField("Date", date, { date = it })
    OutlinedTextField(note, { note = it }, label = { Text("Note (optional)") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
    Button(onClick = {
        val parsed = amount.toDoubleOrNull()
        if (from != null && to != null && parsed != null) {
            vm.saveTransfer((editing ?: TransferEntity(fromAccountId = from!!, toAccountId = to!!, amount = parsed, date = date)).copy(fromAccountId = from!!, toAccountId = to!!, amount = parsed, date = date, note = note.ifBlank { null })) {
                editing = null; amount = ""; note = ""
            }
        }
    }, modifier = Modifier.padding(top = 12.dp)) { Text(if (editing == null) "Save transfer" else "Update transfer") }
    transfers.forEach { item ->
        val fromName = accounts.firstOrNull { it.id == item.fromAccountId }?.name ?: "Deleted account"
        val toName = accounts.firstOrNull { it.id == item.toAccountId }?.name ?: "Deleted account"
        ItemCard("$fromName → $toName · ${CurrencyFormat.format(item.amount)}", DateUtil.formatDate(item.date),
            onEdit = { editing = item; from = item.fromAccountId; to = item.toAccountId; amount = CurrencyFormat.toInputText(item.amount); note = item.note.orEmpty(); date = item.date },
            onDelete = { vm.deleteTransfer(item) })
    }
}

@Composable
private fun RepaymentSection(loans: List<LoanEntity>, repayments: List<LoanRepaymentEntity>, vm: FinanceToolsViewModel) {
    var editing by remember { mutableStateOf<LoanRepaymentEntity?>(null) }
    var loanId by remember { mutableStateOf<Long?>(null) }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var date by remember { mutableLongStateOf(DateUtil.now()) }
    var open by remember { mutableStateOf(false) }
    SectionHeading("Loan repayments", "Record partial payments. This ledger does not move account money automatically.")
    BoxChoice(loans.firstOrNull { it.id == loanId }?.let { "${it.personName} · ${CurrencyFormat.format(it.amount)}" } ?: "Select loan", open,
        { open = true }, { open = false }) {
        loans.forEach { loan -> DropdownMenuItem(text = { Text("${loan.personName} · ${CurrencyFormat.format(loan.amount)}") }, onClick = { loanId = loan.id; open = false }) }
    }
    MoneyInput("Repayment amount", amount) { amount = it }
    DateField("Date", date, { date = it })
    OutlinedTextField(note, { note = it }, label = { Text("Note (optional)") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
    Button(onClick = {
        val parsed = amount.toDoubleOrNull()
        if (loanId != null && parsed != null) {
            vm.saveRepayment(LoanRepaymentEntity(editing?.id ?: 0, loanId!!, parsed, date, note.ifBlank { null })) {
                editing = null; amount = ""; note = ""
            }
        }
    }, modifier = Modifier.padding(top = 12.dp)) { Text(if (editing == null) "Save repayment" else "Update repayment") }
    loans.forEach { loan ->
        Text("${loan.personName}: ${CurrencyFormat.format(FinanceCalculations.remainingLoan(loan, repayments))} remaining", modifier = Modifier.padding(top = 12.dp))
    }
    repayments.forEach { item ->
        ItemCard("${loans.firstOrNull { it.id == item.loanId }?.personName ?: "Loan"} · ${CurrencyFormat.format(item.amount)}", DateUtil.formatDate(item.date),
            onEdit = { editing = item; loanId = item.loanId; amount = CurrencyFormat.toInputText(item.amount); note = item.note.orEmpty(); date = item.date },
            onDelete = { vm.deleteRepayment(item) })
    }
}

@Composable
private fun BudgetSection(budgets: List<CategoryBudgetEntity>, transactions: List<TransactionEntity>, vm: FinanceToolsViewModel) {
    var editing by remember { mutableStateOf<CategoryBudgetEntity?>(null) }
    var category by remember { mutableStateOf("") }
    var limit by remember { mutableStateOf("") }
    var alertEnabled by remember { mutableStateOf(false) }
    SectionHeading("Monthly budgets", "Compare this month's recorded expenses with a limit for each category.")
    OutlinedTextField(category, { category = it }, label = { Text("Expense category") }, modifier = Modifier.fillMaxWidth())
    MoneyInput("Monthly limit", limit) { limit = it }
    Row {
        Checkbox(checked = alertEnabled, onCheckedChange = { alertEnabled = it })
        Text("Notify when this month's spending exceeds the limit", modifier = Modifier.padding(top = 12.dp))
    }
    Button(onClick = {
        limit.toDoubleOrNull()?.let { vm.saveBudget(CategoryBudgetEntity(editing?.id ?: 0, category, it, alertEnabled, editing?.lastAlertMonth)) {
            editing = null; category = ""; limit = ""; alertEnabled = false
        } }
    }, modifier = Modifier.padding(top = 12.dp)) { Text(if (editing == null) "Save budget" else "Update budget") }
    budgets.forEach { item ->
        val spent = FinanceCalculations.spentThisMonth(item.category, transactions)
        ItemCard("${item.category}: ${CurrencyFormat.format(spent)} / ${CurrencyFormat.format(item.monthlyLimit)}",
            if (spent > item.monthlyLimit) "Over by ${CurrencyFormat.format(spent - item.monthlyLimit)}" else "Remaining ${CurrencyFormat.format(item.monthlyLimit - spent)}",
            onEdit = { editing = item; category = item.category; limit = CurrencyFormat.toInputText(item.monthlyLimit); alertEnabled = item.alertEnabled },
            onDelete = { vm.deleteBudget(item) })
    }
}

@Composable
private fun RecurringSection(accounts: List<AccountEntity>, recurring: List<RecurringTemplateEntity>, vm: FinanceToolsViewModel) {
    var editing by remember { mutableStateOf<RecurringTemplateEntity?>(null) }
    var accountId by remember { mutableStateOf<Long?>(null) }
    var amount by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(TransactionType.EXPENSE) }
    var category by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var frequency by remember { mutableStateOf("MONTHLY") }
    var date by remember { mutableLongStateOf(DateUtil.now()) }
    SectionHeading("Recurring drafts", "Schedules wait for your confirmation; they never add transactions by themselves. A 31st-day schedule uses the last day of shorter months, then returns to the 31st.")
    AccountChoice("Account", accounts.filterNot { it.archived }, accountId) { accountId = it }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(TransactionType.EXPENSE, TransactionType.INCOME).forEach { option ->
            FilterChip(selected = type == option, onClick = { type = option }, label = { Text(option.name) })
        }
    }
    MoneyInput("Amount", amount) { amount = it }
    OutlinedTextField(category, { category = it }, label = { Text("Category (optional)") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
    OutlinedTextField(note, { note = it }, label = { Text("Note (optional)") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
    DateField("Next date", date, { date = it })
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("DAILY", "WEEKLY", "MONTHLY").forEach { option ->
            FilterChip(selected = frequency == option, onClick = { frequency = option }, label = { Text(option.lowercase().replaceFirstChar(Char::uppercase)) })
        }
    }
    Button(onClick = {
        val parsed = amount.toDoubleOrNull()
        if (accountId != null && parsed != null) {
            val anchorDay = if (editing != null && editing?.nextDate == date) editing?.anchorDay ?: 0
                else Instant.ofEpochMilli(date).atZone(ZoneId.systemDefault()).dayOfMonth
            vm.saveRecurring(RecurringTemplateEntity(editing?.id ?: 0, accountId!!, parsed, type, category.ifBlank { null }, note.ifBlank { null }, date, frequency, editing?.active ?: true, anchorDay)) {
                editing = null; amount = ""; category = ""; note = ""
            }
        }
    }) { Text(if (editing == null) "Save schedule" else "Update schedule") }
    recurring.forEach { item ->
        val due = item.active && item.nextDate <= DateUtil.now()
        ItemCard("${CurrencyFormat.format(item.amount)} ${item.type.name.lowercase()} · ${accounts.firstOrNull { it.id == item.accountId }?.name.orEmpty()}",
            "Next ${DateUtil.formatDate(item.nextDate)} · ${item.frequency.lowercase()}${if (!item.active) " · paused" else ""}",
            onEdit = { editing = item; accountId = item.accountId; amount = CurrencyFormat.toInputText(item.amount); type = item.type; category = item.category.orEmpty(); note = item.note.orEmpty(); date = item.nextDate; frequency = item.frequency },
            onDelete = { vm.deleteRecurring(item) })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (due) {
                TextButton(onClick = { vm.resolveRecurring(item, true) }) { Text("Confirm") }
                TextButton(onClick = { vm.resolveRecurring(item, false) }) { Text("Skip") }
            }
            TextButton(onClick = { vm.saveRecurring(item.copy(active = !item.active)) }) { Text(if (item.active) "Pause" else "Resume") }
        }
    }
}

@Composable
private fun ReconcileSection(accounts: List<AccountEntity>, transactions: List<TransactionEntity>, transfers: List<TransferEntity>, records: List<ReconciliationEntity>, vm: FinanceToolsViewModel) {
    var accountId by remember { mutableStateOf<Long?>(null) }
    var date by remember { mutableLongStateOf(DateUtil.now()) }
    var statement by remember { mutableStateOf("") }
    SectionHeading("Balance reconciliation", "Compare a statement balance with recorded activity. An adjustment is optional and always explicit.")
    AccountChoice("Account", accounts, accountId) { accountId = it }
    DateField("Statement date", date, { date = it })
    MoneyInput("Statement balance", statement) { statement = it }
    val account = accounts.firstOrNull { it.id == accountId }
    val statementValue = statement.toDoubleOrNull()
    val ledger = if (account?.openingBalance != null && (account.openingBalanceDate == null || date >= account.openingBalanceDate)) {
        AccountBalances.compute(account, transactions.filter { it.date <= date }, transfers.filter { it.date <= date }).balance
    } else null
    if (ledger != null && statementValue != null) {
        Text("Ledger ${CurrencyFormat.format(ledger)} · Difference ${CurrencyFormat.format(statementValue - ledger)}", modifier = Modifier.padding(vertical = 8.dp))
    } else Text("Set an opening balance on or before this date to compare.", modifier = Modifier.padding(vertical = 8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(enabled = ledger != null && statementValue != null, onClick = { vm.reconcile(accountId!!, date, statementValue!!, false) }) { Text("Save comparison") }
        OutlinedButton(enabled = ledger != null && statementValue != null, onClick = { vm.reconcile(accountId!!, date, statementValue!!, true) }) { Text("Adjust") }
    }
    if (accountId != null) {
        Text("Recent entries to inspect", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp))
        transactions.filter { it.accountId == accountId && it.date <= date && it.date >= date - 30L * 24 * 60 * 60 * 1000 }
            .sortedByDescending { it.date }.take(10).forEach { tx ->
                Text("${DateUtil.formatDate(tx.date)} · ${tx.type.name.lowercase()} ${CurrencyFormat.format(tx.amount)} · ${tx.note ?: tx.category.orEmpty()}",
                    modifier = Modifier.padding(top = 4.dp))
            }
        Text("Edit or remove a missing/duplicate item from Home, then compare again.", style = MaterialTheme.typography.bodySmall)
    }
    records.forEach { item -> ItemCard("${accounts.firstOrNull { it.id == item.accountId }?.name.orEmpty()} · ${DateUtil.formatDate(item.date)}",
        "Statement ${CurrencyFormat.format(item.statementBalance)} · Ledger ${CurrencyFormat.format(item.ledgerBalance)}", null, null) }
}

@Composable
private fun RulesSection(rules: List<CategoryRuleEntity>, vm: FinanceToolsViewModel) {
    var editing by remember { mutableStateOf<CategoryRuleEntity?>(null) }
    var matchText by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var field by remember { mutableStateOf("MERCHANT") }
    var priority by remember { mutableStateOf("0") }
    SectionHeading("Category rules", "Suggest a category from SMS sender or merchant text. Higher priority wins; review can always override.")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("MERCHANT", "SENDER").forEach { option -> FilterChip(selected = field == option, onClick = { field = option }, label = { Text(option.lowercase().replaceFirstChar(Char::uppercase)) }) }
    }
    OutlinedTextField(matchText, { matchText = it }, label = { Text("Contains text") }, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(category, { category = it }, label = { Text("Suggested category") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
    OutlinedTextField(priority, { priority = it }, label = { Text("Priority (higher first)") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
    Button(onClick = {
        vm.saveRule(CategoryRuleEntity(editing?.id ?: 0, matchText, field, category, priority.toIntOrNull() ?: 0, editing?.enabled ?: true)) {
            editing = null; matchText = ""; category = ""; priority = "0"
        }
    }, modifier = Modifier.padding(top = 12.dp)) { Text(if (editing == null) "Save rule" else "Update rule") }
    rules.forEach { item ->
        ItemCard("${item.matchField.lowercase()}: ${item.matchText} → ${item.category}", "Priority ${item.priority}${if (!item.enabled) " · disabled" else ""}",
            onEdit = { editing = item; matchText = item.matchText; category = item.category; field = item.matchField; priority = item.priority.toString() },
            onDelete = { vm.deleteRule(item) })
        TextButton(onClick = { vm.saveRule(item.copy(enabled = !item.enabled)) }) { Text(if (item.enabled) "Disable" else "Enable") }
    }
}

@Composable
private fun ItemCard(title: String, subtitle: String, onEdit: (() -> Unit)?, onDelete: (() -> Unit)?) {
    Card(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Column(Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
            if (onEdit != null || onDelete != null) Row {
                if (onEdit != null) TextButton(onClick = onEdit) { Text("Edit") }
                if (onDelete != null) TextButton(onClick = onDelete) { Text("Delete") }
            }
        }
    }
}
