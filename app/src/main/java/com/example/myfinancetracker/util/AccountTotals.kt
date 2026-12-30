package com.example.myfinancetracker.util

import com.example.myfinancetracker.data.model.AccountEntity

data class AccountTotal(val knownTotal: Double?, val missingCount: Int)

object AccountTotals {
    fun compute(accounts: List<AccountEntity>, balances: Map<Long, AccountBalance>): AccountTotal {
        val active = accounts.filterNot { it.archived }
        val known = active.mapNotNull { balances[it.id]?.balance }
        return AccountTotal(known.takeIf { it.isNotEmpty() }?.sum(), active.size - known.size)
    }
}
