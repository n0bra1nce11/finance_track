package com.example.myfinancetracker.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myfinancetracker.data.model.AccountEntity
import com.example.myfinancetracker.data.model.TransactionEntity
import com.example.myfinancetracker.data.model.TransactionType
import com.example.myfinancetracker.data.model.TransferEntity
import com.example.myfinancetracker.data.repository.FinanceRepository
import com.example.myfinancetracker.data.backup.CsvExport
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class DashboardUiState(
    /** Accounts that can be picked in the filter. */
    val accounts: List<AccountEntity> = emptyList(),
    /** Names of all accounts, archived ones included, since their transactions still show. */
    val accountNames: Map<Long, String> = emptyMap(),
    val transactions: List<TransactionEntity> = emptyList(),
    val transfers: List<TransferEntity> = emptyList(),
    val totalIncome: Double = 0.0,
    val totalExpense: Double = 0.0,
    val net: Double = 0.0,
    val pendingReviewCount: Int = 0,
    val dueRecurringCount: Int = 0,
    val filter: TransactionFilter = TransactionFilter(),
    val isLoading: Boolean = true
)

class DashboardViewModel(private val repository: FinanceRepository) : ViewModel() {

    private val filterState = MutableStateFlow(TransactionFilter())

    /** What's in the search box. Separate from [uiState] so typing is never delayed by filtering. */
    val query: StateFlow<String> get() = _query
    private val _query = MutableStateFlow("")

    private val ledgerFlow = combine(repository.observeAllTransactions(), repository.observeTransfers()) { transactions, transfers -> transactions to transfers }
    private val noticeFlow = combine(repository.observePendingCount(), repository.observeRecurring()) { pending, recurring ->
        pending to recurring.count { it.active && it.nextDate <= com.example.myfinancetracker.util.DateUtil.now() }
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        repository.observeAllAccounts(),
        ledgerFlow,
        noticeFlow,
        filterState,
        _query
    ) { accounts, ledger, notices, baseFilter, query ->
        val (transactions, transfers) = ledger
        val (pendingCount, dueRecurringCount) = notices
        val filter = baseFilter.copy(query = query)
        val names = accounts.associate { it.id to it.name }
        val filtered = filter.apply(transactions, names)
        val income = filtered.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val expense = filtered.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        val filteredTransfers = if (filter.type != null) emptyList() else transfers.filter { transfer ->
            (filter.accountId == null || filter.accountId == transfer.fromAccountId || filter.accountId == transfer.toAccountId) &&
                if (filter.isSearching) {
                    val text = listOfNotNull("Self bank transfer", transfer.note, names[transfer.fromAccountId], names[transfer.toAccountId]).joinToString(" ").lowercase()
                    filter.query.trim().lowercase().split(Regex("\\s+")).all { it in text }
                } else filter.period.contains(transfer.date, com.example.myfinancetracker.util.DateUtil.now())
        }
        DashboardUiState(
            accounts = accounts.filterNot { it.archived },
            accountNames = names,
            transactions = filtered,
            transfers = filteredTransfers,
            totalIncome = income,
            totalExpense = expense,
            net = income - expense,
            pendingReviewCount = pendingCount,
            dueRecurringCount = dueRecurringCount,
            filter = filter,
            isLoading = false
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardUiState())

    fun setAccountFilter(accountId: Long?) = filterState.update { it.copy(accountId = accountId) }

    fun setTypeFilter(type: TransactionType?) = filterState.update { it.copy(type = type) }

    fun setPeriod(period: Period) = filterState.update { it.copy(period = period) }

    fun setQuery(query: String) {
        _query.value = query
    }

    suspend fun exportCurrentCsv(): String {
        val backup = repository.createBackup()
        val filter = uiState.value.filter
        val names = backup.accounts.associate { it.id to it.name }
        val transactions = filter.apply(backup.transactions, names)
        val transfers = if (filter.type != null) emptyList() else backup.transfers.filter { transfer ->
            (filter.accountId == null || filter.accountId == transfer.fromAccountId || filter.accountId == transfer.toAccountId) &&
                if (filter.isSearching) {
                    val haystack = listOfNotNull("Self bank transfer", transfer.note, names[transfer.fromAccountId], names[transfer.toAccountId]).joinToString(" ").lowercase()
                    filter.query.trim().lowercase().split(Regex("\\s+")).all { it in haystack }
                } else filter.period.contains(transfer.date, com.example.myfinancetracker.util.DateUtil.now())
        }
        return CsvExport.encode(backup.accounts, transactions, transfers)
    }
}
