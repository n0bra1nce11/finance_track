package com.example.myfinancetracker.sms

import com.example.myfinancetracker.data.model.ParseConfidence
import com.example.myfinancetracker.data.model.TransactionType

/**
 * Result of [SmsParser.parse] for a message that looks like a real transaction. The parser
 * never fabricates a value: a null field means "not found in the text", and the review screen
 * must ask the user to fill it in rather than guessing.
 */
data class ParsedSms(
    val type: TransactionType?,
    val amount: Double?,
    /** Null when no explicit date was found in the text; caller falls back to the SMS timestamp. */
    val explicitDate: Long?,
    val referenceId: String?,
    val counterparty: String?,
    val accountLast4: String?,
    val confidence: ParseConfidence
)
