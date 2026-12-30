package com.example.myfinancetracker

import com.example.myfinancetracker.data.model.AccountEntity
import com.example.myfinancetracker.data.model.AccountType
import com.example.myfinancetracker.data.model.TransactionType
import com.example.myfinancetracker.data.model.PendingTransactionEntity
import com.example.myfinancetracker.data.model.ParseConfidence
import com.example.myfinancetracker.util.AccountBalances
import com.example.myfinancetracker.util.TransferConversion
import org.junit.Assert.assertEquals
import org.junit.Test
import com.example.myfinancetracker.sms.SmsParser

class TransferConversionTest {
    private val a = AccountEntity(id = 1, name = "A", type = AccountType.BANK, openingBalance = 1000.0)
    private val b = AccountEntity(id = 2, name = "B", type = AccountType.BANK, openingBalance = 500.0)

    @Test fun outgoingExpenseBecomesMovementWithoutChangingSourceBalance() {
        val debit = tx(id = 1, accountId = 1, amount = 250.0, type = TransactionType.EXPENSE, date = 1000)
        val transfer = TransferConversion.transfer(debit, b.id)
        assertEquals(750.0, AccountBalances.compute(a, listOf(debit)).balance!!, 0.001)
        assertEquals(750.0, AccountBalances.compute(a, emptyList(), listOf(transfer)).balance!!, 0.001)
        assertEquals(750.0, AccountBalances.compute(b, emptyList(), listOf(transfer)).balance!!, 0.001)
        assertEquals(0.0, emptyList<com.example.myfinancetracker.data.model.TransactionEntity>().sumOf { it.amount }, 0.001)
    }

    @Test fun matchingCreditCanBeReplacedAlongWithDebit() {
        val debit = tx(id = 1, accountId = 1, amount = 250.0, type = TransactionType.EXPENSE, date = 1000)
        val credit = tx(id = 2, accountId = 2, amount = 250.0, type = TransactionType.INCOME, date = 2000)
        val unrelated = tx(id = 3, accountId = 2, amount = 500.0, type = TransactionType.INCOME, date = 2000)
        assertEquals(listOf(credit), TransferConversion.counterpartCandidates(debit, listOf(debit, credit, unrelated)))
        val transfer = TransferConversion.transfer(credit, a.id)
        assertEquals(a.id, transfer.fromAccountId)
        assertEquals(b.id, transfer.toAccountId)
    }

    @Test fun explicitOwnTransferSmsNeedsReview() {
        org.junit.Assert.assertTrue(SmsParser.mentionsPossibleTransfer("Rs 250 debited for self transfer to your own account"))
        org.junit.Assert.assertTrue(SmsParser.mentionsPossibleTransfer("Rs 250 transferred via NEFT"))
        org.junit.Assert.assertFalse(SmsParser.mentionsPossibleTransfer("Rs 250 paid to a shop"))
    }

    @Test fun pendingDebitCanPairWithReceivingBankCredit() {
        val pending = PendingTransactionEntity(suggestedAccountId = a.id, amount = 250.0, type = TransactionType.EXPENSE, date = 1000, rawMessageBody = "debit", confidence = ParseConfidence.LOW, dedupeHash = "sms")
        val credit = tx(id = 2, accountId = b.id, amount = 250.0, type = TransactionType.INCOME, date = 2000)
        val wrong = tx(id = 3, accountId = b.id, amount = 250.0, type = TransactionType.EXPENSE, date = 2000)
        assertEquals(listOf(credit), TransferConversion.pendingCounterpartCandidates(pending, a.id, b.id, 250.0, 1000, listOf(credit, wrong)))
        assertEquals(emptyList<com.example.myfinancetracker.data.model.TransactionEntity>(), TransferConversion.pendingCounterpartCandidates(pending, a.id, b.id, 300.0, 1000, listOf(credit)))
    }
}
