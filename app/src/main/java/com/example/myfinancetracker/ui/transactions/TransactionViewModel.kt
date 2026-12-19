package com.example.myfinancetracker.ui.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myfinancetracker.data.model.AccountEntity
import com.example.myfinancetracker.data.model.TransactionEntity
import com.example.myfinancetracker.data.model.TransactionType
import com.example.myfinancetracker.data.repository.FinanceRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TransactionViewModel(private val repository: FinanceRepository) : ViewModel() {

    val accounts: StateFlow<List<AccountEntity>> = repository.observeActiveAccounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _errors = MutableSharedFlow<String>()
    val errors: SharedFlow<String> = _errors

    suspend fun loadTransaction(id: Long): TransactionEntity? = repository.getTransaction(id)

    fun addManual(
        accountId: Long,
        amount: Double,
        type: TransactionType,
        date: Long,
        category: String?,
        note: String?,
        personName: String? = null,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            try {
                repository.addManualTransaction(accountId, amount, type, date, category, note, personName)
                onDone()
            } catch (e: IllegalArgumentException) {
                _errors.emit(e.message ?: "Could not save transaction")
            }
        }
    }

    fun updateTransaction(transaction: TransactionEntity, onDone: () -> Unit) {
        viewModelScope.launch {
            try {
                repository.updateTransaction(transaction)
                onDone()
            } catch (e: IllegalArgumentException) {
                _errors.emit(e.message ?: "Could not save transaction")
            }
        }
    }

    fun deleteTransaction(transaction: TransactionEntity, onDone: () -> Unit) {
        viewModelScope.launch {
            repository.deleteTransaction(transaction)
            onDone()
        }
    }
}
