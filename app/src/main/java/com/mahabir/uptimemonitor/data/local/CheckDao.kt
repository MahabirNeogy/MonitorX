package com.mahabir.uptimemonitor.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface CheckDao {
    @Insert
    suspend fun insert(check: CheckEntity): Long

    @Query("""
        SELECT * FROM checks
        WHERE monitorId = :monitorId AND checkedAt > :since
        ORDER BY checkedAt ASC
        LIMIT :limit
    """)
    suspend fun getChecks(monitorId: Long, since: Long, limit: Int = 1000): List<CheckEntity>

    @Query("""
        SELECT * FROM checks
        WHERE monitorId = :monitorId
        ORDER BY checkedAt DESC
        LIMIT 1
    """)
    suspend fun getLatestCheck(monitorId: Long): CheckEntity?

    @Query("""
        SELECT * FROM checks
        WHERE monitorId = :monitorId
        ORDER BY checkedAt DESC
        LIMIT 1
    """)
    fun getLatestCheckFlow(monitorId: Long): Flow<CheckEntity?>

    @Query("""
        SELECT COUNT(*) FROM checks
        WHERE monitorId = :monitorId AND checkedAt > :since
    """)
    suspend fun getTotalChecks(monitorId: Long, since: Long): Int

    @Query("""
        SELECT COUNT(*) FROM checks
        WHERE monitorId = :monitorId AND checkedAt > :since AND status = 'up'
    """)
    suspend fun getUpChecks(monitorId: Long, since: Long): Int

    @Query("""
        SELECT AVG(responseTimeMs) FROM checks
        WHERE monitorId = :monitorId AND checkedAt > :since AND responseTimeMs IS NOT NULL
    """)
    suspend fun getAvgResponseTime(monitorId: Long, since: Long): Double?

    @Query("DELETE FROM checks WHERE checkedAt < :before")
    suspend fun purgeOldChecks(before: Long)

    @Query("""
        SELECT * FROM checks
        WHERE monitorId = :monitorId
        ORDER BY checkedAt DESC
        LIMIT :limit
    """)
    suspend fun getRecentChecks(monitorId: Long, limit: Int = 20): List<CheckEntity>
}
