package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface StockDao {

    // --- Stock Items ---
    @Query("SELECT * FROM stock_items ORDER BY category ASC, name ASC")
    fun getAllItemsFlow(): Flow<List<StockItem>>

    @Query("SELECT * FROM stock_items")
    suspend fun getAllItems(): List<StockItem>

    @Query("SELECT * FROM stock_items WHERE id = :id")
    suspend fun getItemById(id: Int): StockItem?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: StockItem): Long

    @Update
    suspend fun updateItem(item: StockItem)

    @Delete
    suspend fun deleteItem(item: StockItem)

    @Query("DELETE FROM stock_items")
    suspend fun deleteAllItems()


    // --- Stock Transactions ---
    @Query("SELECT * FROM stock_transactions ORDER BY timestamp DESC")
    fun getAllTransactionsFlow(): Flow<List<StockTransaction>>

    @Query("SELECT * FROM stock_transactions WHERE itemId = :itemId ORDER BY timestamp DESC")
    fun getTransactionsForItemFlow(itemId: Int): Flow<List<StockTransaction>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: StockTransaction): Long

    @Delete
    suspend fun deleteTransaction(transaction: StockTransaction)

    @Query("DELETE FROM stock_transactions WHERE itemId = :itemId")
    suspend fun deleteTransactionsByItemId(itemId: Int)


    // --- Backup Logs ---
    @Query("SELECT * FROM backup_logs ORDER BY timestamp DESC")
    fun getAllBackupLogsFlow(): Flow<List<BackupLog>>

    @Query("SELECT * FROM backup_logs ORDER BY timestamp DESC LIMIT 5")
    fun getLatest5BackupLogsFlow(): Flow<List<BackupLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBackupLog(backup: BackupLog): Long

    @Delete
    suspend fun deleteBackupLog(backup: BackupLog)
}
