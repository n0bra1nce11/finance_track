package com.example.myfinancetracker.sms

import com.example.myfinancetracker.data.model.TransactionType
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Duplicate detection for SMS-derived transactions.
 *
 * How it works (shown to the user in-app, see SmsReviewScreen): a fingerprint is built from
 * the sender, direction, amount, calendar day, and bank reference number (when present). Two
 * messages that produce the same fingerprint are treated as the same transaction. Banks often
 * resend a confirmation SMS, or a user may paste the same message twice — this catches both.
 * It is a heuristic, not a guarantee: if a bank omits a reference number and sends two
 * genuinely different transactions for the same amount on the same day, they will look like a
 * duplicate and the review screen will ask the user to resolve it rather than silently merging.
 */
object DedupeUtil {

    fun fingerprint(
        senderOrAccountKey: String,
        type: TransactionType?,
        amount: Double?,
        dateMillis: Long?,
        referenceId: String?
    ): String {
        val dayBucket = dateMillis?.let { it / TimeUnit.DAYS.toMillis(1) } ?: "?"
        val amountKey = amount?.let { String.format("%.2f", it) } ?: "?"
        val refKey = referenceId?.trim()?.lowercase().orEmpty()
        val raw = "${senderOrAccountKey.lowercase()}|${type?.name.orEmpty()}|$amountKey|$dayBucket|$refKey"
        return sha256(raw)
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
}
