package com.example.myfinancetracker.data.repository

import android.content.Context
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
import com.example.myfinancetracker.data.model.TransferEntity
import com.example.myfinancetracker.data.model.LoanRepaymentEntity
import com.example.myfinancetracker.data.model.CategoryBudgetEntity
import com.example.myfinancetracker.data.model.RecurringTemplateEntity
import com.example.myfinancetracker.data.model.ReconciliationEntity
import com.example.myfinancetracker.data.model.CategoryRuleEntity
import com.example.myfinancetracker.util.AccountBalances
import com.example.myfinancetracker.util.FinanceCalculations
import com.example.myfinancetracker.util.AppPreferences
import com.example.myfinancetracker.util.RecurringSchedule
import com.example.myfinancetracker.util.TransferConversion
import com.example.myfinancetracker.util.TransferValidation
import com.example.myfinancetracker.notifications.NotificationHelper
import com.example.myfinancetracker.sms.DedupeUtil
import com.example.myfinancetracker.sms.SmsParser
import com.example.myfinancetracker.util.DateUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId

/**
 * Single entry point for every read and write against the local database. UI layers never
 * touch Room directly. All amounts and dates are validated here before anything is persisted;
 * nothing in this class ever talks to the network.
 */
class FinanceRepository(private val db: AppDatabase, private val context: Context? = null) {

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
        db.transactionDao().countForAccount(accountId) + db.extrasDao().transfers().count {
            it.fromAccountId == accountId || it.toAccountId == accountId
        }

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
        val id = db.transactionDao().insert(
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
        maybeNotifyBudget(category, date)
        return id
    }

    suspend fun updateTransaction(transaction: TransactionEntity) {
        validateAmount(transaction.amount)
        require(db.accountDao().getById(transaction.accountId) != null) { "Selected account no longer exists" }
        db.transactionDao().update(transaction)
        maybeNotifyBudget(transaction.category, transaction.date)
    }

    suspend fun deleteTransaction(transaction: TransactionEntity) {
        db.transactionDao().delete(transaction)
    }

    suspend fun transferCounterparts(transactionId: Long): List<TransactionEntity> {
        val transaction = db.transactionDao().getById(transactionId) ?: return emptyList()
        return TransferConversion.counterpartCandidates(transaction, db.transactionDao().getAllOnce())
    }

