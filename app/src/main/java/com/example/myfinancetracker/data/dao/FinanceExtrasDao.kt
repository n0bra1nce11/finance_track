package com.example.myfinancetracker.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.example.myfinancetracker.data.model.CategoryBudgetEntity
import com.example.myfinancetracker.data.model.CategoryRuleEntity
import com.example.myfinancetracker.data.model.LoanRepaymentEntity
import com.example.myfinancetracker.data.model.ReconciliationEntity
import com.example.myfinancetracker.data.model.RecurringTemplateEntity
import com.example.myfinancetracker.data.model.TransferEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FinanceExtrasDao {
    @Query("SELECT * FROM transfers ORDER BY date DESC, id DESC") fun observeTransfers(): Flow<List<TransferEntity>>
    @Query("SELECT * FROM transfers") suspend fun transfers(): List<TransferEntity>
    @Query("SELECT COUNT(*) FROM transfers WHERE sourceDedupeHash = :hash OR counterpartDedupeHash = :hash") suspend fun countTransfersWithHash(hash: String): Int
    @Insert suspend fun insertTransfer(item: TransferEntity): Long
    @Update suspend fun updateTransfer(item: TransferEntity)
    @Delete suspend fun deleteTransfer(item: TransferEntity)
    @Insert suspend fun insertTransfers(items: List<TransferEntity>)
    @Query("DELETE FROM transfers") suspend fun clearTransfers()

    @Query("SELECT * FROM loan_repayments ORDER BY date DESC, id DESC") fun observeRepayments(): Flow<List<LoanRepaymentEntity>>
    @Query("SELECT * FROM loan_repayments") suspend fun repayments(): List<LoanRepaymentEntity>
    @Insert suspend fun insertRepayment(item: LoanRepaymentEntity): Long
    @Update suspend fun updateRepayment(item: LoanRepaymentEntity)
    @Delete suspend fun deleteRepayment(item: LoanRepaymentEntity)
    @Insert suspend fun insertRepayments(items: List<LoanRepaymentEntity>)
    @Query("DELETE FROM loan_repayments") suspend fun clearRepayments()

    @Query("SELECT * FROM category_budgets ORDER BY category") fun observeBudgets(): Flow<List<CategoryBudgetEntity>>
    @Query("SELECT * FROM category_budgets") suspend fun budgets(): List<CategoryBudgetEntity>
    @Insert suspend fun insertBudget(item: CategoryBudgetEntity): Long
    @Update suspend fun updateBudget(item: CategoryBudgetEntity)
    @Delete suspend fun deleteBudget(item: CategoryBudgetEntity)
    @Insert suspend fun insertBudgets(items: List<CategoryBudgetEntity>)
    @Query("DELETE FROM category_budgets") suspend fun clearBudgets()

    @Query("SELECT * FROM recurring_templates ORDER BY nextDate, id") fun observeRecurring(): Flow<List<RecurringTemplateEntity>>
    @Query("SELECT * FROM recurring_templates") suspend fun recurring(): List<RecurringTemplateEntity>
    @Insert suspend fun insertRecurring(item: RecurringTemplateEntity): Long
    @Update suspend fun updateRecurring(item: RecurringTemplateEntity)
    @Delete suspend fun deleteRecurring(item: RecurringTemplateEntity)
    @Insert suspend fun insertRecurringAll(items: List<RecurringTemplateEntity>)
    @Query("DELETE FROM recurring_templates") suspend fun clearRecurring()

    @Query("SELECT * FROM reconciliations ORDER BY date DESC, id DESC") fun observeReconciliations(): Flow<List<ReconciliationEntity>>
    @Query("SELECT * FROM reconciliations") suspend fun reconciliations(): List<ReconciliationEntity>
    @Insert suspend fun insertReconciliation(item: ReconciliationEntity): Long
    @Insert suspend fun insertReconciliations(items: List<ReconciliationEntity>)
    @Query("DELETE FROM reconciliations") suspend fun clearReconciliations()

    @Query("SELECT * FROM category_rules ORDER BY priority DESC, id ASC") fun observeRules(): Flow<List<CategoryRuleEntity>>
    @Query("SELECT * FROM category_rules ORDER BY priority DESC, id ASC") suspend fun rules(): List<CategoryRuleEntity>
    @Insert suspend fun insertRule(item: CategoryRuleEntity): Long
    @Update suspend fun updateRule(item: CategoryRuleEntity)
    @Delete suspend fun deleteRule(item: CategoryRuleEntity)
    @Insert suspend fun insertRules(items: List<CategoryRuleEntity>)
    @Query("DELETE FROM category_rules") suspend fun clearRules()
}
