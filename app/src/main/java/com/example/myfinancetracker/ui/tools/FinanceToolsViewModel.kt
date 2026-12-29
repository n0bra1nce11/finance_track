package com.example.myfinancetracker.ui.tools

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myfinancetracker.data.model.*
import com.example.myfinancetracker.data.repository.FinanceRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FinanceToolsViewModel(private val repository: FinanceRepository) : ViewModel() {
    val accounts = repository.observeAllAccounts().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val transactions = repository.observeAllTransactions().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val loans = repository.observeLoans().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val transfers = repository.observeTransfers().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val repayments = repository.observeRepayments().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val budgets = repository.observeBudgets().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val recurring = repository.observeRecurring().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val reconciliations = repository.observeReconciliations().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val rules = repository.observeRules().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message
    fun clearMessage() { _message.value = null }

    private fun action(success: String, onDone: () -> Unit = {}, block: suspend () -> Unit) = viewModelScope.launch {
        try { block(); onDone(); _message.value = success }
        catch (e: Exception) { _message.value = e.message ?: "Could not complete the action" }
    }

    fun saveTransfer(item: TransferEntity, onSaved: () -> Unit = {}) = action("Transfer saved", onSaved) { repository.saveTransfer(item) }
    fun deleteTransfer(item: TransferEntity) = action("Transfer deleted") { repository.deleteTransfer(item) }
    fun saveRepayment(item: LoanRepaymentEntity, onSaved: () -> Unit = {}) = action("Repayment saved", onSaved) { repository.saveRepayment(item) }
    fun deleteRepayment(item: LoanRepaymentEntity) = action("Repayment deleted") { repository.deleteRepayment(item) }
    fun saveBudget(item: CategoryBudgetEntity, onSaved: () -> Unit = {}) = action("Budget saved", onSaved) { repository.saveBudget(item) }
    fun deleteBudget(item: CategoryBudgetEntity) = action("Budget deleted") { repository.deleteBudget(item) }
    fun saveRecurring(item: RecurringTemplateEntity, onSaved: () -> Unit = {}) = action("Schedule saved", onSaved) { repository.saveRecurring(item) }
    fun deleteRecurring(item: RecurringTemplateEntity) = action("Schedule deleted") { repository.deleteRecurring(item) }
    fun resolveRecurring(item: RecurringTemplateEntity, confirm: Boolean) = action(if (confirm) "Transaction added" else "Occurrence skipped") {
        repository.resolveRecurring(item, confirm)
    }
    fun reconcile(accountId: Long, date: Long, balance: Double, adjust: Boolean) = action("Comparison saved") {
        repository.reconcile(accountId, date, balance, adjust)
    }
    fun saveRule(item: CategoryRuleEntity, onSaved: () -> Unit = {}) = action("Rule saved", onSaved) { repository.saveRule(item) }
    fun deleteRule(item: CategoryRuleEntity) = action("Rule deleted") { repository.deleteRule(item) }
}
