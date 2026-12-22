package com.example.myfinancetracker

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myfinancetracker.util.CurrencyFormat
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** On-device because desktop Java formats en-IN without lakh grouping, unlike Android. */
@RunWith(AndroidJUnit4::class)
class CurrencyFormatDeviceTest {
    @Test
    fun usesLakhGrouping() {
        assertEquals("Rs 1,00,000.00", CurrencyFormat.format(100000.0))
        assertEquals("-Rs 1,23,45,678.90", CurrencyFormat.format(-12345678.9))
    }
}
