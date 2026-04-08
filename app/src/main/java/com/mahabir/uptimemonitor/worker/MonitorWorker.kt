package com.mahabir.uptimemonitor.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.work.*
import com.mahabir.uptimemonitor.R
import com.mahabir.uptimemonitor.data.local.AppDatabase
import com.mahabir.uptimemonitor.data.local.CheckEntity
import com.mahabir.uptimemonitor.data.local.IncidentEntity
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class MonitorWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    companion object {
        const val KEY_MONITOR_ID = "monitor_id"
        const val CHANNEL_ID = "uptime_alerts"

        fun buildWorkName(monitorId: Long) = "monitor_$monitorId"

        fun enqueue(context: Context, monitorId: Long, intervalSeconds: Int) {
            val request = PeriodicWorkRequestBuilder<MonitorWorker>(
                intervalSeconds.toLong(), TimeUnit.SECONDS
            )
                .setInputData(workDataOf(KEY_MONITOR_ID to monitorId))
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .addTag("monitor")
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                buildWorkName(monitorId),
                ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
                request
            )
        }

        fun cancel(context: Context, monitorId: Long) {
            WorkManager.getInstance(context).cancelUniqueWork(buildWorkName(monitorId))
        }

        fun createNotificationChannel(context: Context) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Uptime Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications when monitors go down or recover"
            }
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    override suspend fun doWork(): Result {
        val monitorId = inputData.getLong(KEY_MONITOR_ID, -1)
        if (monitorId == -1L) return Result.failure()

        val db = AppDatabase.getInstance(applicationContext)
        val monitor = db.monitorDao().getMonitor(monitorId) ?: return Result.failure()

        if (!monitor.active) return Result.success()

        val client = OkHttpClient.Builder()
            .connectTimeout(monitor.timeoutMs.toLong(), TimeUnit.MILLISECONDS)
            .readTimeout(monitor.timeoutMs.toLong(), TimeUnit.MILLISECONDS)
            .followRedirects(true)
            .build()

        val startTime = System.currentTimeMillis()
        var status = "up"
        var statusCode: Int? = null
        var responseTimeMs: Long? = null
        var errorMessage: String? = null

        try {
            val requestBuilder = Request.Builder()
                .url(monitor.url)
                .header("User-Agent", "UptimeMonitor/1.0")

            when (monitor.method) {
                "HEAD" -> requestBuilder.head()
                "POST" -> requestBuilder.post(okhttp3.RequestBody.create(null, ByteArray(0)))
                else -> requestBuilder.get()
            }

            val response = client.newCall(requestBuilder.build()).execute()
            responseTimeMs = System.currentTimeMillis() - startTime
            statusCode = response.code
            response.close()

            if (statusCode != monitor.expectedStatus) {
                status = "down"
                errorMessage = "Expected ${monitor.expectedStatus}, got $statusCode"
            }
        } catch (e: Exception) {
            responseTimeMs = System.currentTimeMillis() - startTime
            status = "down"
            errorMessage = e.message ?: "Unknown error"
        }

        // Save check result
        db.checkDao().insert(
            CheckEntity(
                monitorId = monitorId,
                status = status,
                statusCode = statusCode,
                responseTimeMs = responseTimeMs,
                errorMessage = errorMessage
            )
        )

        // Handle incident state transitions
        val openIncident = db.incidentDao().getOpenIncident(monitorId)

        if (status == "down" && openIncident == null) {
            db.incidentDao().insert(
                IncidentEntity(monitorId = monitorId, cause = errorMessage)
            )
            sendNotification(
                "${monitor.name} is DOWN",
                errorMessage ?: "Check failed"
            )
        } else if (status == "up" && openIncident != null) {
            db.incidentDao().resolveIncidents(monitorId)
            val duration = System.currentTimeMillis() - openIncident.startedAt
            sendNotification(
                "${monitor.name} is back UP",
                "Recovered after ${formatDuration(duration)}. Response: ${responseTimeMs}ms"
            )
        }

        return Result.success()
    }

    private fun sendNotification(title: String, message: String) {
        val notificationManager =
            applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(System.currentTimeMillis().toInt(), notification)
    }

    private fun formatDuration(ms: Long): String {
        val seconds = ms / 1000
        return when {
            seconds < 60 -> "${seconds}s"
            seconds < 3600 -> "${seconds / 60}m ${seconds % 60}s"
            else -> "${seconds / 3600}h ${(seconds % 3600) / 60}m"
        }
    }
}
