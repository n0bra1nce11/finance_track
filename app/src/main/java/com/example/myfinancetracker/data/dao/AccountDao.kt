package com.example.myfinancetracker.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.example.myfinancetracker.data.model.AccountEntity
import com.example.myfinancetracker.data.model.SmsIdentifierEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {

    @Query("SELECT * FROM accounts ORDER BY type ASC, name ASC")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE archived = 0 ORDER BY type ASC, name ASC")
    fun observeActive(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE archived = 0")
    suspend fun getAllActiveOnce(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun getById(id: Long): AccountEntity?

    @Query("SELECT * FROM accounts WHERE id = :id")
    fun observeById(id: Long): Flow<AccountEntity?>

    @Query("SELECT * FROM accounts")
    suspend fun getAllOnce(): List<AccountEntity>

    @Insert
    suspend fun insertAll(accounts: List<AccountEntity>)

    @Insert
    suspend fun insertAllIdentifiers(identifiers: List<SmsIdentifierEntity>)

    /** Also removes every transaction and SMS identifier, through the foreign-key cascade. */
    @Query("DELETE FROM accounts")
    suspend fun deleteAll()

    @Insert
    suspend fun insert(account: AccountEntity): Long

    @Update
    suspend fun update(account: AccountEntity)

    @Delete
    suspend fun delete(account: AccountEntity)

    @Query("SELECT * FROM sms_identifiers WHERE accountId = :accountId")
    suspend fun getIdentifiersForAccount(accountId: Long): List<SmsIdentifierEntity>

    @Query("SELECT * FROM sms_identifiers")
    suspend fun getAllIdentifiers(): List<SmsIdentifierEntity>

    @Insert
    suspend fun insertIdentifier(identifier: SmsIdentifierEntity): Long

    @Delete
    suspend fun deleteIdentifier(identifier: SmsIdentifierEntity)

    @Query("DELETE FROM sms_identifiers WHERE accountId = :accountId")
    suspend fun deleteIdentifiersForAccount(accountId: Long)
}
