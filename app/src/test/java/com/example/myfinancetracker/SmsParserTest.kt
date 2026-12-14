package com.example.myfinancetracker

import com.example.myfinancetracker.data.model.ParseConfidence
import com.example.myfinancetracker.data.model.TransactionType
import com.example.myfinancetracker.sms.SmsParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SmsParserTest {

    private val now = System.currentTimeMillis()

    @Test
    fun `parses a clear debit message with explicit date as high confidence`() {
        val body = "Rs.1,250.00 debited from a/c XX1234 on 10-12-26 at AMAZON. Avl Bal Rs.5,000.00. Ref No 123456789."
        val result = SmsParser.parse(body, now)
        assertNotNull(result)
        requireNotNull(result)
        assertEquals(TransactionType.EXPENSE, result.type)
        assertEquals(1250.00, result.amount)
        assertEquals(ParseConfidence.HIGH, result.confidence)
        assertEquals("1234", result.accountLast4)
        assertEquals("123456789", result.referenceId)
        assertNotNull(result.explicitDate)
    }

    @Test
    fun `parses a credit message`() {
        val body = "INR 2500 credited to your account XX5678 on 01/12/2026 from JOHN DOE. Ref: UPI998877"
        val result = SmsParser.parse(body, now)
        assertNotNull(result)
        requireNotNull(result)
        assertEquals(TransactionType.INCOME, result.type)
        assertEquals(2500.0, result.amount)
        assertEquals(ParseConfidence.HIGH, result.confidence)
    }

    @Test
    fun `missing date lowers confidence but still parses amount and direction`() {
        val body = "Rs.499 spent on your card ending 4321 at SWIGGY"
        val result = SmsParser.parse(body, now)
        assertNotNull(result)
        requireNotNull(result)
        assertEquals(TransactionType.EXPENSE, result.type)
        assertEquals(499.0, result.amount)
        assertEquals(ParseConfidence.LOW, result.confidence)
        assertNull(result.explicitDate)
    }

    @Test
    fun `ignores OTP messages`() {
        val body = "Your OTP for transaction of Rs.500 is 847562. Do not share this with anyone."
        assertNull(SmsParser.parse(body, now))
    }

    @Test
    fun `ignores promotional messages even if they mention an amount`() {
        val body = "Get Rs.500 cashback offer on your next purchase! Click here to apply now. T&C apply."
        assertNull(SmsParser.parse(body, now))
    }

    @Test
    fun `ignores balance-only alerts with no transaction verb`() {
        val body = "Your available balance as of today is Rs.12,340.50 in a/c XX1234."
        assertNull(SmsParser.parse(body, now))
    }

    @Test
    fun `ignores messages with no amount at all`() {
        val body = "Your account was debited successfully. Thank you for banking with us."
        assertNull(SmsParser.parse(body, now))
    }

    @Test
    fun `unrelated personal message is ignored`() {
        val body = "Hey, are we still meeting for lunch at 1pm?"
        assertNull(SmsParser.parse(body, now))
    }
}
