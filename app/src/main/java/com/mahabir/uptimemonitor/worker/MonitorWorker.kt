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
import com.mahabir.uptimemonitor.data.local.MonitorEntity
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

class MonitorWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    companion object {
        const val KEY_MONITOR_ID = "monitor_id"
        const val CHANNEL_ID = "uptime_alerts"
        private const val MAX_RETRIES = 2
        private const val RETRY_DELAY_MS = 2000L
        private const val CONNECTIVITY_TIMEOUT_MS = 3000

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

    private data class CheckResult(
        val status: String,
        val statusCode: Int? = null,
        val responseTimeMs: Long? = null,
        val errorMessage: String? = null,
        val errorType: String? = null // "network" or "site"
    )

    override suspend fun doWork(): Result {
        val monitorId = inputData.getLong(KEY_MONITOR_ID, -1)
        if (monitorId == -1L) return Result.failure()

        val db = AppDatabase.getInstance(applicationContext)
        val monitor = db.monitorDao().getMonitor(monitorId) ?: return Result.failure()

        if (!monitor.active) return Result.success()

        // 1) Connectivity pre-check: skip if device has no internet access
        if (!isInternetAvailable()) {
            return Result.success()
        }

        // 2) Perform check with retry logic for transient network errors
        val result = performCheckWithRetries(monitor)

        // 3) Save check result (with error type classification)
        db.checkDao().insert(
            CheckEntity(
                monitorId = monitorId,
                status = result.status,
                statusCode = result.statusCode,
                responseTimeMs = result.responseTimeMs,
                errorMessage = result.errorMessage,
                errorType = result.errorType
            )
        )

        // 4) Handle incident transitions with confirm-down logic
        handleIncidentTransition(db, monitor, result)

        return Result.success()
    }

    /**
     * Verifies actual internet connectivity by opening a TCP connection
     * to a well-known DNS server. WorkManager's CONNECTED constraint only
     * checks that a network interface is available, not that internet works.
     */
    private fun isInternetAvailable(): Boolean {
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress("8.8.8.8", 53), CONNECTIVITY_TIMEOUT_MS)
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Retries on network errors up to [MAX_RETRIES] times.
     * Site errors (HTTP status mismatch, SSL) are NOT retried — they indicate
     * a real problem with the target, not a local connectivity glitch.
     */
    private suspend fun performCheckWithRetries(monitor: MonitorEntity): CheckResult {
        var lastResult: CheckResult? = null

        for (attempt in 0..MAX_RETRIES) {
            val result = performSingleCheck(monitor)

            if (result.status == "up") return result

            lastResult = result

            // Don't retry site errors — they won't resolve by trying again
            if (result.errorType != "network") return result

            if (attempt < MAX_RETRIES) {
                delay(RETRY_DELAY_MS)
            }
        }

        return lastResult!!
    }

    private fun performSingleCheck(monitor: MonitorEntity): CheckResult {
        val client = OkHttpClient.Builder()
            .connectTimeout(monitor.timeoutMs.toLong(), TimeUnit.MILLISECONDS)
            .readTimeout(monitor.timeoutMs.toLong(), TimeUnit.MILLISECONDS)
            .followRedirects(true)
            .build()

        val startTime = System.currentTimeMillis()

        return try {
            val requestBuilder = Request.Builder()
                .url(monitor.url)
                .header("User-Agent", "UptimeMonitor/1.0")

            when (monitor.method) {
                "HEAD" -> requestBuilder.head()
                "POST" -> requestBuilder.post(okhttp3.RequestBody.create(null, ByteArray(0)))
                else -> requestBuilder.get()
            }

            val response = client.newCall(requestBuilder.build()).execute()
            val responseTimeMs = System.currentTimeMillis() - startTime
            val statusCode = response.code
            response.close()

            if (statusCode != monitor.expectedStatus) {
                CheckResult(
                    status = "down",
                    statusCode = statusCode,
                    responseTimeMs = responseTimeMs,
                    errorMessage = "Expected ${monitor.expectedStatus}, got $statusCode",
                    errorType = "site"
                )
            } else {
                CheckResult(
                    status = "up",
                    statusCode = statusCode,
                    responseTimeMs = responseTimeMs
                )
            }
        } catch (e: Exception) {
            val responseTimeMs = System.currentTimeMillis() - startTime
            CheckResult(
                status = "down",
                responseTimeMs = responseTimeMs,
                errorMessage = e.message ?: "Unknown error",
                errorType = classifyError(e)
            )
        }
    }

    /**
     * Classifies exceptions as "network" (local connectivity issue, retryable)
     * or "site" (genuine problem with the target).
     */
    private fun classifyError(e: Exception): String {
        return when (e) {
            is SSLException -> "site"
            is UnknownHostException -> "network"
            is SocketException -> "network"
            is SocketTimeoutException -> "network"
            is java.io.IOException -> "network"
            else -> "site"
        }
    }

    /**
     * Only creates an incident after two consecutive "down" checks,
     * preventing false alarms from a single transient failure.
     */
    private suspend fun handleIncidentTransition(
        db: AppDatabase,
        monitor: MonitorEntity,
        result: CheckResult
    ) {
        val openIncident = db.incidentDao().getOpenIncident(monitor.id)

        if (result.status == "down" && openIncident == null) {
            // Require consecutive failures: check if the previous check was also down
            val recentChecks = db.checkDao().getRecentChecks(monitor.id, limit = 2)
            val previousAlsoDown = recentChecks.size >= 2 && recentChecks[1].status == "down"

            if (previousAlsoDown) {
                db.incidentDao().insert(
                    IncidentEntity(monitorId = monitor.id, cause = result.errorMessage)
                )
                sendNotification(
                    "${monitor.name} is DOWN",
                    result.errorMessage ?: "Check failed"
                )
            }
            // First failure: recorded but no incident/notification yet
        } else if (result.status == "up" && openIncident != null) {
            db.incidentDao().resolveIncidents(monitor.id)
            val duration = System.currentTimeMillis() - openIncident.startedAt
            sendNotification(
                "${monitor.name} is back UP",
                "Recovered after ${formatDuration(duration)}. Response: ${result.responseTimeMs}ms"
            )
        }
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
