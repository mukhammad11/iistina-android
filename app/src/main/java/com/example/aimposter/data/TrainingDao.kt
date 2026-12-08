package com.example.aimposter.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface TrainingDao {
    // Вот эти две функции нужно было добавить:
    @Query("SELECT * FROM training_items")
    suspend fun getAll(): List<TrainingItem>

    @Query("DELETE FROM training_items")
    suspend fun clearAll()
    // -------------------------------------------

    @Query("SELECT * FROM training_items ORDER BY RANDOM() LIMIT 1")
    suspend fun random(): TrainingItem?

    @Query("SELECT COUNT(*) FROM training_items")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<TrainingItem>)
}