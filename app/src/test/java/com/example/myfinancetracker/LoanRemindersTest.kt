package com.example.myfinancetracker

import com.example.myfinancetracker.data.model.LoanEntity
import com.example.myfinancetracker.data.model.LoanType
import com.example.myfinancetracker.reminders.LoanReminders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LoanRemindersTest {
    @get:Rule val nepalTime = NepalTimeRule()

    private val due = day(2026, 12, 10)
    private val loan get() = LoanEntity(
        id = 1, personName = "Kiran", amount = 2000.0, type = LoanType.LEND,
        date = at(2026, 12, 1), dueDate = at(2026, 12, 10)
    )

    private fun reminds(lastChecked: Long, today: Long, loan: LoanEntity = this.loan) =
        LoanReminders.dueForReminder(listOf(loan), lastChecked, today).isNotEmpty()

    @Test
    fun `reminds on the due day and then weekly`() {
        val remindedOn = (due - 3..due + 15).filter { reminds(lastChecked = it - 1, today = it) }
        assertEquals(listOf(due, due + 7, due + 14), remindedOn)
    }

    @Test
    fun `a reminder missed while the phone was off is delivered late, once`() {
        assertTrue(reminds(lastChecked = due - 1, today = due + 3))
        assertFalse(reminds(lastChecked = due + 3, today = due + 4))
    }

    @Test
    fun `never reminds about settled loans or loans without a due date`() {
        assertFalse(reminds(due - 1, due, loan.copy(isSettled = true)))
        assertFalse(reminds(due - 1, due, loan.copy(dueDate = null)))
    }

    @Test
    fun `labels and messages match how late it is`() {
        assertEquals("Due today", LoanReminders.dueLabel(loan, due))
        assertEquals("Overdue by 1 day", LoanReminders.dueLabel(loan, due + 1))
        assertFalse(LoanReminders.isOverdue(loan, due))
        assertEquals("Kiran owes you Rs 2,000.00 · overdue by 3 days", LoanReminders.notificationLine(loan, due + 3))
        assertEquals(
            "You owe Kiran Rs 2,000.00 · due today",
            LoanReminders.notificationLine(loan.copy(type = LoanType.BORROW), due)
        )
        val message = LoanReminders.shareMessage(loan, due + 3)
        assertTrue(message, message.startsWith("Hi Kiran, a quick reminder about the Rs 2,000.00 I lent you on "))
        assertTrue(message, message.contains("It was due on "))
        assertFalse(LoanReminders.shareMessage(loan.copy(dueDate = null), due).contains("due"))
    }
}
