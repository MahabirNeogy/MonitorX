package com.mahabir.uptimemonitor.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mahabir.uptimemonitor.UptimeApp
import com.mahabir.uptimemonitor.data.MonitorRepository
import com.mahabir.uptimemonitor.ui.MonitorWithStatus
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class DashboardViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = MonitorRepository((application as UptimeApp).database)

    private val _monitors = MutableStateFlow<List<MonitorWithStatus>>(emptyList())
    val monitors: StateFlow<List<MonitorWithStatus>> = _monitors.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    init {
        viewModelScope.launch {
            repo.getAllMonitors().collect { monitorList ->
                _isLoading.value = true
                val withStatus = monitorList.map { monitor ->
                    val latestCheck = repo.getLatestCheck(monitor.id)
                    MonitorWithStatus(
                        monitor = monitor,
                        currentStatus = latestCheck?.status,
                        lastResponseTime = latestCheck?.responseTimeMs,
                        lastCheckedAt = latestCheck?.checkedAt,
                        uptime24h = repo.getUptimePercent(monitor.id, 24),
                        uptime7d = repo.getUptimePercent(monitor.id, 168),
                        uptime30d = repo.getUptimePercent(monitor.id, 720)
                    )
                }
                _monitors.value = withStatus
                _isLoading.value = false
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            val monitorList = _monitors.value.map { it.monitor }
            val withStatus = monitorList.map { monitor ->
                val latestCheck = repo.getLatestCheck(monitor.id)
                MonitorWithStatus(
                    monitor = monitor,
                    currentStatus = latestCheck?.status,
                    lastResponseTime = latestCheck?.responseTimeMs,
                    lastCheckedAt = latestCheck?.checkedAt,
                    uptime24h = repo.getUptimePercent(monitor.id, 24),
                    uptime7d = repo.getUptimePercent(monitor.id, 168),
                    uptime30d = repo.getUptimePercent(monitor.id, 720)
                )
            }
            _monitors.value = withStatus
        }
    }
}
