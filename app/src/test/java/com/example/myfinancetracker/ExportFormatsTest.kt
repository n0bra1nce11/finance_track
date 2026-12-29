package com.example.myfinancetracker

import com.example.myfinancetracker.data.backup.BackupFormatException
import com.example.myfinancetracker.data.backup.CsvExport
import com.example.myfinancetracker.data.backup.EncryptedBackupCodec
import com.example.myfinancetracker.data.model.AccountEntity
import com.example.myfinancetracker.data.model.AccountType
import com.example.myfinancetracker.data.model.TransferEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportFormatsTest {
    @Test fun encryptedBackupRoundTripRejectsWrongPasswordAndTampering() {
        val payload = EncryptedBackupCodec.encrypt("private ledger", "correct-password")
        assertEquals("private ledger", EncryptedBackupCodec.decrypt(payload, "correct-password"))
        assertThrows(BackupFormatException::class.java) { EncryptedBackupCodec.decrypt(payload, "wrong-password") }
        val changed = payload.dropLast(4) + "AAAA"
        assertThrows(BackupFormatException::class.java) { EncryptedBackupCodec.decrypt(changed, "correct-password") }
    }

    @Test fun csvIncludesTransfersWithoutSmsBodies() {
        val accounts = listOf(AccountEntity(id = 1, name = "Cash", type = AccountType.CASH),
            AccountEntity(id = 2, name = "Bank", type = AccountType.BANK))
        val csv = CsvExport.encode(accounts, listOf(tx(id = 1, accountId = 1, amount = 5.0, date = 1000,
            note = "=2+2").copy(originalMessage = "SECRET SMS")), listOf(TransferEntity(id = 1, fromAccountId = 1, toAccountId = 2, amount = 10.0, date = 2000, note = "Lunch, \"friend\"\npaid")))
        assertTrue(csv.contains("\"TRANSFER\""))
        assertTrue(csv.contains("\"'=2+2\""))
        assertTrue(csv.contains("\"Lunch, \"\"friend\"\"\npaid\""))
        assertTrue(!csv.contains("SECRET SMS"))
    }
}
