package com.example.drivingassistant.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface PendingWarningDao {

    @Insert(
        onConflict = OnConflictStrategy.REPLACE
    )
    suspend fun insert(
        warning: PendingWarningEntity
    ): Long

    @Query(
        """
        SELECT * FROM pending_warnings
        ORDER BY createdAt ASC
        """
    )
    suspend fun getAll(): List<PendingWarningEntity>

    @Query(
        """
        SELECT * FROM pending_warnings
        ORDER BY createdAt ASC
        LIMIT 1
        """
    )
    suspend fun getFirst(): PendingWarningEntity?

    @Delete
    suspend fun delete(
        warning: PendingWarningEntity
    )

    @Query(
        """
        DELETE FROM pending_warnings
        WHERE id = :id
        """
    )
    suspend fun deleteById(
        id: Long
    )

    @Query(
        """
        SELECT COUNT(*) FROM pending_warnings
        """
    )
    suspend fun count(): Int
}