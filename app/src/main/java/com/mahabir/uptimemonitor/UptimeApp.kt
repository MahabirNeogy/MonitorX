package com.mahabir.uptimemonitor

import android.app.Application
import com.mahabir.uptimemonitor.data.local.AppDatabase
import com.mahabir.uptimemonitor.worker.MonitorWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class UptimeApp : Application() {
    lateinit var database: AppDatabase
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        MonitorWorker.createNotificationChannel(this)

        // Restart monitoring for all active monitors
        CoroutineScope(Dispatchers.IO).launch {
            val activeMonitors = database.monitorDao().getActiveMonitors()
            for (monitor in activeMonitors) {
                MonitorWorker.enqueue(this@UptimeApp, monitor.id, monitor.intervalSeconds)
            }
        }
    }
}
