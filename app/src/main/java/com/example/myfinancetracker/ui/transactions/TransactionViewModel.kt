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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TransactionViewModel(private val repository: FinanceRepository) : ViewModel() {

    val accounts: StateFlow<List<AccountEntity>> = repository.observeActiveAccounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val converting = MutableStateFlow(false)

    private val _errors = MutableSharedFlow<String>()
    val errors: SharedFlow<String> = _errors

    suspend fun loadTransaction(id: Long): TransactionEntity? = repository.getTransaction(id)
    suspend fun transferCounterparts(id: Long): List<TransactionEntity> = repository.transferCounterparts(id)

    fun convertToTransfer(transactionId: Long, otherAccountId: Long, counterpartId: Long?, onDone: () -> Unit) {
        if (converting.value) return
        converting.value = true
        viewModelScope.launch {
            try { repository.convertTransactionToTransfer(transactionId, otherAccountId, counterpartId); onDone() }
            catch (e: Exception) { converting.value = false; _errors.emit(e.message ?: "Could not convert transaction") }
        }
    }

    fun addManual(
        accountId: Long,
        amount: Double,
        type: TransactionType,
        date: Long,
        category: String?,
        note: String?,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            try {
                repository.addManualTransaction(accountId, amount, type, date, category, note)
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
