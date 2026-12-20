package com.prashanth.paisatrack.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TxnDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(txn: TxnEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(txns: List<TxnEntity>)

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<TxnEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<TxnEntity>>

    @Query("SELECT DISTINCT account FROM transactions WHERE account != 'Unknown'")
    suspend fun knownAccounts(): List<String>

    @Query("UPDATE transactions SET isTransfer = 1 WHERE id = :id")
    suspend fun markTransfer(id: Long)

    @Query("DELETE FROM transactions")
    suspend fun clear()

    @Query("SELECT COUNT(*) FROM transactions")
    suspend fun count(): Int
}
