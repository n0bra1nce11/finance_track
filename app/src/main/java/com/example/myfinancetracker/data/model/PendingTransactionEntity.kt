package com.example.myfinancetracker.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A parsed SMS waiting for the user to confirm or correct it before it becomes a real
 * [TransactionEntity]. This row temporarily holds [rawMessageBody] so the review screen can
 * show the original text next to the parsed fields — it is deleted as soon as the user
 * resolves the item (accepts, corrects, or dismisses it), and the raw text is never copied
 * into the permanent transaction unless the user opts in on the review screen.
 */
@Entity(tableName = "pending_transactions")
data class PendingTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val detectedAt: Long = System.currentTimeMillis(),
    val suggestedAccountId: Long? = null,
    val amount: Double? = null,
    val type: TransactionType? = null,
    val date: Long? = null,
    val referenceId: String? = null,
    val counterparty: String? = null,
    val smsSender: String? = null,
    val rawMessageBody: String,
    val confidence: ParseConfidence,
    val dedupeHash: String?,
    /** Set when DedupeUtil found a close match already in the ledger, for the review UI to flag. */
    val possibleDuplicateOfTransactionId: Long? = null,
    val status: PendingStatus = PendingStatus.PENDING
)
