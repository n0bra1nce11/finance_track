package com.example.myfinancetracker.util

import com.example.myfinancetracker.data.model.AccountEntity
import com.example.myfinancetracker.data.model.TransactionEntity
import com.example.myfinancetracker.data.model.TransactionType

/**
 * @property balance opening balance plus everything recorded since; null when the user never
 *   entered an opening balance, because assuming zero would invent a number.
 * @property recordedNet income minus expenses over every recorded transaction.
 */
data class AccountBalance(val balance: Double?, val recordedNet: Double)

object AccountBalances {

    /**
     * The opening balance is the amount at the *start* of its date, so only transactions from that
     * day onwards are added. Older ones (e.g. from a 90-day inbox scan) are already part of it.
     */
    fun compute(account: AccountEntity, transactions: List<TransactionEntity>): AccountBalance {
        val own = transactions.filter { it.accountId == account.id }
        val opening = account.openingBalance
        val balance = opening?.let {
            val since = account.openingBalanceDate?.let(DateUtil::startOfDay) ?: Long.MIN_VALUE
            it + own.filter { tx -> tx.date >= since }.sumOf(::signed)
        }
        return AccountBalance(balance = balance, recordedNet = own.sumOf(::signed))
    }

    private fun signed(tx: TransactionEntity): Double =
        if (tx.type == TransactionType.INCOME) tx.amount else -tx.amount
}
