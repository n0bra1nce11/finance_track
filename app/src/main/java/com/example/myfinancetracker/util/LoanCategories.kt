package com.example.myfinancetracker.util

/**
 * The two special categories that turn a regular manual entry into a tracked loan: money you
 * handed to someone (LEND, an expense — it still leaves your account) or money someone handed
 * you (BORROW, an income — it still arrives in your account). Transactions tagged with either
 * show up in the Lending screen grouped by person, in addition to the normal transaction list.
 */
object LoanCategories {
    const val LEND = "Lend"
    const val BORROW = "Borrow"

    fun isLoanCategory(category: String?): Boolean = category == LEND || category == BORROW
}
