package com.example.myfinancetracker

import com.example.myfinancetracker.data.model.AccountEntity
import com.example.myfinancetracker.data.model.AccountType
import com.example.myfinancetracker.util.AccountBalance
import com.example.myfinancetracker.util.AccountTotals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AccountTotalsTest {
    private fun account(id: Long, archived: Boolean = false) = AccountEntity(id = id, name = "Account $id", type = AccountType.BANK, archived = archived)

    @Test fun knownBalancesAndUnknownMovement() {
        val total = AccountTotals.compute(listOf(account(1), account(2), account(3)), mapOf(
            1L to AccountBalance(1000.0, 20.0), 2L to AccountBalance(500.0, -30.0), 3L to AccountBalance(null, 9000.0)
        ))
        assertEquals(1500.0, total.knownTotal!!, 0.001)
        assertEquals(1, total.missingCount)
    }

    @Test fun archivedExcludedAndNoneKnownUnavailable() {
        val total = AccountTotals.compute(listOf(account(1), account(2, true)), mapOf(1L to AccountBalance(null, 12.0), 2L to AccountBalance(1000.0, 0.0)))
        assertNull(total.knownTotal)
        assertEquals(1, total.missingCount)
        assertNull(AccountTotals.compute(emptyList(), emptyMap()).knownTotal)
    }
}
