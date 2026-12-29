package com.example.myfinancetracker

import com.example.myfinancetracker.data.model.RecurringTemplateEntity
import com.example.myfinancetracker.data.model.TransactionType
import com.example.myfinancetracker.util.RecurringSchedule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class RecurringScheduleTest {
    @get:Rule val nepalTime = NepalTimeRule()

    @Test fun monthlyThirtyFirstReturnsAfterShorterMonth() {
        val january = RecurringTemplateEntity(id = 1, accountId = 1, amount = 100.0,
            type = TransactionType.EXPENSE, nextDate = at(2027, 1, 31), frequency = "MONTHLY", anchorDay = 31)
        val february = january.copy(nextDate = RecurringSchedule.nextDate(january))
        assertEquals(at(2027, 2, 28), february.nextDate)
        assertEquals(at(2027, 3, 31), RecurringSchedule.nextDate(february))
    }
}
