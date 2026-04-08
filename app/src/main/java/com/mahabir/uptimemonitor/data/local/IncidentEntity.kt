package com.mahabir.uptimemonitor.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "incidents",
    foreignKeys = [ForeignKey(
        entity = MonitorEntity::class,
        parentColumns = ["id"],
        childColumns = ["monitorId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("monitorId", "startedAt")]
)
data class IncidentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val monitorId: Long,
    val startedAt: Long = System.currentTimeMillis(),
    val resolvedAt: Long? = null,
    val cause: String? = null
)
