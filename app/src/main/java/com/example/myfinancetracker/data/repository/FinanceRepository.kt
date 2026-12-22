package com.example.myfinancetracker.data.repository

import androidx.room.withTransaction
import com.example.myfinancetracker.data.backup.BackupData
import com.example.myfinancetracker.data.db.AppDatabase
import com.example.myfinancetracker.data.model.AccountEntity
import com.example.myfinancetracker.data.model.AccountType
import com.example.myfinancetracker.data.model.LoanEntity
import com.example.myfinancetracker.data.model.LoanType
import com.example.myfinancetracker.data.model.ParseConfidence
import com.example.myfinancetracker.data.model.PendingStatus
import com.example.myfinancetracker.data.model.PendingTransactionEntity
import com.example.myfinancetracker.data.model.SmsIdentifierEntity
import com.example.myfinancetracker.data.model.TransactionEntity
import com.example.myfinancetracker.data.model.TransactionSource
import com.example.myfinancetracker.data.model.TransactionType
import com.example.myfinancetracker.sms.DedupeUtil
import com.example.myfinancetracker.sms.SmsParser
import com.example.myfinancetracker.util.DateUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * Single entry point for every read and write against the local database. UI layers never
 * touch Room directly. All amounts and dates are validated here before anything is persisted;
 * nothing in this class ever talks to the network.
 */
class FinanceRepository(private val db: AppDatabase) {

    // ---- Accounts -----------------------------------------------------------------------

    fun observeActiveAccounts(): Flow<List<AccountEntity>> = db.accountDao().observeActive()
    fun observeAllAccounts(): Flow<List<AccountEntity>> = db.accountDao().observeAll()
    fun observeAccount(id: Long): Flow<AccountEntity?> = db.accountDao().observeById(id)
    suspend fun getAccountById(id: Long): AccountEntity? = db.accountDao().getById(id)

    suspend fun createAccount(
        name: String,
        bankName: String?,
        type: AccountType,
        accountLast4: String?,
        openingBalance: Double?,
        openingBalanceDate: Long?,
        smsPatterns: List<String>
    ): Long {
        val trimmedName = name.trim()
        require(trimmedName.isNotEmpty()) { "Account name cannot be empty" }
        val id = db.accountDao().insert(
            AccountEntity(
                name = trimmedName,
                bankName = bankName?.trim()?.takeIf { it.isNotEmpty() },
                type = type,
                accountLast4 = accountLast4?.trim()?.takeIf { it.isNotEmpty() },
                openingBalance = openingBalance,
                openingBalanceDate = openingBalanceDate.takeIf { openingBalance != null }
            )
        )
        smsPatterns.map { it.trim() }.filter { it.isNotEmpty() }.forEach { pattern ->
            db.accountDao().insertIdentifier(SmsIdentifierEntity(accountId = id, pattern = pattern))
        }
        return id
    }

    suspend fun updateAccount(
        account: AccountEntity,
        newSmsPatterns: List<String>
    ) {
        require(account.name.isNotBlank()) { "Account name cannot be empty" }
        db.accountDao().update(account)
        db.accountDao().deleteIdentifiersForAccount(account.id)
        newSmsPatterns.map { it.trim() }.filter { it.isNotEmpty() }.forEach { pattern ->
            db.accountDao().insertIdentifier(SmsIdentifierEntity(accountId = account.id, pattern = pattern))
        }
    }

    suspend fun getIdentifierPatterns(accountId: Long): List<String> =
        db.accountDao().getIdentifiersForAccount(accountId).map { it.pattern }

    suspend fun transactionCountForAccount(accountId: Long): Int =
        db.transactionDao().countForAccount(accountId)

    /** Hides the account from pickers/lists but keeps its transactions intact. Reversible. */
    suspend fun archiveAccount(account: AccountEntity) {
        db.accountDao().update(account.copy(archived = true))
    }

    suspend fun unarchiveAccount(account: AccountEntity) {
        db.accountDao().update(account.copy(archived = false))
    }

