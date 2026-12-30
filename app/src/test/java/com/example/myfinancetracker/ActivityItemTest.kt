package com.example.myfinancetracker

import com.example.myfinancetracker.data.model.TransferEntity
import com.example.myfinancetracker.ui.dashboard.ActivityItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivityItemTest {
    @Test fun mergesTransactionsAndTransfersInDateOrder() {
        val activity = ActivityItem.merge(listOf(tx(id = 1, date = 100), tx(id = 2, date = 300)),
            listOf(TransferEntity(id = 3, fromAccountId = 1, toAccountId = 2, amount = 50.0, date = 200)))
        assertEquals(listOf(300L, 200L, 100L), activity.map { it.date })
        assertTrue(activity[1] is ActivityItem.Transfer)
    }
}
