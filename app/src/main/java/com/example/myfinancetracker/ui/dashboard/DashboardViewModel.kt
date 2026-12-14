package com.example.myfinancetracker.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myfinancetracker.data.model.AccountEntity
import com.example.myfinancetracker.data.model.TransactionEntity
import com.example.myfinancetracker.data.model.TransactionType
import com.example.myfinancetracker.data.repository.FinanceRepository
import com.example.myfinancetracker.util.DateUtil
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class DashboardFilter(
    val accountId: Long? = null,
    val type: TransactionType? = null,
    val from: Long = DateUtil.startOfMonth(),
    val to: Long = DateUtil.endOfDay(DateUtil.now())
)

data class DashboardUiState(
    val accounts: List<AccountEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val totalIncome: Double = 0.0,
    val totalExpense: Double = 0.0,
    val net: Double = 0.0,
    val pendingReviewCount: Int = 0,
    val filter: DashboardFilter = DashboardFilter(),
    val isLoading: Boolean = true
)

class DashboardViewModel(private val repository: FinanceRepository) : ViewModel() {

    private val filterState = MutableStateFlow(DashboardFilter())

    val uiState: StateFlow<DashboardUiState> = combine(
        repository.observeActiveAccounts(),
        repository.observeAllTransactions(),
        repository.observePendingCount(),
        filterState
    ) { accounts, transactions, pendingCount, filter ->
        val filtered = transactions.filter { tx ->
            (filter.accountId == null || tx.accountId == filter.accountId) &&
                (filter.type == null || tx.type == filter.type) &&
                tx.date in filter.from..filter.to
        }
        val income = filtered.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val expense = filtered.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        DashboardUiState(
            accounts = accounts,
            transactions = filtered,
            totalIncome = income,
            totalExpense = expense,
            net = income - expense,
            pendingReviewCount = pendingCount,
            filter = filter,
            isLoading = false
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardUiState())

    fun setAccountFilter(accountId: Long?) {
        filterState.update { it.copy(accountId = accountId) }
    }

    fun setTypeFilter(type: TransactionType?) {
        filterState.update { it.copy(type = type) }
    }

    fun setDateRange(from: Long, to: Long) {
        filterState.update { it.copy(from = from, to = to) }
    }

    fun clearFilters() {
        filterState.update { DashboardFilter() }
    }
}
