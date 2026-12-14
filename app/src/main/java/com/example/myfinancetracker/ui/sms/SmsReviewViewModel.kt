package com.example.myfinancetracker.ui.sms

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myfinancetracker.data.model.AccountEntity
import com.example.myfinancetracker.data.model.PendingTransactionEntity
import com.example.myfinancetracker.data.model.TransactionEntity
import com.example.myfinancetracker.data.model.TransactionType
import com.example.myfinancetracker.data.repository.FinanceRepository
import com.example.myfinancetracker.data.repository.SmsIngestOutcome
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SmsReviewViewModel(private val repository: FinanceRepository) : ViewModel() {

    val pendingItems: StateFlow<List<PendingTransactionEntity>> = repository.observePending()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val accounts: StateFlow<List<AccountEntity>> = repository.observeActiveAccounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _errors = MutableSharedFlow<String>()
    val errors: SharedFlow<String> = _errors

    private val _pasteOutcome = MutableSharedFlow<SmsIngestOutcome>()
    val pasteOutcome: SharedFlow<SmsIngestOutcome> = _pasteOutcome

    suspend fun getPending(id: Long): PendingTransactionEntity? = repository.getPending(id)
    suspend fun getDuplicateTransaction(id: Long): TransactionEntity? = repository.getTransactionById(id)

    fun accept(
        pending: PendingTransactionEntity,
        accountId: Long,
        amount: Double,
        type: TransactionType,
        date: Long,
        category: String?,
        note: String?,
        keepOriginalMessage: Boolean,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            try {
                repository.acceptPending(pending, accountId, amount, type, date, category, note, keepOriginalMessage)
                onDone()
            } catch (e: IllegalArgumentException) {
                _errors.emit(e.message ?: "Could not save this transaction")
            }
        }
    }

    fun dismiss(pending: PendingTransactionEntity, onDone: () -> Unit) {
        viewModelScope.launch {
            repository.dismissPending(pending)
            onDone()
        }
    }

    /** Used by the "paste a message" fallback screen; sender is optional/free text. */
    fun submitPastedMessage(sender: String, body: String) {
        viewModelScope.launch {
            val outcome = repository.processIncomingSms(sender, body, System.currentTimeMillis())
            _pasteOutcome.emit(outcome)
        }
    }
}
