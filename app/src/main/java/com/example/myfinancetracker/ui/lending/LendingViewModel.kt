package com.example.myfinancetracker.ui.lending

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myfinancetracker.data.model.LoanEntity
import com.example.myfinancetracker.data.model.LoanType
import com.example.myfinancetracker.data.repository.FinanceRepository
import com.example.myfinancetracker.util.FinanceCalculations
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One person's lending history with you: everything you've lent them or borrowed from them. */
data class LoanPersonGroup(
    val personName: String,
    val loans: List<LoanEntity>,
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
    val repayments = repository.observeRepayments()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val uiState: StateFlow<LendingUiState> = combine(repository.observeLoans(), repository.observeRepayments()) { loans, repayments ->
        buildUiState(loans, repayments)
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LendingUiState())

    private val _errors = MutableSharedFlow<String>()
    val errors: SharedFlow<String> = _errors

    private fun buildUiState(loans: List<LoanEntity>, repayments: List<com.example.myfinancetracker.data.model.LoanRepaymentEntity>): LendingUiState {
        fun remaining(loan: LoanEntity): Double = FinanceCalculations.remainingLoan(loan, repayments)
        val byPerson = loans.groupBy { it.personName }

        val groups = byPerson.map { (person, personLoans) ->
            val lent = personLoans.filter { it.type == LoanType.LEND }.sumOf(::remaining)
            val borrowed = personLoans.filter { it.type == LoanType.BORROW }.sumOf(::remaining)
            LoanPersonGroup(
                personName = person,
                loans = personLoans.sortedByDescending { it.date },
                netBalance = lent - borrowed
            )
        }.sortedByDescending { kotlin.math.abs(it.netBalance) }

        val totalOwedToYou = loans.filter { it.type == LoanType.LEND }.sumOf(::remaining)
        val totalYouOwe = loans.filter { it.type == LoanType.BORROW }.sumOf(::remaining)

        return LendingUiState(groups = groups, totalOwedToYou = totalOwedToYou, totalYouOwe = totalYouOwe, isLoading = false)
    }

    suspend fun getLoan(id: Long): LoanEntity? = repository.getLoan(id)

    fun addLoan(
        personName: String,
        amount: Double,
        type: LoanType,
        date: Long,
        dueDate: Long?,
        note: String?,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            try {
                repository.addLoan(personName, amount, type, date, dueDate, note)
                onDone()
            } catch (e: IllegalArgumentException) {
                _errors.emit(e.message ?: "Could not save this entry")
            }
        }
    }

    fun updateLoan(loan: LoanEntity, onDone: () -> Unit) {
        viewModelScope.launch {
            try {
                repository.updateLoan(loan)
                onDone()
            } catch (e: IllegalArgumentException) {
                _errors.emit(e.message ?: "Could not save this entry")
            }
        }
    }

    fun deleteLoan(loan: LoanEntity, onDone: () -> Unit) {
        viewModelScope.launch {
            repository.deleteLoan(loan)
            onDone()
        }
    }

    fun toggleSettled(loan: LoanEntity) {
        viewModelScope.launch {
            repository.setLoanSettled(loan.id, !loan.isSettled)
        }
    }
}
