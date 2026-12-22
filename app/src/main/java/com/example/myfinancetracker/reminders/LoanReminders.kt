package com.example.myfinancetracker.reminders

import com.example.myfinancetracker.data.model.LoanEntity
import com.example.myfinancetracker.data.model.LoanType
import com.example.myfinancetracker.util.CurrencyFormat
import com.example.myfinancetracker.util.DateUtil

/** Which loans need a nudge, and how it's worded. No Android dependencies, so it's unit-testable. */
object LoanReminders {

    private const val REPEAT_EVERY_DAYS = 7L

    /**
     * Unsettled loans whose reminder day falls after [lastCheckedDay] and up to [today]: the due
     * date itself, then weekly. Using a range rather than "is it today" means a reminder missed
     * while the phone was off is still delivered at the next check.
     */
    fun dueForReminder(loans: List<LoanEntity>, lastCheckedDay: Long, today: Long): List<LoanEntity> =
        loans.filter { loan ->
            val due = loan.dueDate?.let(DateUtil::epochDay)
            if (loan.isSettled || due == null || due > today) return@filter false
            val latestReminderDay = due + (today - due) / REPEAT_EVERY_DAYS * REPEAT_EVERY_DAYS
            latestReminderDay > lastCheckedDay
        }

    fun isOverdue(loan: LoanEntity, today: Long): Boolean =
        !loan.isSettled && loan.dueDate != null && DateUtil.epochDay(loan.dueDate) < today

    /** "Due 5 Jan 2027", "Due today", "Overdue by 3 days"; null without a due date. */
    fun dueLabel(loan: LoanEntity, today: Long): String? {
        val dueDate = loan.dueDate ?: return null
        val late = today - DateUtil.epochDay(dueDate)
        return when {
            loan.isSettled || late < 0 -> "Due ${DateUtil.formatDate(dueDate)}"
            late == 0L -> "Due today"
            late == 1L -> "Overdue by 1 day"
            else -> "Overdue by $late days"
        }
    }

    fun notificationLine(loan: LoanEntity, today: Long): String {
        val amount = CurrencyFormat.format(loan.amount)
        val who = if (loan.type == LoanType.LEND) "${loan.personName} owes you $amount" else "You owe ${loan.personName} $amount"
        return "$who · ${dueLabel(loan, today).orEmpty().replaceFirstChar(Char::lowercase)}"
    }

    /** Text handed to the share sheet for money someone owes the user. They can edit it before sending. */
    fun shareMessage(loan: LoanEntity, today: Long): String {
        val base = "Hi ${loan.personName}, a quick reminder about the ${CurrencyFormat.format(loan.amount)} " +
            "I lent you on ${DateUtil.formatDate(loan.date)}."
        val dueDate = loan.dueDate ?: return base
        val late = today - DateUtil.epochDay(dueDate)
        val due = when {
            late < 0 -> "It's due on ${DateUtil.formatDate(dueDate)}."
            late == 0L -> "It's due today."
            else -> "It was due on ${DateUtil.formatDate(dueDate)}."
        }
        return "$base $due"
    }
}
