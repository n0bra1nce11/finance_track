package com.example.myfinancetracker.util

import com.example.myfinancetracker.data.model.TransactionEntity
import com.example.myfinancetracker.data.model.PendingTransactionEntity
import com.example.myfinancetracker.data.model.TransactionType
import com.example.myfinancetracker.data.model.TransferEntity
import kotlin.math.abs

object TransferConversion {
    fun pendingCounterpartCandidates(pending: PendingTransactionEntity, fromAccountId: Long, toAccountId: Long, amount: Double, date: Long, transactions: List<TransactionEntity>): List<TransactionEntity> {
        val oppositeAccountAndType = when {
            pending.suggestedAccountId == fromAccountId && pending.type == TransactionType.EXPENSE -> toAccountId to TransactionType.INCOME
            pending.suggestedAccountId == toAccountId && pending.type == TransactionType.INCOME -> fromAccountId to TransactionType.EXPENSE
            else -> return emptyList()
        }
        return transactions.filter {
            it.accountId == oppositeAccountAndType.first && it.type == oppositeAccountAndType.second &&
                it.amount == amount && abs(it.date - date) <= 7L * 24 * 60 * 60 * 1000
        }
    }

    fun counterpartCandidates(transaction: TransactionEntity, transactions: List<TransactionEntity>): List<TransactionEntity> =
        transactions.filter { other ->
            other.id != transaction.id && other.accountId != transaction.accountId &&
                other.type != transaction.type && other.amount == transaction.amount &&
                abs(other.date - transaction.date) <= 7L * 24 * 60 * 60 * 1000
        }

    fun transfer(transaction: TransactionEntity, otherAccountId: Long): TransferEntity {
        require(otherAccountId != transaction.accountId) { "Choose another account" }
        return TransferEntity(
            fromAccountId = if (transaction.type == TransactionType.EXPENSE) transaction.accountId else otherAccountId,
            toAccountId = if (transaction.type == TransactionType.EXPENSE) otherAccountId else transaction.accountId,
            amount = transaction.amount,
            date = transaction.date,
            note = listOfNotNull(
                transaction.note,
                transaction.referenceId?.let { "Reference: $it" },
                transaction.counterparty?.let { "Counterparty: $it" },
                transaction.originalMessage
            ).joinToString("\n").ifBlank { null }
        )
    }
}
