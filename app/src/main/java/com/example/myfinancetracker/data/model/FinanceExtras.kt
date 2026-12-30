package com.example.myfinancetracker.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "transfers", foreignKeys = [
    ForeignKey(entity = AccountEntity::class, parentColumns = ["id"], childColumns = ["fromAccountId"], onDelete = ForeignKey.CASCADE),
    ForeignKey(entity = AccountEntity::class, parentColumns = ["id"], childColumns = ["toAccountId"], onDelete = ForeignKey.CASCADE)
], indices = [Index("fromAccountId"), Index("toAccountId")])
data class TransferEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fromAccountId: Long,
    val toAccountId: Long,
    val amount: Double,
    val date: Long,
    val note: String? = null,
    val sourceDedupeHash: String? = null,
    val counterpartDedupeHash: String? = null
)

@Entity(tableName = "loan_repayments", foreignKeys = [
    ForeignKey(entity = LoanEntity::class, parentColumns = ["id"], childColumns = ["loanId"], onDelete = ForeignKey.CASCADE)
], indices = [Index("loanId")])
data class LoanRepaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val loanId: Long,
    val amount: Double,
    val date: Long,
    val note: String? = null
)

@Entity(tableName = "category_budgets", indices = [Index(value = ["category"], unique = true)])
data class CategoryBudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,
    val monthlyLimit: Double,
    val alertEnabled: Boolean = false,
    val lastAlertMonth: Long? = null
)

@Entity(tableName = "recurring_templates", foreignKeys = [
    ForeignKey(entity = AccountEntity::class, parentColumns = ["id"], childColumns = ["accountId"], onDelete = ForeignKey.CASCADE)
], indices = [Index("accountId")])
data class RecurringTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,
    val amount: Double,
    val type: TransactionType,
    val category: String? = null,
    val note: String? = null,
    val nextDate: Long,
    val frequency: String,
    val active: Boolean = true,
    val anchorDay: Int = 0
)

@Entity(tableName = "reconciliations", foreignKeys = [
    ForeignKey(entity = AccountEntity::class, parentColumns = ["id"], childColumns = ["accountId"], onDelete = ForeignKey.CASCADE)
], indices = [Index("accountId")])
data class ReconciliationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,
    val date: Long,
    val statementBalance: Double,
    val ledgerBalance: Double,
    val adjustmentTransactionId: Long? = null
)

@Entity(tableName = "category_rules")
data class CategoryRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val matchText: String,
    val matchField: String,
    val category: String,
    val priority: Int = 0,
    val enabled: Boolean = true
)
