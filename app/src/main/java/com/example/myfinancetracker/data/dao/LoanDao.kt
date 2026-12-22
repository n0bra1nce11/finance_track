package com.example.myfinancetracker.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.example.myfinancetracker.data.model.LoanEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LoanDao {

    @Query("SELECT * FROM loans ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<LoanEntity>>

    @Query("SELECT * FROM loans WHERE id = :id")
    suspend fun getById(id: Long): LoanEntity?

    @Query("SELECT * FROM loans")
    suspend fun getAllOnce(): List<LoanEntity>

    @Query("SELECT * FROM loans WHERE isSettled = 0 AND dueDate IS NOT NULL")
    suspend fun getUnsettledWithDueDate(): List<LoanEntity>

    @Insert
    suspend fun insertAll(loans: List<LoanEntity>)

    @Query("DELETE FROM loans")
    suspend fun deleteAll()

    @Insert
    suspend fun insert(loan: LoanEntity): Long

    @Update
    suspend fun update(loan: LoanEntity)

    @Delete
    suspend fun delete(loan: LoanEntity)

    @Query("UPDATE loans SET isSettled = :settled WHERE id = :id")
    suspend fun setSettled(id: Long, settled: Boolean)
}
