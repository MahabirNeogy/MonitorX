package com.mahabir.uptimemonitor.ui

import com.mahabir.uptimemonitor.data.local.MonitorEntity

data class MonitorWithStatus(
    val monitor: MonitorEntity,
    val currentStatus: String? = null,     // "up", "down", or null
    val lastResponseTime: Long? = null,
    val lastCheckedAt: Long? = null,
    val uptime24h: Double? = null,
    val uptime7d: Double? = null,
    val uptime30d: Double? = null
)
