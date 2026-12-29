package com.example.myfinancetracker

import com.example.myfinancetracker.data.model.AccountEntity
import com.example.myfinancetracker.data.model.AccountType
import com.example.myfinancetracker.data.model.TransactionType
import com.example.myfinancetracker.data.model.TransferEntity
import com.example.myfinancetracker.util.AccountBalances
import com.example.myfinancetracker.util.CurrencyFormat
import com.example.myfinancetracker.util.DateUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class BalanceAndFormatTest {
    @get:Rule val nepalTime = NepalTimeRule()

    private val account = AccountEntity(
        id = 1, name = "Bank", type = AccountType.BANK, openingBalance = 5000.0, openingBalanceDate = at(2026, 12, 10, 15, 30)
    )

    @Test
    fun `balance adds only transactions from the opening day onwards`() {
        val result = AccountBalances.compute(
            account,
            listOf(
                tx(id = 1, amount = 900.0, date = at(2026, 12, 9, 23, 59)), // already part of the opening balance
                tx(id = 2, amount = 200.0, date = at(2026, 12, 10)), // same day, parsed SMS are stored at midnight
                tx(id = 3, amount = 1000.0, type = TransactionType.INCOME, date = at(2026, 12, 12)),
                tx(id = 4, accountId = 2, amount = 7777.0, date = at(2026, 12, 12))
            )
        )
        assertEquals(5800.0, result.balance!!, 0.001)
        assertEquals(-100.0, result.recordedNet, 0.001)
    }

    @Test
    fun `no opening balance means no balance rather than an assumed zero`() {
        val result = AccountBalances.compute(account.copy(openingBalance = null), listOf(tx(date = at(2026, 12, 12))))
        assertNull(result.balance)
        assertEquals(-100.0, result.recordedNet, 0.001)
    }

    @Test
    fun `transfers change each account balance without an income or expense entry`() {
        val cash = AccountEntity(id = 2, name = "Cash", type = AccountType.CASH, openingBalance = 1000.0)
        val transfer = TransferEntity(id = 1, fromAccountId = cash.id, toAccountId = account.id,
            amount = 250.0, date = at(2026, 12, 12))
        assertEquals(750.0, AccountBalances.compute(cash, emptyList(), listOf(transfer)).balance!!, 0.001)
        assertEquals(5250.0, AccountBalances.compute(account, emptyList(), listOf(transfer)).balance!!, 0.001)
        val older = transfer.copy(id = 2, amount = 100.0, date = at(2026, 12, 9))
        assertEquals(5250.0, AccountBalances.compute(account, emptyList(), listOf(transfer, older)).balance!!, 0.001)
    }

    @Test
    fun `money is shown in Rs with a sensible minus sign`() {
        assertEquals("-Rs 500.00", CurrencyFormat.format(-500.0))
        assertEquals("Rs 0.00", CurrencyFormat.format(-0.0001))
        assertEquals("+Rs 1,500.50", CurrencyFormat.formatSigned(1500.5, isIncome = true))
    }

    @Test
    fun `amounts prefill as plain digits`() {
        assertEquals("10000000", CurrencyFormat.toInputText(10_000_000.0))
        assertEquals("1500.5", CurrencyFormat.toInputText(1500.5))
        assertEquals("0.1", CurrencyFormat.toInputText(0.1))
        assertEquals("100", CurrencyFormat.toInputText(100.0))
    }

    @Test
    fun `date picker conversion keeps the calendar day`() {
        val midnight = at(2026, 12, 10)
        assertEquals("2026-12-10T00:00:00Z", java.time.Instant.ofEpochMilli(DateUtil.toPickerMillis(midnight)).toString())
        assertEquals(midnight, DateUtil.fromPickerMillis(DateUtil.toPickerMillis(at(2026, 12, 10, 23, 50))))
    }
}
