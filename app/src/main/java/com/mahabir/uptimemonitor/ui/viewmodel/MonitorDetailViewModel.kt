package com.mahabir.uptimemonitor.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mahabir.uptimemonitor.UptimeApp
import com.mahabir.uptimemonitor.data.MonitorRepository
import com.mahabir.uptimemonitor.data.local.CheckEntity
import com.mahabir.uptimemonitor.data.local.IncidentEntity
import com.mahabir.uptimemonitor.data.local.MonitorEntity
import com.mahabir.uptimemonitor.worker.MonitorWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class MonitorDetailState(
    val monitor: MonitorEntity? = null,
    val uptime24h: Double? = null,
    val uptime7d: Double? = null,
    val uptime30d: Double? = null,
    val avgResponseTime: Double? = null,
    val latestCheck: CheckEntity? = null,
    val checks: List<CheckEntity> = emptyList(),
    val recentChecks: List<CheckEntity> = emptyList(),
    val incidents: List<IncidentEntity> = emptyList(),
    val selectedHours: Int = 24,
    val isLoading: Boolean = true
)

class MonitorDetailViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = MonitorRepository((application as UptimeApp).database)

    private val _state = MutableStateFlow(MonitorDetailState())
    val state: StateFlow<MonitorDetailState> = _state.asStateFlow()

    fun load(monitorId: Long) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true)
            val monitor = repo.getMonitor(monitorId) ?: return@launch
            val hours = _state.value.selectedHours
            _state.value = MonitorDetailState(
                monitor = monitor,
                uptime24h = repo.getUptimePercent(monitorId, 24),
                uptime7d = repo.getUptimePercent(monitorId, 168),
                uptime30d = repo.getUptimePercent(monitorId, 720),
                avgResponseTime = repo.getAvgResponseTime(monitorId, 24),
                latestCheck = repo.getLatestCheck(monitorId),
                checks = repo.getChecks(monitorId, hours),
                recentChecks = repo.getRecentChecks(monitorId),
                incidents = repo.getIncidents(monitorId),
                selectedHours = hours,
                isLoading = false
            )
        }
    }

    fun setTimeRange(hours: Int) {
        val monitorId = _state.value.monitor?.id ?: return
        viewModelScope.launch {
            _state.value = _state.value.copy(
                selectedHours = hours,
                checks = repo.getChecks(monitorId, hours)
            )
        }
    }

    fun togglePause() {
        val monitor = _state.value.monitor ?: return
        viewModelScope.launch {
            val updated = monitor.copy(active = !monitor.active)
            repo.updateMonitor(updated)
            if (updated.active) {
                MonitorWorker.enqueue(getApplication(), monitor.id, monitor.intervalSeconds)
            } else {
                MonitorWorker.cancel(getApplication(), monitor.id)
            }
            load(monitor.id)
        }
    }

    fun deleteMonitor(onComplete: () -> Unit) {
        val monitor = _state.value.monitor ?: return
        viewModelScope.launch {
            MonitorWorker.cancel(getApplication(), monitor.id)
            repo.deleteMonitor(monitor.id)
            onComplete()
        }
    }
}
