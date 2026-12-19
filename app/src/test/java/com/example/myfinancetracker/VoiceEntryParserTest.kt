package com.example.myfinancetracker

import com.example.myfinancetracker.data.model.AccountEntity
import com.example.myfinancetracker.data.model.AccountType
import com.example.myfinancetracker.data.model.TransactionType
import com.example.myfinancetracker.util.LoanCategories
import com.example.myfinancetracker.voice.VoiceEntryParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceEntryParserTest {

    private val accounts = listOf(
        AccountEntity(id = 1, name = "Cash", type = AccountType.CASH),
        AccountEntity(id = 2, name = "Laxmi Bank", bankName = "Laxmi Sunrise", type = AccountType.BANK),
        AccountEntity(id = 3, name = "Global IME Bank", bankName = "GBIME", type = AccountType.BANK)
    )

    @Test
    fun `parses amount, income direction, and matching account`() {
        val draft = VoiceEntryParser.parse("add 1000 as income from laxmi bank", accounts)
        assertEquals(1000.0, draft.amount)
        assertEquals(TransactionType.INCOME, draft.type)
        assertEquals(2L, draft.accountId)
    }

    @Test
    fun `parses an expense`() {
        val draft = VoiceEntryParser.parse("add 500 as expense for global ime bank", accounts)
        assertEquals(500.0, draft.amount)
        assertEquals(TransactionType.EXPENSE, draft.type)
        assertEquals(3L, draft.accountId)
    }

    @Test
    fun `lend is treated as an expense tagged with the Lend category`() {
        val draft = VoiceEntryParser.parse("lend 2000 to kiran from cash", accounts)
        assertEquals(2000.0, draft.amount)
        assertEquals(TransactionType.EXPENSE, draft.type)
        assertEquals(LoanCategories.LEND, draft.category)
        assertEquals(1L, draft.accountId)
    }

    @Test
    fun `borrow is treated as income tagged with the Borrow category`() {
        val draft = VoiceEntryParser.parse("borrowed 1500 from sita", accounts)
        assertEquals(1500.0, draft.amount)
        assertEquals(TransactionType.INCOME, draft.type)
        assertEquals(LoanCategories.BORROW, draft.category)
    }

    @Test
    fun `does not guess an account when none is mentioned`() {
        val draft = VoiceEntryParser.parse("add 300 as expense", accounts)
        assertEquals(300.0, draft.amount)
        assertEquals(TransactionType.EXPENSE, draft.type)
        assertNull(draft.accountId)
    }

    @Test
    fun `empty speech produces an entirely empty draft`() {
        val draft = VoiceEntryParser.parse("", accounts)
        assertEquals(true, draft.isEmpty)
    }
}
