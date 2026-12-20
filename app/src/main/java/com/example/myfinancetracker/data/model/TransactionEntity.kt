package com.example.myfinancetracker.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A single ledger entry, either entered manually or confirmed from an SMS. [amount] is always
 * stored positive; [type] decides whether it added to or subtracted from the account.
 *
 * Only extracted fields are kept here. The original SMS text is NOT persisted on this row
 * ([originalMessage] stays null) unless the user explicitly chose "Keep original message" on
 * the review screen.
 */
@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("accountId"), Index("date"), Index("dedupeHash")]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,
    val amount: Double,
    val type: TransactionType,
    val date: Long,
    val category: String? = null,
    val note: String? = null,
    val source: TransactionSource,
    val referenceId: String? = null,
    val counterparty: String? = null,
    val smsSender: String? = null,
    /** Fingerprint used for duplicate detection; see DedupeUtil. */
    val dedupeHash: String,
    val originalMessage: String? = null,
    /**
     * Unused leftover from an earlier design where lending was a transaction category; lending
     * now lives entirely in its own `loans` table (see [LoanEntity]). Kept rather than dropped
     * via a risky column-removal migration — always false for every row written today.
     */
    val isSettled: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
