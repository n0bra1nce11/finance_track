package com.example.myfinancetracker.util

import com.example.myfinancetracker.data.model.LoanEntity
import com.example.myfinancetracker.data.model.LoanRepaymentEntity
import com.example.myfinancetracker.data.model.TransactionEntity
import com.example.myfinancetracker.data.model.TransactionType

object FinanceCalculations {
    fun remainingLoan(loan: LoanEntity, repayments: List<LoanRepaymentEntity>): Double =
        if (loan.isSettled) 0.0 else (loan.amount - repayments.filter { it.loanId == loan.id }.sumOf { it.amount }).coerceAtLeast(0.0)

    fun spentThisMonth(category: String, transactions: List<TransactionEntity>, now: Long = DateUtil.now()): Double {
        val start = DateUtil.startOfMonth(now)
        val end = DateUtil.startOfMonthsAgo(-1, now)
        return transactions.filter {
            it.type == TransactionType.EXPENSE && it.date >= start && it.date < end && it.category.equals(category, ignoreCase = true)
        }.sumOf { it.amount }
    }
}
