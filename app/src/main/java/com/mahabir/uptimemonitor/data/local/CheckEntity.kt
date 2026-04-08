package com.mahabir.uptimemonitor.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "checks",
    foreignKeys = [ForeignKey(
        entity = MonitorEntity::class,
        parentColumns = ["id"],
        childColumns = ["monitorId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("monitorId", "checkedAt")]
)
data class CheckEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val monitorId: Long,
    val status: String, // "up" or "down"
    val statusCode: Int? = null,
    val responseTimeMs: Long? = null,
    val errorMessage: String? = null,
    val errorType: String? = null, // "network" or "site" — null when status is "up"
    val checkedAt: Long = System.currentTimeMillis()
)
