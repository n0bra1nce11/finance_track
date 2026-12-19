package com.example.myfinancetracker.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.example.myfinancetracker.data.model.TransactionEntity
import com.example.myfinancetracker.util.LoanCategories
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {

    @Query("SELECT * FROM transactions ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE accountId = :accountId ORDER BY date DESC, id DESC")
    fun observeForAccount(accountId: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE category IN ('${LoanCategories.LEND}', '${LoanCategories.BORROW}') ORDER BY date DESC, id DESC")
    fun observeLoans(): Flow<List<TransactionEntity>>

    @Query("UPDATE transactions SET isSettled = :settled WHERE id = :id")
    suspend fun setSettled(id: Long, settled: Boolean)

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: Long): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE dedupeHash = :hash")
    suspend fun getByDedupeHash(hash: String): List<TransactionEntity>

    @Query(
        """
        SELECT * FROM transactions
        WHERE accountId = :accountId AND amount = :amount AND date BETWEEN :fromDate AND :toDate
        """
    )
    suspend fun findSimilar(accountId: Long, amount: Double, fromDate: Long, toDate: Long): List<TransactionEntity>

    @Insert
    suspend fun insert(transaction: TransactionEntity): Long

    @Update
    suspend fun update(transaction: TransactionEntity)

    @Delete
    suspend fun delete(transaction: TransactionEntity)

    @Query("SELECT COUNT(*) FROM transactions WHERE accountId = :accountId")
    suspend fun countForAccount(accountId: Long): Int
}
