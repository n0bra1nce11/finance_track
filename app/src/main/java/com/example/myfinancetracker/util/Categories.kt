package com.example.myfinancetracker.util

import com.example.myfinancetracker.data.model.TransactionType

/** Suggested categories shown as quick-pick chips. The note/category fields stay free text. */
object Categories {
    val expense = listOf(
        "Food", "Transport", "Shopping", "Bills", "Rent", "Health", "Entertainment",
        LoanCategories.LEND, "Other"
    )
    val income = listOf(
        "Salary", "Business", "Transfer", "Interest", "Gift", "Refund",
        LoanCategories.BORROW, "Other"
    )

    fun suggestionsFor(type: TransactionType): List<String> = when (type) {
        TransactionType.EXPENSE -> expense
        TransactionType.INCOME -> income
    }
}
