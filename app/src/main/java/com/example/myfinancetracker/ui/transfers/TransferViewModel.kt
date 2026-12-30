package com.example.myfinancetracker.ui.transfers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myfinancetracker.data.model.TransferEntity
import com.example.myfinancetracker.data.repository.FinanceRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TransferViewModel(private val repository: FinanceRepository) : ViewModel() {
    val accounts = repository.observeAllAccounts().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val transfers = repository.observeTransfers().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val error = MutableStateFlow<String?>(null)
    val saving = MutableStateFlow(false)

    fun clearError() { error.value = null }

    fun save(item: TransferEntity, onDone: () -> Unit) {
        if (saving.value) return
        saving.value = true
        viewModelScope.launch {
            try { repository.saveTransfer(item); onDone() }
            catch (e: Exception) { error.value = e.message ?: "Could not save transfer"; saving.value = false }
        }
    }

    fun delete(item: TransferEntity, onDone: () -> Unit) {
        viewModelScope.launch {
            try { repository.deleteTransfer(item); onDone() }
            catch (e: Exception) { error.value = e.message ?: "Could not delete transfer" }
        }
    }
}
