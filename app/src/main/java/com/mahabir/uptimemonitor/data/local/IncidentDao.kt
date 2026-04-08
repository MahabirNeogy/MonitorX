package com.mahabir.uptimemonitor.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface IncidentDao {
    @Insert
    suspend fun insert(incident: IncidentEntity): Long

    @Query("""
        SELECT * FROM incidents
        WHERE monitorId = :monitorId AND resolvedAt IS NULL
        ORDER BY startedAt DESC
        LIMIT 1
    """)
    suspend fun getOpenIncident(monitorId: Long): IncidentEntity?

    @Query("""
        UPDATE incidents SET resolvedAt = :resolvedAt
        WHERE monitorId = :monitorId AND resolvedAt IS NULL
    """)
    suspend fun resolveIncidents(monitorId: Long, resolvedAt: Long = System.currentTimeMillis())

    @Query("""
        SELECT * FROM incidents
        WHERE monitorId = :monitorId
        ORDER BY startedAt DESC
        LIMIT :limit
    """)
    suspend fun getIncidents(monitorId: Long, limit: Int = 20): List<IncidentEntity>

    @Query("""
        SELECT * FROM incidents
        ORDER BY startedAt DESC
        LIMIT :limit
    """)
    fun getAllIncidents(limit: Int = 50): Flow<List<IncidentEntity>>

    @Query("""
        SELECT * FROM incidents
        ORDER BY startedAt DESC
        LIMIT :limit
    """)
    suspend fun getAllIncidentsList(limit: Int = 50): List<IncidentEntity>
}
