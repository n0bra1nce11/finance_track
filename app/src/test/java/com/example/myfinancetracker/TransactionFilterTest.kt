package com.example.myfinancetracker

import com.example.myfinancetracker.data.model.TransactionType
import com.example.myfinancetracker.ui.dashboard.Period
import com.example.myfinancetracker.ui.dashboard.TransactionFilter
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class TransactionFilterTest {
    @get:Rule val nepalTime = NepalTimeRule()

    private val now get() = at(2026, 12, 22, 14, 0)
    private val names = mapOf(1L to "Laxmi Bank", 2L to "Cash")
    private val transactions get() = listOf(
        tx(id = 1, date = at(2026, 12, 1), category = "Food"),
        tx(id = 2, date = at(2026, 11, 30, 23, 59), counterparty = "Khalti Load"),
        tx(id = 3, date = at(2026, 10, 1), accountId = 2, note = "Taxi to airport"),
        tx(id = 4, date = at(2026, 9, 30), type = TransactionType.INCOME, referenceId = "ABC123"),
        tx(id = 5, date = at(2026, 12, 31), category = "Rent")
    )

    private fun ids(filter: TransactionFilter) = filter.apply(transactions, names, now).map { it.id }

    @Test
    fun `periods split on local month boundaries`() {
        assertEquals(listOf(1L, 5L), ids(TransactionFilter(period = Period.THIS_MONTH)))
        assertEquals(listOf(2L), ids(TransactionFilter(period = Period.LAST_MONTH)))
        assertEquals(listOf(1L, 2L, 3L, 5L), ids(TransactionFilter(period = Period.LAST_3_MONTHS)))
        assertEquals(5, ids(TransactionFilter(period = Period.ALL_TIME)).size)
    }

    @Test
    fun `search covers all dates and every text field`() {
        assertEquals(listOf(2L), ids(TransactionFilter(query = "khalti")))
        assertEquals(listOf(3L), ids(TransactionFilter(query = "  AIRPORT taxi ")))
        assertEquals(listOf(4L), ids(TransactionFilter(query = "abc123")))
        assertEquals(listOf(3L), ids(TransactionFilter(query = "cash")))
        assertEquals(emptyList<Long>(), ids(TransactionFilter(query = "khalti food")))
    }

    @Test
    fun `search still respects account and type`() {
        assertEquals(emptyList<Long>(), ids(TransactionFilter(query = "khalti", accountId = 2)))
        assertEquals(listOf(4L), ids(TransactionFilter(query = "laxmi", type = TransactionType.INCOME)))
    }
}