    /** Replaces one or two income/expense rows with a single account-to-account movement. */
    suspend fun convertTransactionToTransfer(transactionId: Long, otherAccountId: Long, counterpartId: Long?): Long = db.withTransaction {
        val transaction = db.transactionDao().getById(transactionId) ?: throw IllegalArgumentException("Transaction no longer exists")
        val transfer = TransferConversion.transfer(transaction, otherAccountId)
        val from = db.accountDao().getById(transfer.fromAccountId)
        val to = db.accountDao().getById(transfer.toAccountId)
        validateAmount(transfer.amount)
        require(from != null && to != null) { "An account no longer exists" }
        require(otherAccountId != transaction.accountId) { "Choose another account" }
        require(db.accountDao().getById(otherAccountId)?.archived == false) { "Choose an active other account" }
        val counterpart = counterpartId?.let { db.transactionDao().getById(it) ?: throw IllegalArgumentException("Matching transaction no longer exists") }
        if (counterpart != null) require(counterpart.accountId == otherAccountId && counterpart in transferCounterparts(transactionId)) {
            "Choose a matching transaction from the other account"
        }
        val savedTransfer = transfer.copy(
            note = if (counterpart?.originalMessage != null) listOfNotNull(transfer.note, counterpart.originalMessage).joinToString("\n") else transfer.note,
            sourceDedupeHash = transaction.dedupeHash.takeIf { transaction.source != TransactionSource.MANUAL },
            counterpartDedupeHash = counterpart?.dedupeHash?.takeIf { counterpart.source != TransactionSource.MANUAL }
        )
        val transferId = db.extrasDao().insertTransfer(savedTransfer)
        db.transactionDao().delete(transaction)
        if (counterpart != null) db.transactionDao().delete(counterpart)
        transferId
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

    suspend fun updateLoan(loan: LoanEntity) = db.withTransaction {
        validateLoan(loan)
        val paid = db.extrasDao().repayments().filter { it.loanId == loan.id }.sumOf { it.amount }
        require(paid <= loan.amount + 0.000001) {
            "Loan amount cannot be less than repayments already recorded"
        }
        db.loanDao().update(if (paid > 0) loan.copy(isSettled = paid >= loan.amount - 0.000001) else loan)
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

        if (db.extrasDao().countTransfersWithHash(hash) > 0) return SmsIngestOutcome.ALREADY_RECORDED

        val existingTx = db.transactionDao().getByDedupeHash(hash).firstOrNull()
        val alreadyPending = db.pendingTransactionDao().getByDedupeHash(hash).firstOrNull()
        if (alreadyPending != null) return SmsIngestOutcome.ALREADY_QUEUED

        val match = findAccountForSender(sender, parsed.accountLast4)

        val canAutoAdd = existingTx == null &&
            parsed.confidence == ParseConfidence.HIGH &&
            parsed.type != null &&
            !SmsParser.mentionsPossibleTransfer(trimmedBody) &&
            match is AccountMatch.Single

        if (canAutoAdd) {
            val accountId = (match as AccountMatch.Single).accountId
            val category = suggestCategory(sender, parsed.counterparty)
            db.transactionDao().insert(
                TransactionEntity(
                    accountId = accountId,
                    amount = parsed.amount!!,
                    type = parsed.type!!,
                    date = date,
                    source = TransactionSource.SMS_AUTO,
                    category = category,
                    referenceId = parsed.referenceId,
                    counterparty = parsed.counterparty,
                    smsSender = sender.trim().takeIf { it.isNotEmpty() },
                    dedupeHash = hash
                )
            )
            maybeNotifyBudget(category, date)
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
        maybeNotifyBudget(category, date)
        return id
    }

    suspend fun acceptPendingAsTransfer(
        pendingId: Long,
        fromAccountId: Long,
        toAccountId: Long,
        amount: Double,
        date: Long,
        note: String?,
        keepOriginalMessage: Boolean,
        counterpartId: Long? = null
    ): Long = db.withTransaction {
        val pending = db.pendingTransactionDao().getById(pendingId) ?: throw IllegalArgumentException("Message no longer needs review")
        require(pending.possibleDuplicateOfTransactionId?.let { db.transactionDao().getById(it) } == null) {
            "This SMS is already recorded. Open the existing transaction and make it a self bank transfer instead."
        }
        val transfer = TransferEntity(
            fromAccountId = fromAccountId,
            toAccountId = toAccountId,
            amount = amount,
            date = date,
            note = listOfNotNull(note?.trim()?.takeIf { it.isNotEmpty() }, pending.rawMessageBody.takeIf { keepOriginalMessage }).joinToString("\n").ifBlank { null },
            sourceDedupeHash = pending.dedupeHash
        )
        TransferValidation.validate(transfer, db.accountDao().getById(fromAccountId), db.accountDao().getById(toAccountId), null)
        val counterpart = counterpartId?.let { db.transactionDao().getById(it) ?: throw IllegalArgumentException("Matching transaction no longer exists") }
        if (counterpart != null) require(counterpart in TransferConversion.pendingCounterpartCandidates(pending, fromAccountId, toAccountId, amount, date, db.transactionDao().getAllOnce())) {
            "Choose a matching entry from the other bank"
        }
        val savedTransfer = transfer.copy(
            note = if (counterpart?.originalMessage != null) listOfNotNull(transfer.note, counterpart.originalMessage).joinToString("\n") else transfer.note,
            counterpartDedupeHash = counterpart?.dedupeHash?.takeIf { counterpart.source != TransactionSource.MANUAL }
        )
        val id = db.extrasDao().insertTransfer(savedTransfer)
        db.pendingTransactionDao().delete(pending)
        if (counterpart != null) db.transactionDao().delete(counterpart)
        id
    }

    suspend fun pendingTransferCounterparts(pendingId: Long, fromAccountId: Long, toAccountId: Long, amount: Double, date: Long): List<TransactionEntity> {
        val pending = db.pendingTransactionDao().getById(pendingId) ?: return emptyList()
        return TransferConversion.pendingCounterpartCandidates(pending, fromAccountId, toAccountId, amount, date, db.transactionDao().getAllOnce())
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

    // ---- Additional local finance tools ----------------------------------------------------

    fun observeTransfers(): Flow<List<TransferEntity>> = db.extrasDao().observeTransfers()
    fun observeRepayments(): Flow<List<LoanRepaymentEntity>> = db.extrasDao().observeRepayments()
    fun observeBudgets(): Flow<List<CategoryBudgetEntity>> = db.extrasDao().observeBudgets()
    fun observeRecurring(): Flow<List<RecurringTemplateEntity>> = db.extrasDao().observeRecurring()
    fun observeReconciliations(): Flow<List<ReconciliationEntity>> = db.extrasDao().observeReconciliations()
    fun observeRules(): Flow<List<CategoryRuleEntity>> = db.extrasDao().observeRules()

    suspend fun saveTransfer(item: TransferEntity): Long = db.withTransaction {
        val from = db.accountDao().getById(item.fromAccountId)
        val to = db.accountDao().getById(item.toAccountId)
        val previous = if (item.id == 0L) null else db.extrasDao().transfers().firstOrNull { it.id == item.id }
        com.example.myfinancetracker.util.TransferValidation.validate(item, from, to, previous)
        if (item.id == 0L) db.extrasDao().insertTransfer(item) else {
            db.extrasDao().updateTransfer(item)
            item.id
        }
    }

    suspend fun deleteTransfer(item: TransferEntity) = db.extrasDao().deleteTransfer(item)

    suspend fun saveRepayment(item: LoanRepaymentEntity): Long = db.withTransaction {
        validateAmount(item.amount)
        val loan = db.loanDao().getById(item.loanId) ?: throw IllegalArgumentException("Loan no longer exists")
        val other = db.extrasDao().repayments().filter { it.loanId == item.loanId && it.id != item.id }
        require(other.sumOf { it.amount } + item.amount <= loan.amount + 0.000001) { "Repayments cannot exceed the loan amount" }
        val id = if (item.id == 0L) db.extrasDao().insertRepayment(item) else {
            db.extrasDao().updateRepayment(item)
            item.id
        }
        val total = other.sumOf { it.amount } + item.amount
        db.loanDao().setSettled(loan.id, total >= loan.amount - 0.000001)
        id
    }

    suspend fun deleteRepayment(item: LoanRepaymentEntity) = db.withTransaction {
        db.extrasDao().deleteRepayment(item)
        val loan = db.loanDao().getById(item.loanId)
        if (loan != null) {
            val remainingPaid = db.extrasDao().repayments().filter { it.loanId == item.loanId }.sumOf { it.amount }
            db.loanDao().setSettled(item.loanId, remainingPaid >= loan.amount - 0.000001 && remainingPaid > 0)
        }
    }

    suspend fun saveBudget(item: CategoryBudgetEntity): Long {
        require(item.category.isNotBlank()) { "Enter a category" }
        validateAmount(item.monthlyLimit)
        require(db.extrasDao().budgets().none { it.id != item.id && it.category.equals(item.category.trim(), ignoreCase = true) }) {
            "A budget for this category already exists"
        }
        val id = if (item.id == 0L) db.extrasDao().insertBudget(item.copy(category = item.category.trim())) else {
            db.extrasDao().updateBudget(item.copy(category = item.category.trim()))
            item.id
        }
        maybeNotifyBudget(item.category, DateUtil.now())
        return id
    }

    private suspend fun maybeNotifyBudget(category: String?, transactionDate: Long) {
        val appContext = context ?: return
        if (category.isNullOrBlank()) return
        val now = DateUtil.now()
        val monthStart = DateUtil.startOfMonth(now)
        if (transactionDate < monthStart || transactionDate >= DateUtil.startOfMonthsAgo(-1, now)) return
        val budget = db.extrasDao().budgets().firstOrNull { it.category.equals(category, ignoreCase = true) } ?: return
        if (!budget.alertEnabled || budget.lastAlertMonth == monthStart) return
        val spent = FinanceCalculations.spentThisMonth(category, db.transactionDao().getAllOnce(), now)
        if (spent > budget.monthlyLimit && NotificationHelper.notifyBudgetExceeded(appContext, budget.category, AppPreferences(appContext).appLockEnabled)) {
            db.extrasDao().updateBudget(budget.copy(lastAlertMonth = monthStart))
        }
    }

    suspend fun deleteBudget(item: CategoryBudgetEntity) = db.extrasDao().deleteBudget(item)

    suspend fun saveRecurring(item: RecurringTemplateEntity): Long {
        validateAmount(item.amount)
        require(item.frequency in listOf("DAILY", "WEEKLY", "MONTHLY")) { "Choose a frequency" }
        require(db.accountDao().getById(item.accountId) != null) { "Account no longer exists" }
        val normalized = if (item.anchorDay == 0) item.copy(anchorDay = Instant.ofEpochMilli(item.nextDate).atZone(ZoneId.systemDefault()).dayOfMonth) else item
        return if (item.id == 0L) db.extrasDao().insertRecurring(normalized) else {
            db.extrasDao().updateRecurring(normalized)
            item.id
        }
    }

    suspend fun deleteRecurring(item: RecurringTemplateEntity) = db.extrasDao().deleteRecurring(item)

    suspend fun resolveRecurring(item: RecurringTemplateEntity, confirm: Boolean) {
        db.withTransaction {
            val current = db.extrasDao().recurring().firstOrNull { it.id == item.id }
                ?: throw IllegalArgumentException("Schedule no longer exists")
            require(current.active && current.nextDate == item.nextDate) { "This occurrence was already resolved" }
            require(current.nextDate <= DateUtil.now()) { "This occurrence is not due yet" }
            if (confirm) {
                val hash = DedupeUtil.fingerprint("recurring:${current.id}", current.type, current.amount, current.nextDate, null)
                db.transactionDao().insert(TransactionEntity(
                    accountId = current.accountId, amount = current.amount, type = current.type,
                    date = current.nextDate, category = current.category, note = current.note,
                    source = TransactionSource.MANUAL, dedupeHash = hash
                ))
            }
            db.extrasDao().updateRecurring(current.copy(nextDate = RecurringSchedule.nextDate(current)))
        }
        if (confirm) maybeNotifyBudget(item.category, item.nextDate)
    }

    suspend fun reconcile(accountId: Long, date: Long, statementBalance: Double, addAdjustment: Boolean): ReconciliationEntity = db.withTransaction {
        require(statementBalance.isFinite()) { "Enter a valid statement balance" }
        val account = db.accountDao().getById(accountId) ?: throw IllegalArgumentException("Account no longer exists")
        require(account.openingBalance != null && (account.openingBalanceDate == null || date >= account.openingBalanceDate)) {
            "Set an opening balance on or before this date first"
        }
        val transactions = db.transactionDao().getAllOnce().filter { it.date <= date }
        val transfers = db.extrasDao().transfers().filter { it.date <= date }
        val ledger = AccountBalances.compute(account, transactions, transfers).balance!!
        val difference = statementBalance - ledger
        val adjustmentId = if (addAdjustment && kotlin.math.abs(difference) >= 0.005) {
            db.transactionDao().insert(TransactionEntity(
                accountId = accountId, amount = kotlin.math.abs(difference),
                type = if (difference > 0) TransactionType.INCOME else TransactionType.EXPENSE,
                date = date, category = "Reconciliation adjustment", note = "Statement balance adjustment",
                source = TransactionSource.MANUAL,
                dedupeHash = DedupeUtil.fingerprint("reconcile:$accountId", if (difference > 0) TransactionType.INCOME else TransactionType.EXPENSE, kotlin.math.abs(difference), date, null)
            ))
        } else null
        val record = ReconciliationEntity(accountId = accountId, date = date, statementBalance = statementBalance, ledgerBalance = ledger, adjustmentTransactionId = adjustmentId)
        db.extrasDao().insertReconciliation(record)
        record
    }

    suspend fun saveRule(item: CategoryRuleEntity): Long {
        require(item.matchText.isNotBlank() && item.category.isNotBlank()) { "Enter match text and category" }
        require(item.matchField in listOf("MERCHANT", "SENDER")) { "Choose a match field" }
        return if (item.id == 0L) db.extrasDao().insertRule(item.copy(matchText = item.matchText.trim(), category = item.category.trim())) else {
            db.extrasDao().updateRule(item.copy(matchText = item.matchText.trim(), category = item.category.trim()))
            item.id
        }
    }

    suspend fun deleteRule(item: CategoryRuleEntity) = db.extrasDao().deleteRule(item)

    suspend fun suggestCategory(sender: String?, counterparty: String?): String? =
        db.extrasDao().rules().firstOrNull { rule ->
            rule.enabled && when (rule.matchField) {
                "SENDER" -> sender?.contains(rule.matchText, ignoreCase = true) == true
                else -> counterparty?.contains(rule.matchText, ignoreCase = true) == true
            }
        }?.category

    // ---- Backup and restore ----------------------------------------------------------------

    suspend fun createBackup(): BackupData = db.withTransaction {
        BackupData(
            exportedAt = System.currentTimeMillis(),
            accounts = db.accountDao().getAllOnce(),
            smsIdentifiers = db.accountDao().getAllIdentifiers(),
            transactions = db.transactionDao().getAllOnce(),
            loans = db.loanDao().getAllOnce(),
            transfers = db.extrasDao().transfers(),
            repayments = db.extrasDao().repayments(),
            budgets = db.extrasDao().budgets(),
            recurring = db.extrasDao().recurring(),
            reconciliations = db.extrasDao().reconciliations(),
            categoryRules = db.extrasDao().rules()
        )
    }

    /**
     * Replaces everything currently in the app with [backup]. It's one database transaction, so
     * if any part fails the existing data stays exactly as it was. The review queue is cleared
     * too, because its items point at accounts and transactions that no longer exist.
     */
    suspend fun restoreBackup(backup: BackupData) = db.withTransaction {
        db.pendingTransactionDao().deleteAll()
        db.extrasDao().clearRepayments()
        db.extrasDao().clearTransfers()
        db.extrasDao().clearRecurring()
        db.extrasDao().clearReconciliations()
        db.extrasDao().clearBudgets()
        db.extrasDao().clearRules()
        db.loanDao().deleteAll()
        db.accountDao().deleteAll()
        db.accountDao().insertAll(backup.accounts)
        db.accountDao().insertAllIdentifiers(backup.smsIdentifiers)
        db.transactionDao().insertAll(backup.transactions)
        db.loanDao().insertAll(backup.loans)
        db.extrasDao().insertTransfers(backup.transfers)
        db.extrasDao().insertRepayments(backup.repayments)
        db.extrasDao().insertBudgets(backup.budgets)
        db.extrasDao().insertRecurringAll(backup.recurring)
        db.extrasDao().insertReconciliations(backup.reconciliations)
        db.extrasDao().insertRules(backup.categoryRules)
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
    ALREADY_QUEUED,
    ALREADY_RECORDED
}