    /**
     * Permanently deletes an account. Caller must have already confirmed with the user,
     * including the fact that [transactionCountForAccount] transactions will be deleted too
     * (the DB cascades the delete).
     */
    suspend fun deleteAccountPermanently(account: AccountEntity) {
        require(account.type != AccountType.CASH) { "The built-in Cash account cannot be deleted" }
        db.accountDao().delete(account)
    }

    // ---- Transactions (manual + reviewed) ------------------------------------------------

    fun observeAllTransactions(): Flow<List<TransactionEntity>> = db.transactionDao().observeAll()
    fun observeTransactionsForAccount(accountId: Long): Flow<List<TransactionEntity>> =
        db.transactionDao().observeForAccount(accountId)

    suspend fun getTransaction(id: Long): TransactionEntity? = db.transactionDao().getById(id)

    suspend fun addManualTransaction(
        accountId: Long,
        amount: Double,
        type: TransactionType,
        date: Long,
        category: String?,
        note: String?
    ): Long {
        validateAmount(amount)
        require(db.accountDao().getById(accountId) != null) { "Selected account no longer exists" }
        val hash = DedupeUtil.fingerprint("manual:$accountId", type, amount, date, null)
        return db.transactionDao().insert(
            TransactionEntity(
                accountId = accountId,
                amount = amount,
                type = type,
                date = date,
                category = category?.trim()?.takeIf { it.isNotEmpty() },
                note = note?.trim()?.takeIf { it.isNotEmpty() },
                source = TransactionSource.MANUAL,
                dedupeHash = hash
            )
        )
    }

    suspend fun updateTransaction(transaction: TransactionEntity) {
        validateAmount(transaction.amount)
        require(db.accountDao().getById(transaction.accountId) != null) { "Selected account no longer exists" }
        db.transactionDao().update(transaction)
    }

    suspend fun deleteTransaction(transaction: TransactionEntity) {
        db.transactionDao().delete(transaction)
    }

    // ---- Lending / borrowing (a standalone ledger — never touches accounts or transactions) --

    fun observeLoans(): Flow<List<LoanEntity>> = db.loanDao().observeAll()

    suspend fun getLoan(id: Long): LoanEntity? = db.loanDao().getById(id)

    suspend fun getUnsettledLoansWithDueDate(): List<LoanEntity> = db.loanDao().getUnsettledWithDueDate()

    suspend fun addLoan(
        personName: String,
        amount: Double,
        type: LoanType,
        date: Long,
        dueDate: Long?,
        note: String?
    ): Long {
        val loan = LoanEntity(
            personName = personName.trim(),
            amount = amount,
            type = type,
            date = date,
            dueDate = dueDate,
            note = note?.trim()?.takeIf { it.isNotEmpty() }
        )
        validateLoan(loan)
        return db.loanDao().insert(loan)
    }

    suspend fun updateLoan(loan: LoanEntity) {
        validateLoan(loan)
        db.loanDao().update(loan)
    }

    private fun validateLoan(loan: LoanEntity) {
        validateAmount(loan.amount)
        require(loan.personName.isNotBlank()) { "Enter who this is with" }
        require(loan.dueDate == null || DateUtil.epochDay(loan.dueDate) >= DateUtil.epochDay(loan.date)) {
            "The due date can't be before the loan date"
        }
    }

    suspend fun deleteLoan(loan: LoanEntity) {
        db.loanDao().delete(loan)
    }

    suspend fun setLoanSettled(loanId: Long, settled: Boolean) {
        db.loanDao().setSettled(loanId, settled)
    }

    private fun validateAmount(amount: Double) {
        require(amount.isFinite() && amount > 0.0) { "Amount must be a positive number" }
    }

    // ---- SMS ingestion (receiver, paste, and inbox scan all funnel through here) ----------

