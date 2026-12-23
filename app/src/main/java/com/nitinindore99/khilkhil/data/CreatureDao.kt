package com.nitinindore99.khilkhil.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CreatureDao {
    @Query("SELECT * FROM creatures ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<CreatureEntity>>

    @Query("SELECT * FROM creatures WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CreatureEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CreatureEntity)

    @Query("UPDATE creatures SET name = :newName, qrDna = :newQrDna WHERE id = :id")
    suspend fun rename(id: String, newName: String, newQrDna: String)

    @Delete
    suspend fun delete(entity: CreatureEntity)
}
