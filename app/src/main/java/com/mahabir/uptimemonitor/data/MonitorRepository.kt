package com.mahabir.uptimemonitor.data

import com.mahabir.uptimemonitor.data.local.*
import kotlinx.coroutines.flow.Flow

class MonitorRepository(private val db: AppDatabase) {
    private val monitorDao = db.monitorDao()
    private val checkDao = db.checkDao()
    private val incidentDao = db.incidentDao()

    fun getAllMonitors(): Flow<List<MonitorEntity>> = monitorDao.getAllMonitors()

    suspend fun getMonitor(id: Long): MonitorEntity? = monitorDao.getMonitor(id)

    suspend fun createMonitor(monitor: MonitorEntity): Long = monitorDao.insert(monitor)

    suspend fun updateMonitor(monitor: MonitorEntity) = monitorDao.update(monitor)

    suspend fun deleteMonitor(id: Long) = monitorDao.delete(id)

    suspend fun getLatestCheck(monitorId: Long): CheckEntity? = checkDao.getLatestCheck(monitorId)

    fun getLatestCheckFlow(monitorId: Long): Flow<CheckEntity?> = checkDao.getLatestCheckFlow(monitorId)

    suspend fun getChecks(monitorId: Long, hours: Int = 24): List<CheckEntity> {
        val since = System.currentTimeMillis() - hours * 3600_000L
        return checkDao.getChecks(monitorId, since)
    }

    suspend fun getRecentChecks(monitorId: Long, limit: Int = 20): List<CheckEntity> =
        checkDao.getRecentChecks(monitorId, limit)

    suspend fun getUptimePercent(monitorId: Long, hours: Int): Double? {
        val since = System.currentTimeMillis() - hours * 3600_000L
        val total = checkDao.getTotalChecks(monitorId, since)
        if (total == 0) return null
        val up = checkDao.getUpChecks(monitorId, since)
        return (up.toDouble() / total * 100).let { Math.round(it * 100) / 100.0 }
    }

    suspend fun getAvgResponseTime(monitorId: Long, hours: Int = 24): Double? {
        val since = System.currentTimeMillis() - hours * 3600_000L
        return checkDao.getAvgResponseTime(monitorId, since)
    }

    suspend fun getIncidents(monitorId: Long): List<IncidentEntity> =
        incidentDao.getIncidents(monitorId)

    fun getAllIncidents(): Flow<List<IncidentEntity>> = incidentDao.getAllIncidents()

    suspend fun getAllIncidentsList(): List<IncidentEntity> = incidentDao.getAllIncidentsList()
}
