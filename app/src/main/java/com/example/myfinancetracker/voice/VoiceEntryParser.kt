package com.example.myfinancetracker.voice

import com.example.myfinancetracker.data.model.AccountEntity
import com.example.myfinancetracker.data.model.TransactionType

/**
 * Best-effort extraction of a transaction from one spoken sentence, e.g. "add 1000 as income
 * from Laxmi Bank". Same philosophy as SmsParser: never invent a value that isn't there. A
 * field that can't be confidently found stays null, and the caller always routes the result
 * through the manual-entry review form rather than saving it directly — speech recognition and
 * casual phrasing are both much less reliable than a structured bank SMS.
 *
 * Lending/borrowing ("lend 500 to Kiran") is handled by its own dedicated screen, not here —
 * see the Lending tab.
 */
object VoiceEntryParser {

    private val amountRegex = Regex("(\\d[\\d,]*(?:\\.\\d{1,2})?)")

    private val incomeWords = listOf("income", "credited", "credit", "received", "earned", "deposit", "deposited", "salary")
    private val expenseWords = listOf("expense", "spent", "spend", "debited", "debit", "paid", "pay", "cost")

    fun parse(spokenText: String, accounts: List<AccountEntity>): VoiceEntryDraft {
        val text = spokenText.lowercase().trim()
        if (text.isEmpty()) return VoiceEntryDraft()

        val amount = amountRegex.find(text)?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull()

        val type: TransactionType? = when {
            incomeWords.any { text.contains(it) } -> TransactionType.INCOME
            expenseWords.any { text.contains(it) } -> TransactionType.EXPENSE
            else -> null
        }

        val accountId = findMatchingAccount(text, accounts)?.id

        return VoiceEntryDraft(amount = amount, type = type, accountId = accountId)
    }

    private fun findMatchingAccount(text: String, accounts: List<AccountEntity>): AccountEntity? {
        return accounts
            .filter { account ->
                val name = account.name.lowercase().trim()
                val bank = account.bankName?.lowercase()?.trim()
                (name.isNotEmpty() && text.contains(name)) || (!bank.isNullOrEmpty() && text.contains(bank))
            }
            // If more than one account's name/bank name appears in the sentence, trust whichever
            // match is the more specific (longer) one rather than guessing.
            .maxByOrNull { account -> maxOf(account.name.length, account.bankName?.length ?: 0) }
    }
}
