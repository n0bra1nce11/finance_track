package com.example.myfinancetracker.util

import com.example.myfinancetracker.data.model.AccountEntity
import com.example.myfinancetracker.data.model.TransactionEntity
import com.example.myfinancetracker.data.model.TransactionType
import com.example.myfinancetracker.data.model.TransferEntity

/**
 * @property balance opening balance plus everything recorded since; null when the user never
 *   entered an opening balance, because assuming zero would invent a number.
 * @property recordedNet income minus expenses plus transfers over all recorded activity.
 */
data class AccountBalance(val balance: Double?, val recordedNet: Double)

object AccountBalances {

    /**
     * The opening balance is the amount at the *start* of its date, so only transactions from that
     * day onwards are added. Older ones (e.g. from a 90-day inbox scan) are already part of it.
     */
    fun compute(account: AccountEntity, transactions: List<TransactionEntity>, transfers: List<TransferEntity> = emptyList()): AccountBalance {
        val own = transactions.filter { it.accountId == account.id }
        val movements = transfers.sumOf { transfer ->
            val signed = when (account.id) {
                transfer.fromAccountId -> -transfer.amount
                transfer.toAccountId -> transfer.amount
                else -> 0.0
            }
            signed
        }
        val opening = account.openingBalance
        val balance = opening?.let {
            val since = account.openingBalanceDate?.let(DateUtil::startOfDay) ?: Long.MIN_VALUE
            it + own.filter { tx -> tx.date >= since }.sumOf(::signed) + transfers.filter { transfer -> transfer.date >= since }.sumOf { transfer ->
                when (account.id) {
                    transfer.fromAccountId -> -transfer.amount
                    transfer.toAccountId -> transfer.amount
                    else -> 0.0
                }
            }
        }
        return AccountBalance(balance = balance, recordedNet = own.sumOf(::signed) + movements)
    }

    private fun signed(tx: TransactionEntity): Double =
        if (tx.type == TransactionType.INCOME) tx.amount else -tx.amount
}
