package com.mahabir.uptimemonitor.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface MonitorDao {
    @Query("SELECT * FROM monitors ORDER BY createdAt DESC")
    fun getAllMonitors(): Flow<List<MonitorEntity>>

    @Query("SELECT * FROM monitors WHERE id = :id")
    suspend fun getMonitor(id: Long): MonitorEntity?

    @Query("SELECT * FROM monitors WHERE active = 1")
    suspend fun getActiveMonitors(): List<MonitorEntity>

    @Insert
    suspend fun insert(monitor: MonitorEntity): Long

    @Update
    suspend fun update(monitor: MonitorEntity)

    @Query("DELETE FROM monitors WHERE id = :id")
    suspend fun delete(id: Long)
}
