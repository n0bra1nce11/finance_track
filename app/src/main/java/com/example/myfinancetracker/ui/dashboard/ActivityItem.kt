package com.example.myfinancetracker.ui.dashboard

import com.example.myfinancetracker.data.model.TransactionEntity
import com.example.myfinancetracker.data.model.TransferEntity

sealed interface ActivityItem {
    val date: Long
    data class Transaction(val item: TransactionEntity) : ActivityItem { override val date = item.date }
    data class Transfer(val item: TransferEntity) : ActivityItem { override val date = item.date }

    companion object {
        fun merge(transactions: List<TransactionEntity>, transfers: List<TransferEntity>): List<ActivityItem> =
            (transactions.map(::Transaction) + transfers.map(::Transfer)).sortedWith(
                compareByDescending<ActivityItem> { it.date }.thenByDescending {
                    when (it) { is Transaction -> it.item.id; is Transfer -> it.item.id }
                }
            )
    }
}
