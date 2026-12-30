package com.example.myfinancetracker

import com.example.myfinancetracker.data.model.AccountEntity
import com.example.myfinancetracker.data.model.AccountType
import com.example.myfinancetracker.data.model.TransferEntity
import com.example.myfinancetracker.util.TransferValidation
import org.junit.Assert.assertThrows
import org.junit.Test

class TransferValidationTest {
    private val bank = AccountEntity(id = 1, name = "Bank", type = AccountType.BANK)
    private val cash = AccountEntity(id = 2, name = "Cash", type = AccountType.CASH)
    private val transfer = TransferEntity(fromAccountId = 1, toAccountId = 2, amount = 250.0, date = 0)

    @Test fun rejectsInvalidAmountAndSameAccount() {
        assertThrows(IllegalArgumentException::class.java) { TransferValidation.validate(transfer.copy(amount = Double.NaN), bank, cash, null) }
        assertThrows(IllegalArgumentException::class.java) { TransferValidation.validate(transfer.copy(amount = 0.0), bank, cash, null) }
        assertThrows(IllegalArgumentException::class.java) { TransferValidation.validate(transfer.copy(toAccountId = 1), bank, bank, null) }
    }

    @Test fun archivedEndpointOnlyAllowedWhenRetainedByEdit() {
        val archived = bank.copy(archived = true)
        assertThrows(IllegalArgumentException::class.java) { TransferValidation.validate(transfer, archived, cash, null) }
        TransferValidation.validate(transfer.copy(id = 9), archived, cash, transfer.copy(id = 9))
        assertThrows(IllegalArgumentException::class.java) { TransferValidation.validate(transfer.copy(id = 9, toAccountId = 1), archived, archived, transfer.copy(id = 9)) }
    }
}
