package com.example.myfinancetracker.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A personal IOU — money lent to or borrowed from someone — tracked entirely separately from
 * the account ledger. Deliberately not linked to an [AccountEntity] or [TransactionEntity]:
 * this is a "who owes what" record, not a record of money moving in or out of a specific
 * account, so it never affects account balances or the income/expense totals on the Dashboard.
 */
@Entity(tableName = "loans")
data class LoanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personName: String,
    val amount: Double,
    val type: LoanType,
    val date: Long,
    /** Optional day the money should be paid back; drives the overdue label and reminders. */
    val dueDate: Long? = null,
    val note: String? = null,
    val isSettled: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
