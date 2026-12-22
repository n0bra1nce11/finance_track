package com.example.myfinancetracker.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.example.myfinancetracker.data.model.PendingStatus
import com.example.myfinancetracker.data.model.PendingTransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PendingTransactionDao {

    @Query("SELECT * FROM pending_transactions WHERE status = 'PENDING' ORDER BY detectedAt DESC")
    fun observePending(): Flow<List<PendingTransactionEntity>>

    @Query("SELECT COUNT(*) FROM pending_transactions WHERE status = 'PENDING'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT * FROM pending_transactions WHERE id = :id")
    suspend fun getById(id: Long): PendingTransactionEntity?

    @Query("SELECT * FROM pending_transactions WHERE dedupeHash = :hash AND status = :status")
    suspend fun getByDedupeHash(hash: String, status: PendingStatus = PendingStatus.PENDING): List<PendingTransactionEntity>

    @Insert
    suspend fun insert(pending: PendingTransactionEntity): Long

    @Update
    suspend fun update(pending: PendingTransactionEntity)

    @Delete
    suspend fun delete(pending: PendingTransactionEntity)

    @Query("DELETE FROM pending_transactions")
    suspend fun deleteAll()

    @Query("DELETE FROM pending_transactions WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)
}
