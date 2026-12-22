package com.example.myfinancetracker

import com.example.myfinancetracker.data.backup.BackupCodec
import com.example.myfinancetracker.data.backup.BackupData
import com.example.myfinancetracker.data.backup.BackupFormatException
import com.example.myfinancetracker.data.model.AccountEntity
import com.example.myfinancetracker.data.model.AccountType
import com.example.myfinancetracker.data.model.LoanEntity
import com.example.myfinancetracker.data.model.LoanType
import com.example.myfinancetracker.data.model.SmsIdentifierEntity
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCodecTest {

    private val backup = BackupData(
        exportedAt = 1_766_000_000_000,
        accounts = listOf(
            AccountEntity(id = 1, name = "Cash", type = AccountType.CASH, createdAt = 5),
            AccountEntity(
                id = 7, name = "लक्ष्मी \"Bank\"", bankName = "Laxmi", type = AccountType.BANK, accountLast4 = "0042",
                openingBalance = -12.5, openingBalanceDate = 99, archived = true, createdAt = 6
            )
        ),
        smsIdentifiers = listOf(SmsIdentifierEntity(id = 3, accountId = 7, pattern = "LAXMI_ALERT")),
        transactions = listOf(
            tx(id = 11, accountId = 7, amount = 10_000_000.25, date = 1000, note = "line 1\nline 2", category = "Food"),
            tx(id = 12, accountId = 1, amount = 0.1, date = 2000)
        ),
        loans = listOf(
            LoanEntity(id = 2, personName = "Kiran", amount = 500.0, type = LoanType.BORROW, date = 10, dueDate = 20, isSettled = true, createdAt = 7),
            LoanEntity(id = 4, personName = "Sita", amount = 1.0, type = LoanType.LEND, date = 10, createdAt = 8)
        )
    )

    @Test
    fun `everything survives a round trip`() {
        assertEquals(backup, BackupCodec.decode(BackupCodec.encode(backup)))
    }

    @Test
    fun `unrelated files are rejected`() {
        listOf("", "hello", "[]", "{}", """{"format":"other"}""").forEach { content ->
            val e = assertThrows(content, BackupFormatException::class.java) { BackupCodec.decode(content) }
            assertTrue(e.message!!.contains("isn't a My Finance Tracker backup"))
        }
    }

    @Test
    fun `a backup from a newer app version is rejected with a useful message`() {
        val e = assertThrows(BackupFormatException::class.java) { BackupCodec.decode(edited { put("version", 2) }) }
        assertTrue(e.message!!.contains("newer version"))
    }

    @Test
    fun `damaged content is rejected`() {
        val damaged = mapOf(
            "truncated list" to edited { remove("loans") },
            "orphan transaction" to edited { getJSONArray("transactions").getJSONObject(0).put("accountId", 999) },
            "negative amount" to edited { getJSONArray("transactions").getJSONObject(0).put("amount", -5) },
            "unknown type" to edited { getJSONArray("loans").getJSONObject(0).put("type", "GIFT") },
            "duplicate id" to edited { getJSONArray("accounts").getJSONObject(1).put("id", 1) },
            "zero id" to edited { getJSONArray("loans").getJSONObject(0).put("id", 0) }
        )
        damaged.forEach { (what, json) ->
            val e = assertThrows(what, BackupFormatException::class.java) { BackupCodec.decode(json) }
            assertTrue(what, e.message!!.contains("damaged"))
        }
    }

    private fun edited(change: JSONObject.() -> Unit) = JSONObject(BackupCodec.encode(backup)).apply(change).toString()
}
