package com.example.myfinancetracker.ui.dashboard

import com.example.myfinancetracker.data.model.TransactionEntity
import com.example.myfinancetracker.data.model.TransactionType
import com.example.myfinancetracker.util.DateUtil

enum class Period(val label: String) {
    THIS_MONTH("This month"),
    LAST_MONTH("Last month"),
    LAST_3_MONTHS("Last 3 months"),
    ALL_TIME("All time");

    fun contains(date: Long, now: Long): Boolean = when (this) {
        THIS_MONTH -> date >= DateUtil.startOfMonthsAgo(0, now) && date < DateUtil.startOfMonthsAgo(-1, now)
        LAST_MONTH -> date >= DateUtil.startOfMonthsAgo(1, now) && date < DateUtil.startOfMonthsAgo(0, now)
        LAST_3_MONTHS -> date >= DateUtil.startOfMonthsAgo(2, now) && date < DateUtil.startOfMonthsAgo(-1, now)
        ALL_TIME -> true
    }
}

data class TransactionFilter(
    val accountId: Long? = null,
    val type: TransactionType? = null,
    val period: Period = Period.THIS_MONTH,
    val query: String = ""
) {
    val isSearching: Boolean get() = query.isNotBlank()

    /**
     * A search looks through every date and ignores [period]: people search for something precisely
     * because they don't remember when it was. Each word typed must appear somewhere in the entry.
     */
    fun apply(
        transactions: List<TransactionEntity>,
        accountNames: Map<Long, String>,
        now: Long = DateUtil.now()
    ): List<TransactionEntity> {
        val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return transactions.filter { tx ->
            (accountId == null || tx.accountId == accountId) &&
                (type == null || tx.type == type) &&
                if (words.isEmpty()) period.contains(tx.date, now) else matches(tx, accountNames, words)
        }
    }

    private fun matches(tx: TransactionEntity, accountNames: Map<Long, String>, words: List<String>): Boolean {
        val text = listOfNotNull(tx.category, tx.note, tx.counterparty, tx.referenceId, accountNames[tx.accountId])
            .joinToString("\n").lowercase()
        return words.all { it in text }
    }
}
