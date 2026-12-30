package com.example.myfinancetracker.ui.accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myfinancetracker.data.model.AccountEntity
import com.example.myfinancetracker.data.model.AccountType
import com.example.myfinancetracker.data.repository.FinanceRepository
import com.example.myfinancetracker.util.AccountBalance
import com.example.myfinancetracker.util.AccountBalances
import com.example.myfinancetracker.util.AccountTotals
import com.example.myfinancetracker.util.AccountTotal
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AccountsViewModel(private val repository: FinanceRepository) : ViewModel() {

    val accounts: StateFlow<List<AccountEntity>> = repository.observeAllAccounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Calculated balance per account id. */
    val balances: StateFlow<Map<Long, AccountBalance>> =
        combine(repository.observeAllAccounts(), repository.observeAllTransactions(), repository.observeTransfers()) { accounts, transactions, transfers ->
            accounts.associate { it.id to AccountBalances.compute(it, transactions, transfers) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val total: StateFlow<AccountTotal> = combine(accounts, balances) { items, values ->
        AccountTotals.compute(items, values)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AccountTotal(null, 0))

    private val _errors = MutableSharedFlow<String>()
    val errors: SharedFlow<String> = _errors

    suspend fun transactionCount(accountId: Long): Int = repository.transactionCountForAccount(accountId)
    suspend fun identifierPatterns(accountId: Long): List<String> = repository.getIdentifierPatterns(accountId)
    suspend fun getAccount(id: Long): AccountEntity? =
        accounts.value.firstOrNull { it.id == id } ?: repository.getAccountById(id)

    fun createAccount(
        name: String,
        bankName: String?,
        accountLast4: String?,
        openingBalance: Double?,
        openingBalanceDate: Long?,
        smsPatterns: List<String>,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            try {
                repository.createAccount(name, bankName, AccountType.BANK, accountLast4, openingBalance, openingBalanceDate, smsPatterns)
                onDone()
            } catch (e: IllegalArgumentException) {
                _errors.emit(e.message ?: "Could not create account")
            }
        }
    }

    fun updateAccount(account: AccountEntity, smsPatterns: List<String>, onDone: () -> Unit) {
        viewModelScope.launch {
            try {
                repository.updateAccount(account, smsPatterns)
                onDone()
            } catch (e: IllegalArgumentException) {
                _errors.emit(e.message ?: "Could not update account")
            }
        }
    }

    fun archiveAccount(account: AccountEntity) {
        viewModelScope.launch { repository.archiveAccount(account) }
    }

    fun unarchiveAccount(account: AccountEntity) {
        viewModelScope.launch { repository.unarchiveAccount(account) }
    }

    fun deleteAccountPermanently(account: AccountEntity, onDone: () -> Unit) {
        viewModelScope.launch {
            try {
                repository.deleteAccountPermanently(account)
                onDone()
            } catch (e: IllegalArgumentException) {
                _errors.emit(e.message ?: "Could not delete account")
            }
        }
    }
}