    /**
     * Parses one SMS and either auto-adds it (high confidence + exactly one matching account +
     * not a duplicate) or queues it for review. Messages that don't look like a transaction at
     * all are dropped silently and nothing is stored. Returns a short outcome for logging/UI
     * feedback purposes only (never includes message content).
     */
    suspend fun processIncomingSms(sender: String, body: String, receivedAt: Long): SmsIngestOutcome {
        val trimmedBody = body.trim()
        if (trimmedBody.isEmpty()) return SmsIngestOutcome.IGNORED
        val parsed = SmsParser.parse(trimmedBody, receivedAt) ?: return SmsIngestOutcome.IGNORED

        val date = parsed.explicitDate ?: receivedAt
        val senderKey = sender.trim().ifEmpty { "unknown-sender" }
        val hash = DedupeUtil.fingerprint(senderKey, parsed.type, parsed.amount, date, parsed.referenceId)

        val existingTx = db.transactionDao().getByDedupeHash(hash).firstOrNull()
        val alreadyPending = db.pendingTransactionDao().getByDedupeHash(hash).firstOrNull()
        if (alreadyPending != null) return SmsIngestOutcome.ALREADY_QUEUED

        val match = findAccountForSender(sender, parsed.accountLast4)

        val canAutoAdd = existingTx == null &&
            parsed.confidence == ParseConfidence.HIGH &&
            parsed.type != null &&
            match is AccountMatch.Single

        if (canAutoAdd) {
            val accountId = (match as AccountMatch.Single).accountId
            db.transactionDao().insert(
                TransactionEntity(
                    accountId = accountId,
                    amount = parsed.amount!!,
                    type = parsed.type!!,
                    date = date,
                    source = TransactionSource.SMS_AUTO,
                    referenceId = parsed.referenceId,
                    counterparty = parsed.counterparty,
                    smsSender = sender.trim().takeIf { it.isNotEmpty() },
                    dedupeHash = hash
                )
            )
            return SmsIngestOutcome.AUTO_ADDED
        }

        val suggestedAccountId = (match as? AccountMatch.Single)?.accountId
        db.pendingTransactionDao().insert(
            PendingTransactionEntity(
                suggestedAccountId = suggestedAccountId,
                amount = parsed.amount,
                type = parsed.type,
                date = date,
                referenceId = parsed.referenceId,
                counterparty = parsed.counterparty,
                smsSender = sender.trim().takeIf { it.isNotEmpty() },
                rawMessageBody = trimmedBody,
                confidence = parsed.confidence,
                dedupeHash = hash,
                possibleDuplicateOfTransactionId = existingTx?.id
            )
        )
        return SmsIngestOutcome.QUEUED_FOR_REVIEW
    }

    private suspend fun findAccountForSender(sender: String, accountLast4: String?): AccountMatch {
        if (sender.isBlank()) {
            return matchByLast4Only(accountLast4)
        }
        val identifiers = db.accountDao().getAllIdentifiers()
        val matchedBySender = identifiers.filter { sender.contains(it.pattern, ignoreCase = true) }
            .map { it.accountId }.distinct()

        return when {
            matchedBySender.size == 1 -> AccountMatch.Single(matchedBySender[0])
            matchedBySender.size > 1 -> {
                val narrowed = if (accountLast4 != null) {
                    matchedBySender.filter { id -> db.accountDao().getById(id)?.accountLast4 == accountLast4 }
                } else emptyList()
                if (narrowed.size == 1) AccountMatch.Single(narrowed[0]) else AccountMatch.Multiple(matchedBySender)
            }
            else -> matchByLast4Only(accountLast4)
        }
    }

    private suspend fun matchByLast4Only(accountLast4: String?): AccountMatch {
        if (accountLast4 == null) return AccountMatch.None
        val matches = db.accountDao().getAllActiveOnce()
            .filter { it.type == AccountType.BANK && it.accountLast4 == accountLast4 }
            .map { it.id }
        return when (matches.size) {
            0 -> AccountMatch.None
            1 -> AccountMatch.Single(matches[0])
            else -> AccountMatch.Multiple(matches)
        }
    }

    // ---- Review queue ----------------------------------------------------------------------

    fun observePending(): Flow<List<PendingTransactionEntity>> = db.pendingTransactionDao().observePending()
    fun observePendingCount(): Flow<Int> = db.pendingTransactionDao().observePendingCount()

