package com.example.myfinancetracker.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A user-defined money source: either a real bank account the user tracks manually/via SMS,
 * or the single built-in Cash account. The app never connects to a bank; [openingBalance] plus
 * recorded transactions is the only source of any displayed balance.
 */
@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val bankName: String? = null,
    val type: AccountType,
    /** Last 4 digits of the account number, used only to help match incoming SMS. Optional. */
    val accountLast4: String? = null,
    /** User-entered starting point. Null means "unknown" — never assume zero silently. */
    val openingBalance: Double? = null,
    val openingBalanceDate: Long? = null,
    /** Soft-hidden instead of deleted when it still has transactions attached. */
    val archived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
