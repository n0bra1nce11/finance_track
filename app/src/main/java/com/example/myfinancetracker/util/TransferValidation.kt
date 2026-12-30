package com.example.myfinancetracker.util

import com.example.myfinancetracker.data.model.AccountEntity
import com.example.myfinancetracker.data.model.TransferEntity

object TransferValidation {
    fun validate(item: TransferEntity, from: AccountEntity?, to: AccountEntity?, previous: TransferEntity?) {
        require(item.amount.isFinite() && item.amount > 0.0) { "Enter an amount greater than zero" }
        require(item.fromAccountId != item.toAccountId) { "Choose two different accounts" }
        require(from != null && to != null) { "An account no longer exists" }
        require(item.id == 0L || previous != null) { "Transfer no longer exists" }
        require(!from.archived || previous?.fromAccountId == from.id) { "Choose an active source account" }
        require(!to.archived || previous?.toAccountId == to.id) { "Choose an active destination account" }
    }
}
