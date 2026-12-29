package com.example.myfinancetracker

import com.example.myfinancetracker.data.model.LoanEntity
import com.example.myfinancetracker.data.model.LoanRepaymentEntity
import com.example.myfinancetracker.data.model.LoanType
import com.example.myfinancetracker.data.model.TransactionType
import com.example.myfinancetracker.util.FinanceCalculations
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class FinanceCalculationsTest {
    @get:Rule val nepalTime = NepalTimeRule()

    @Test fun partialRepaymentsReduceOnlyTheirLoan() {
        val loan = LoanEntity(id = 1, personName = "Kiran", amount = 1000.0, type = LoanType.LEND, date = at(2026, 12, 1))
        val repayments = listOf(
            LoanRepaymentEntity(id = 1, loanId = 1, amount = 300.0, date = at(2026, 12, 2)),
            LoanRepaymentEntity(id = 2, loanId = 1, amount = 200.0, date = at(2026, 12, 3)),
            LoanRepaymentEntity(id = 3, loanId = 2, amount = 100.0, date = at(2026, 12, 3))
        )
        assertEquals(500.0, FinanceCalculations.remainingLoan(loan, repayments), 0.001)
        assertEquals(0.0, FinanceCalculations.remainingLoan(loan.copy(isSettled = true), repayments), 0.001)
    }

    @Test fun budgetCountsOnlyExpensesInCurrentCalendarMonth() {
        val now = at(2026, 12, 15)
        val entries = listOf(
            tx(id = 1, date = at(2026, 12, 1), category = "Food", amount = 300.0),
            tx(id = 2, date = at(2026, 12, 10), category = "food", amount = 450.0),
            tx(id = 3, date = at(2026, 11, 30), category = "Food", amount = 80.0),
            tx(id = 4, date = at(2027, 1, 1), category = "Food", amount = 90.0),
            tx(id = 5, date = at(2026, 12, 5), category = "Food", amount = 100.0, type = TransactionType.INCOME)
        )
        assertEquals(750.0, FinanceCalculations.spentThisMonth("Food", entries, now), 0.001)
    }
}
