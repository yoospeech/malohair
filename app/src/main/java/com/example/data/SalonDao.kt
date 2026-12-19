package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HairstyleDao {
    @Query("SELECT * FROM hairstyles ORDER BY isCustom DESC, createdAt ASC")
    fun observeAll(): Flow<List<HairstyleEntity>>

    @Query("SELECT COUNT(*) FROM hairstyles")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<HairstyleEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: HairstyleEntity)

    @Query("DELETE FROM hairstyles WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface TryOnHistoryDao {
    @Query("SELECT * FROM tryon_history ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<TryOnHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: TryOnHistoryEntity)

    @Query("DELETE FROM tryon_history WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM tryon_history")
    suspend fun deleteAll()
}
