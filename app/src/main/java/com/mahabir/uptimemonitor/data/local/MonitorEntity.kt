package com.mahabir.uptimemonitor.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "monitors")
data class MonitorEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val url: String,
    val method: String = "GET",
    val intervalSeconds: Int = 300,
    val timeoutMs: Int = 10000,
    val expectedStatus: Int = 200,
    val active: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)
