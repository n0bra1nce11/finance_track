package com.example.myfinancetracker.ui.lending

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myfinancetracker.data.model.TransactionEntity
import com.example.myfinancetracker.data.repository.FinanceRepository
import com.example.myfinancetracker.util.LoanCategories
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One person's lending history with you: everything you've lent them or borrowed from them. */
data class LoanPersonGroup(
    val personName: String,
    val transactions: List<TransactionEntity>,
    /** Positive: net amount they still owe you. Negative: net amount you still owe them. */
    val netBalance: Double
)

data class LendingUiState(
    val groups: List<LoanPersonGroup> = emptyList(),
    val totalOwedToYou: Double = 0.0,
    val totalYouOwe: Double = 0.0,
    val isLoading: Boolean = true
)

class LendingViewModel(private val repository: FinanceRepository) : ViewModel() {

    val uiState: StateFlow<LendingUiState> = repository.observeLoans()
        .map { loans -> buildUiState(loans) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LendingUiState())

    private fun buildUiState(loans: List<TransactionEntity>): LendingUiState {
        val byPerson = loans.groupBy { it.counterparty?.trim()?.takeIf(String::isNotEmpty) ?: "Unknown" }

        val groups = byPerson.map { (person, txs) ->
            val lent = txs.filter { it.category == LoanCategories.LEND && !it.isSettled }.sumOf { it.amount }
            val borrowed = txs.filter { it.category == LoanCategories.BORROW && !it.isSettled }.sumOf { it.amount }
            LoanPersonGroup(
                personName = person,
                transactions = txs.sortedByDescending { it.date },
                netBalance = lent - borrowed
            )
        }.sortedByDescending { kotlin.math.abs(it.netBalance) }

        val totalOwedToYou = loans.filter { it.category == LoanCategories.LEND && !it.isSettled }.sumOf { it.amount }
        val totalYouOwe = loans.filter { it.category == LoanCategories.BORROW && !it.isSettled }.sumOf { it.amount }

        return LendingUiState(groups = groups, totalOwedToYou = totalOwedToYou, totalYouOwe = totalYouOwe, isLoading = false)
    }

    fun toggleSettled(transaction: TransactionEntity) {
        viewModelScope.launch {
            repository.setLoanSettled(transaction.id, !transaction.isSettled)
        }
    }
}