    suspend fun getPending(id: Long): PendingTransactionEntity? = db.pendingTransactionDao().getById(id)

    /**
     * Confirms (or corrects) a pending item and turns it into a real transaction. The raw SMS
     * text is discarded unless [keepOriginalMessage] is true.
     */
    suspend fun acceptPending(
        pending: PendingTransactionEntity,
        accountId: Long,
        amount: Double,
        type: TransactionType,
        date: Long,
        category: String?,
        note: String?,
        keepOriginalMessage: Boolean
    ): Long {
        validateAmount(amount)
        require(db.accountDao().getById(accountId) != null) { "Selected account no longer exists" }
        val hash = DedupeUtil.fingerprint(pending.smsSender ?: "unknown-sender", type, amount, date, pending.referenceId)
        val id = db.transactionDao().insert(
            TransactionEntity(
                accountId = accountId,
                amount = amount,
                type = type,
                date = date,
                category = category?.trim()?.takeIf { it.isNotEmpty() },
                note = note?.trim()?.takeIf { it.isNotEmpty() },
                source = TransactionSource.SMS_REVIEWED,
                referenceId = pending.referenceId,
                counterparty = pending.counterparty,
                smsSender = pending.smsSender,
                dedupeHash = hash,
                originalMessage = if (keepOriginalMessage) pending.rawMessageBody else null
            )
        )
        db.pendingTransactionDao().delete(pending)
        return id
    }

    /** Discards a queued item without creating a transaction. The raw SMS text is deleted. */
    suspend fun dismissPending(pending: PendingTransactionEntity) {
        db.pendingTransactionDao().delete(pending)
    }

    /** Discards several queued items at once, e.g. from a multi-select "dismiss" action. */
    suspend fun dismissPendingBulk(ids: List<Long>) {
        if (ids.isEmpty()) return
        db.pendingTransactionDao().deleteByIds(ids)
    }

    /** Lets the review screen show a human-readable diff against the suspected duplicate. */
    suspend fun getTransactionById(id: Long): TransactionEntity? = db.transactionDao().getById(id)

    // ---- Backup and restore ----------------------------------------------------------------

    suspend fun createBackup(): BackupData = db.withTransaction {
        BackupData(
            exportedAt = System.currentTimeMillis(),
            accounts = db.accountDao().getAllOnce(),
            smsIdentifiers = db.accountDao().getAllIdentifiers(),
            transactions = db.transactionDao().getAllOnce(),
            loans = db.loanDao().getAllOnce()
        )
    }

    /**
     * Replaces everything currently in the app with [backup]. It's one database transaction, so
     * if any part fails the existing data stays exactly as it was. The review queue is cleared
     * too, because its items point at accounts and transactions that no longer exist.
     */
    suspend fun restoreBackup(backup: BackupData) = db.withTransaction {
        db.pendingTransactionDao().deleteAll()
        db.loanDao().deleteAll()
        db.accountDao().deleteAll()
        db.accountDao().insertAll(backup.accounts)
        db.accountDao().insertAllIdentifiers(backup.smsIdentifiers)
        db.transactionDao().insertAll(backup.transactions)
        db.loanDao().insertAll(backup.loans)
        if (backup.accounts.none { it.type == AccountType.CASH }) insertCashAccount()
    }

    // ---- Danger zone -----------------------------------------------------------------------

    /** Erases every account, transaction, loan, and pending item, then restores the Cash account. */
    suspend fun wipeAllData() {
        // Room refuses clearAllTables() on the main thread, which is where ViewModels call from.
        withContext(Dispatchers.IO) { db.clearAllTables() }
        insertCashAccount()
    }

    private suspend fun insertCashAccount() {
        db.accountDao().insert(AccountEntity(name = AppDatabase.CASH_ACCOUNT_NAME, type = AccountType.CASH))
    }
}

enum class SmsIngestOutcome {
    IGNORED,
    AUTO_ADDED,
    QUEUED_FOR_REVIEW,
    ALREADY_QUEUED
}
