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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SmsReviewViewModel(private val repository: FinanceRepository) : ViewModel() {

    val savingTransfer = MutableStateFlow(false)

    val pendingItems: StateFlow<List<PendingTransactionEntity>> = repository.observePending()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val accounts: StateFlow<List<AccountEntity>> = repository.observeActiveAccounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _errors = MutableSharedFlow<String>()
    val errors: SharedFlow<String> = _errors

    private val _pasteOutcome = MutableSharedFlow<SmsIngestOutcome>()
    val pasteOutcome: SharedFlow<SmsIngestOutcome> = _pasteOutcome

    /** IDs currently checked in the review list's multi-select mode. Empty means selection mode is off. */
    private val _selectedIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedIds: StateFlow<Set<Long>> = _selectedIds

    fun toggleSelection(id: Long) {
        _selectedIds.update { current ->
            if (id in current) current - id else current + id
        }
    }

    fun selectAll() {
        _selectedIds.value = pendingItems.value.map { it.id }.toSet()
    }

    fun clearSelection() {
        _selectedIds.value = emptySet()
    }

    fun dismissSelected(onDone: () -> Unit) {
        val ids = _selectedIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.dismissPendingBulk(ids)
            _selectedIds.value = emptySet()
            onDone()
        }
    }

    suspend fun getPending(id: Long): PendingTransactionEntity? = repository.getPending(id)
    suspend fun getDuplicateTransaction(id: Long): TransactionEntity? = repository.getTransactionById(id)
    suspend fun suggestCategory(sender: String?, counterparty: String?): String? = repository.suggestCategory(sender, counterparty)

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

    suspend fun pendingTransferCounterparts(pendingId: Long, fromAccountId: Long, toAccountId: Long, amount: Double, date: Long): List<TransactionEntity> = repository.pendingTransferCounterparts(pendingId, fromAccountId, toAccountId, amount, date)

    fun acceptTransfer(pending: PendingTransactionEntity, fromAccountId: Long, toAccountId: Long, amount: Double, date: Long, note: String?, keepOriginalMessage: Boolean, counterpartId: Long?, onDone: () -> Unit) {
        if (savingTransfer.value) return
        savingTransfer.value = true
        viewModelScope.launch {
            try {
                repository.acceptPendingAsTransfer(pending.id, fromAccountId, toAccountId, amount, date, note, keepOriginalMessage, counterpartId)
                onDone()
            } catch (e: IllegalArgumentException) {
                savingTransfer.value = false
                _errors.emit(e.message ?: "Could not save transfer")
            } catch (e: Exception) {
                savingTransfer.value = false
                _errors.emit(e.message ?: "Could not save transfer")
            }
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
