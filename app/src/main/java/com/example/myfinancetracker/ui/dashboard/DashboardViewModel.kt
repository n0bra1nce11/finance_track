package com.example.myfinancetracker.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myfinancetracker.data.model.AccountEntity
import com.example.myfinancetracker.data.model.TransactionEntity
import com.example.myfinancetracker.data.model.TransactionType
import com.example.myfinancetracker.data.repository.FinanceRepository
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
    val totalIncome: Double = 0.0,
    val totalExpense: Double = 0.0,
    val net: Double = 0.0,
    val pendingReviewCount: Int = 0,
    val filter: TransactionFilter = TransactionFilter(),
    val isLoading: Boolean = true
)

class DashboardViewModel(repository: FinanceRepository) : ViewModel() {

    private val filterState = MutableStateFlow(TransactionFilter())

    /** What's in the search box. Separate from [uiState] so typing is never delayed by filtering. */
    val query: StateFlow<String> get() = _query
    private val _query = MutableStateFlow("")

    val uiState: StateFlow<DashboardUiState> = combine(
        repository.observeAllAccounts(),
        repository.observeAllTransactions(),
        repository.observePendingCount(),
        filterState,
        _query
    ) { accounts, transactions, pendingCount, baseFilter, query ->
        val filter = baseFilter.copy(query = query)
        val names = accounts.associate { it.id to it.name }
        val filtered = filter.apply(transactions, names)
        val income = filtered.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val expense = filtered.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        DashboardUiState(
            accounts = accounts.filterNot { it.archived },
            accountNames = names,
            transactions = filtered,
            totalIncome = income,
            totalExpense = expense,
            net = income - expense,
            pendingReviewCount = pendingCount,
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
}
