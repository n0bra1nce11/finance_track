package com.example.myfinancetracker

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myfinancetracker.data.db.AppDatabase
import com.example.myfinancetracker.data.model.AccountType
import com.example.myfinancetracker.data.model.LoanType
import com.example.myfinancetracker.data.model.TransactionType
import com.example.myfinancetracker.data.model.TransferEntity
import com.example.myfinancetracker.data.model.LoanRepaymentEntity
import com.example.myfinancetracker.util.AccountBalances
import com.example.myfinancetracker.data.repository.FinanceRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @get:Rule
    val migrations = MigrationTestHelper(instrumentation, AppDatabase::class.java)

    private val db = Room.inMemoryDatabaseBuilder(instrumentation.targetContext, AppDatabase::class.java).build()
    private val repository = FinanceRepository(db)

    @After fun close() = db.close()

    @Test
    fun upgradingFromEveryOldVersionKeepsData() {
        for (version in 1..5) {
            val name = "migration-$version"
            migrations.createDatabase(name, version).use {
                it.execSQL("INSERT INTO accounts (id, name, type, archived, createdAt) VALUES (1, 'Cash', 'CASH', 0, 5)")
                val settled = if (version >= 2) "isSettled, " to "0, " else "" to ""
                it.execSQL(
                    "INSERT INTO transactions (id, accountId, amount, type, date, source, dedupeHash, ${settled.first}createdAt) " +
                        "VALUES (1, 1, 250.5, 'EXPENSE', 10, 'MANUAL', 'h', ${settled.second}5)"
                )
                if (version >= 3) {
                    it.execSQL("INSERT INTO loans (id, personName, amount, type, date, isSettled, createdAt) VALUES (1, 'Kiran', 9, 'LEND', 10, 0, 5)")
                }
                if (version == 5) {
                    it.execSQL("INSERT INTO accounts (id, name, type, archived, createdAt) VALUES (2, 'Other bank', 'BANK', 0, 5)")
                    it.execSQL("INSERT INTO transfers (id, fromAccountId, toAccountId, amount, date) VALUES (1, 1, 2, 25.0, 10)")
                }
            }
            // Also verifies the migrated tables against the schema Room expects.
            migrations.runMigrationsAndValidate(name, 6, true, *AppDatabase.MIGRATIONS).use { migrated ->
                migrated.query("SELECT amount FROM transactions").use { assertTrue(it.moveToFirst()); assertEquals(250.5, it.getDouble(0), 0.0) }
                migrated.query("SELECT dueDate FROM loans").use { assertEquals(version >= 3, it.moveToFirst() && it.isNull(0)) }
                migrated.query("SELECT COUNT(*) FROM transfers").use { assertTrue(it.moveToFirst()); assertEquals(if (version == 5) 1 else 0, it.getInt(0)) }
                migrated.query("SELECT sourceDedupeHash, counterpartDedupeHash FROM transfers").use {
                    assertEquals(version == 5, it.moveToFirst())
                    if (version == 5) { assertTrue(it.isNull(0)); assertTrue(it.isNull(1)) }
                }
            }
        }
    }

    private suspend fun fillWithData(): Long {
        db.accountDao().insert(com.example.myfinancetracker.data.model.AccountEntity(name = "Cash", type = AccountType.CASH))
        val bank = repository.createAccount("Laxmi", null, AccountType.BANK, "1234", 100.0, 1000, listOf("LAXMI"))
        repository.addManualTransaction(bank, 50.0, TransactionType.EXPENSE, 2000, "Food", null)
        repository.addLoan("Kiran", 10.0, LoanType.LEND, 1000, 90_000_000, null)
        return bank
    }

    @Test
    fun restoreReplacesCurrentDataExactly() = runBlocking {
        val bank = fillWithData()
        val backup = repository.createBackup()
        repository.addManualTransaction(bank, 99.0, TransactionType.INCOME, 3000, null, null)
        repository.processIncomingSms("SOMEBANK", "Rs.499 spent on your card at SHOP", 4000)
        assertEquals(1, repository.observePendingCount().first())

        repository.restoreBackup(backup)

        val after = repository.createBackup()
        assertEquals(backup, after.copy(exportedAt = backup.exportedAt))
        assertEquals(0, repository.observePendingCount().first())
    }

    @Test
    fun failedRestoreLeavesDataUntouched() = runBlocking {
        fillWithData()
        val before = repository.createBackup()
        val broken = before.copy(transactions = before.transactions.map { it.copy(accountId = 12345) })

        assertTrue(runCatching { repository.restoreBackup(broken) }.isFailure)

        assertEquals(before, repository.createBackup().copy(exportedAt = before.exportedAt))
    }

    @Test
    fun eraseAllWorksFromTheMainThread() = runBlocking {
        fillWithData()
        withContext(Dispatchers.Main) { repository.wipeAllData() }
        val after = repository.createBackup()
        assertEquals(listOf("Cash"), after.accounts.map { it.name })
        assertTrue(after.transactions.isEmpty() && after.loans.isEmpty())
    }

    @Test
    fun transferAndRepaymentSurviveBackupRestore() = runBlocking {
        val bank = fillWithData()
        val cash = repository.createBackup().accounts.first { it.type == AccountType.CASH }
        repository.saveTransfer(TransferEntity(fromAccountId = bank, toAccountId = cash.id, amount = 25.0, date = 2000))
        val loan = repository.createBackup().loans.first()
        repository.saveRepayment(LoanRepaymentEntity(loanId = loan.id, amount = 4.0, date = 3000))
        val backup = repository.createBackup()
        assertEquals(1, backup.transfers.size)
        assertEquals(1, backup.repayments.size)
        assertEquals(25.0, AccountBalances.compute(backup.accounts.first { it.id == bank }, backup.transactions, backup.transfers).balance!!, 0.001)
        repository.restoreBackup(backup)
        assertEquals(backup, repository.createBackup().copy(exportedAt = backup.exportedAt))
    }

    @Test
    fun convertingSmsExpenseToTransferPreservesBalancesAndPreventsRescan() = runBlocking {
        val source = repository.createAccount("Source", null, AccountType.BANK, "1234", 1000.0, null, listOf("SRCBANK"))
        val destination = repository.createAccount("Destination", null, AccountType.BANK, "5678", 500.0, null, listOf("DSTBANK"))
        val message = "Rs.250 debited from a/c XXXX1234 on 30-12-2026 ref ABCD1234"
        assertEquals(com.example.myfinancetracker.data.repository.SmsIngestOutcome.AUTO_ADDED,
            repository.processIncomingSms("SRCBANK", message, 1_798_646_400_000))
        val expense = repository.observeAllTransactions().first().single()
        repository.convertTransactionToTransfer(expense.id, destination, null)
        assertTrue(repository.observeAllTransactions().first().isEmpty())
        val backup = repository.createBackup()
        assertEquals(1, backup.transfers.size)
        assertEquals(750.0, AccountBalances.compute(backup.accounts.first { it.id == source }, backup.transactions, backup.transfers).balance!!, 0.001)
        assertEquals(750.0, AccountBalances.compute(backup.accounts.first { it.id == destination }, backup.transactions, backup.transfers).balance!!, 0.001)
        assertEquals(com.example.myfinancetracker.data.repository.SmsIngestOutcome.ALREADY_RECORDED,
            repository.processIncomingSms("SRCBANK", message, 1_798_646_400_000))
    }
}
