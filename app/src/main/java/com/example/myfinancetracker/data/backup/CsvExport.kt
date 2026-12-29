package com.example.myfinancetracker.data.backup

import com.example.myfinancetracker.data.model.AccountEntity
import com.example.myfinancetracker.data.model.TransactionEntity
import com.example.myfinancetracker.data.model.TransferEntity
import com.example.myfinancetracker.util.DateUtil
import java.util.Locale

/** A spreadsheet-safe export, deliberately excluding original SMS text and pending messages. */
object CsvExport {
    fun encode(accounts: List<AccountEntity>, transactions: List<TransactionEntity>, transfers: List<TransferEntity>): String {
        val names = accounts.associate { it.id to it.name }
        val header = listOf("Date", "Kind", "Account", "To account", "Amount", "Category", "Note", "Source", "Counterparty", "Reference")
        val rows = transactions.map { tx ->
            tx.date to listOf(DateUtil.formatDate(tx.date), tx.type.name, names[tx.accountId].orEmpty(), "",
                String.format(Locale.ROOT, "%.2f", tx.amount), tx.category.orEmpty(), tx.note.orEmpty(), tx.source.name,
                tx.counterparty.orEmpty(), tx.referenceId.orEmpty())
        } + transfers.map { transfer ->
            transfer.date to listOf(DateUtil.formatDate(transfer.date), "TRANSFER", names[transfer.fromAccountId].orEmpty(),
                names[transfer.toAccountId].orEmpty(), String.format(Locale.ROOT, "%.2f", transfer.amount), "",
                transfer.note.orEmpty(), "MANUAL", "", "")
        }
        return (listOf(header) + rows.sortedByDescending { it.first }.map { it.second })
            .joinToString("\r\n", postfix = "\r\n") { row -> row.joinToString(",") { cell -> escape(cell) } }
    }

    private fun escape(value: String): String {
        val safe = if (value.trimStart().firstOrNull() in listOf('=', '+', '-', '@')) "'$value" else value
        return "\"${safe.replace("\"", "\"\"")}\""
    }
}
