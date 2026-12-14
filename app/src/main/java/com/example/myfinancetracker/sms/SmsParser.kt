package com.example.myfinancetracker.sms

import com.example.myfinancetracker.data.model.ParseConfidence
import com.example.myfinancetracker.data.model.TransactionType
import java.util.Calendar

/**
 * Best-effort extraction of transaction details from a bank SMS. This is intentionally
 * conservative: every bank formats messages differently, so the parser only ever reports what
 * it can clearly find, and the caller is responsible for treating low-confidence or
 * unmatched-account results as "needs review" rather than inserting them straight into the
 * ledger. Nothing here is ever assumed — an unparsed field stays null.
 */
object SmsParser {

    private val otpRegex = Regex("(?i)\\b(otp|one[- ]?time password)\\b")
    private val promoRegex = Regex(
        "(?i)(unsubscribe|% ?off|offer valid|click here|t&c apply|loan offer|cashback offer|" +
            "congratulations you|win free|apply now|limited period offer|pre-?approved)"
    )
    private val balanceOnlyRegex = Regex("(?i)\\b(available balance|avl bal|a/?c balance is)\\b")

    private val debitRegex = Regex(
        "(?i)\\b(debited|debit of|spent|paid|withdrawn|purchase of|deducted|payment of)\\b"
    )
    private val creditRegex = Regex(
        "(?i)\\b(credited|credit of|received|deposited|refund of|credited with)\\b"
    )

    private val amountRegex = Regex("(?i)(?:rs\\.?|inr|₹)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)")

    private val dateRegexNumeric = Regex("\\b([0-3]?[0-9])[-/]([0-1]?[0-9])[-/]([0-9]{2,4})\\b")
    private val dateRegexTextMonth = Regex(
        "(?i)\\b([0-3]?[0-9])[- ](jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*[- ]?(\\d{2,4})?\\b"
    )

    private val referenceRegex = Regex(
        "(?i)(?:ref(?:erence)?\\.?\\s*(?:no\\.?|number)?|txn\\s*id\\.?|upi\\s*ref\\s*no\\.?)[:\\s-]*([A-Za-z0-9]{4,})"
    )

    private val accountLast4Regex = Regex(
        "(?i)a/?c(?:count)?\\.?\\s*(?:no\\.?)?\\s*(?:[xX*]{2,}|ending)?\\s*(\\d{3,6})\\b"
    )

    private val merchantAfterAt = Regex("(?i)\\bat\\s+([A-Za-z0-9&._' -]{2,40}?)(?:\\s+on\\b|\\s+ref\\b|[.,]|$)")
    private val merchantAfterTo = Regex("(?i)\\bto\\s+([A-Za-z0-9&._' -]{2,40}?)(?:\\s+on\\b|\\s+ref\\b|[.,]|$)")
    private val merchantAfterFrom = Regex("(?i)\\bfrom\\s+([A-Za-z0-9&._' -]{2,40}?)(?:\\s+on\\b|\\s+ref\\b|[.,]|$)")

    /**
     * Returns null when the message clearly is not a transaction alert (OTP, promotional,
     * balance-only). Never guesses a transaction out of ambiguous text.
     */
    fun parse(body: String, receivedAt: Long): ParsedSms? {
        if (otpRegex.containsMatchIn(body)) return null
        if (promoRegex.containsMatchIn(body)) return null

        val isDebit = debitRegex.containsMatchIn(body)
        val isCredit = creditRegex.containsMatchIn(body)

        if (!isDebit && !isCredit) {
            // No clear transaction verb at all — most likely a balance-only alert or unrelated text.
            return null
        }
        if (balanceOnlyRegex.containsMatchIn(body) && !isDebit && !isCredit) return null

        val type = when {
            isDebit && !isCredit -> TransactionType.EXPENSE
            isCredit && !isDebit -> TransactionType.INCOME
            else -> null // both matched -> ambiguous, let caller route to review with type unset
        }

        val amount = amountRegex.find(body)?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull()
        if (amount == null) return null // can't act on a transaction with no amount

        val explicitDate = parseDate(body, receivedAt)
        val referenceId = referenceRegex.find(body)?.groupValues?.get(1)
        val accountLast4 = accountLast4Regex.find(body)?.groupValues?.get(1)
        val counterparty = extractCounterparty(body, type)

        val confidence = if (type != null && explicitDate != null) {
            ParseConfidence.HIGH
        } else {
            ParseConfidence.LOW
        }

        return ParsedSms(
            type = type,
            amount = amount,
            explicitDate = explicitDate,
            referenceId = referenceId,
            counterparty = counterparty,
            accountLast4 = accountLast4,
            confidence = confidence
        )
    }

    private fun extractCounterparty(body: String, type: TransactionType?): String? {
        val match = when (type) {
            TransactionType.EXPENSE -> merchantAfterAt.find(body) ?: merchantAfterTo.find(body)
            TransactionType.INCOME -> merchantAfterFrom.find(body)
            null -> null
        }
        return match?.groupValues?.get(1)?.trim()?.takeIf { it.isNotBlank() }
    }

    private fun parseDate(body: String, receivedAt: Long): Long? {
        dateRegexNumeric.find(body)?.let { m ->
            val day = m.groupValues[1].toIntOrNull()
            val month = m.groupValues[2].toIntOrNull()
            var year = m.groupValues[3].toIntOrNull()
            if (day != null && month != null && year != null && day in 1..31 && month in 1..12) {
                if (year < 100) year += 2000
                toEpochMillis(year, month, day)?.let { return it }
            }
        }
        dateRegexTextMonth.find(body)?.let { m ->
            val day = m.groupValues[1].toIntOrNull()
            val monthName = m.groupValues[2]
            val yearRaw = m.groupValues[3].toIntOrNull()
            val month = monthIndexFromName(monthName)
            if (day != null && month != null) {
                val calNow = Calendar.getInstance()
                var year = yearRaw ?: calNow.get(Calendar.YEAR)
                if (year < 100) year += 2000
                toEpochMillis(year, month, day)?.let { return it }
            }
        }
        return null
    }

    private fun monthIndexFromName(name: String): Int? {
        val months = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
        val idx = months.indexOf(name.lowercase().take(3))
        return if (idx >= 0) idx + 1 else null
    }

    private fun toEpochMillis(year: Int, month: Int, day: Int): Long? {
        return try {
            val cal = Calendar.getInstance()
            cal.clear()
            cal.set(year, month - 1, day, 0, 0, 0)
            val now = System.currentTimeMillis()
            val millis = cal.timeInMillis
            // Reject obviously wrong dates (far future / implausibly old) rather than trusting junk.
            if (millis > now + 24L * 60 * 60 * 1000 || year < 2000) null else millis
        } catch (e: Exception) {
            null
        }
    }
}
