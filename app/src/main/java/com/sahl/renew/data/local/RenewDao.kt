package com.sahl.renew.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RenewDao {

    @Query("SELECT * FROM renewal_items ORDER BY dueDateIso ASC")
    fun observeAllItems(): Flow<List<RenewalItemEntity>>

    @Query("SELECT * FROM renewal_items ORDER BY dueDateIso ASC")
    suspend fun getAllItemsOnce(): List<RenewalItemEntity>

    @Query("SELECT * FROM renewal_items WHERE status = 'ACTIVE' ORDER BY dueDateIso ASC")
    suspend fun getActiveItemsOnce(): List<RenewalItemEntity>

    @Query("SELECT * FROM renewal_items WHERE id = :id LIMIT 1")
    fun observeItemById(id: Long): Flow<RenewalItemEntity?>

    @Query("SELECT * FROM renewal_items WHERE id = :id LIMIT 1")
    suspend fun getItemById(id: Long): RenewalItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: RenewalItemEntity): Long

    @Update
    suspend fun updateItem(item: RenewalItemEntity)

    @Delete
    suspend fun deleteItem(item: RenewalItemEntity)

    @Query("DELETE FROM renewal_items WHERE id = :id")
    suspend fun deleteItemById(id: Long)

    @Query("DELETE FROM renewal_items")
    suspend fun clearAllItems()

    @Query("SELECT * FROM renewal_history WHERE itemId = :itemId ORDER BY renewedDateIso DESC, id DESC")
    fun observeHistoryForItem(itemId: Long): Flow<List<RenewalHistoryEntity>>

    @Query("SELECT * FROM renewal_history ORDER BY renewedDateIso DESC, id DESC")
    suspend fun getAllHistoryOnce(): List<RenewalHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entry: RenewalHistoryEntity): Long

    @Query("DELETE FROM renewal_history")
    suspend fun clearAllHistory()
}
