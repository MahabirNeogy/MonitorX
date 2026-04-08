package com.mahabir.uptimemonitor.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mahabir.uptimemonitor.UptimeApp
import com.mahabir.uptimemonitor.data.MonitorRepository
import com.mahabir.uptimemonitor.data.local.IncidentEntity
import com.mahabir.uptimemonitor.data.local.MonitorEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class IncidentWithMonitor(
    val incident: IncidentEntity,
    val monitorName: String,
    val monitorUrl: String
)

class IncidentsViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = MonitorRepository((application as UptimeApp).database)

    private val _incidents = MutableStateFlow<List<IncidentWithMonitor>>(emptyList())
    val incidents: StateFlow<List<IncidentWithMonitor>> = _incidents.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    init {
        viewModelScope.launch {
            repo.getAllIncidents().collect { incidentList ->
                _isLoading.value = true
                val withMonitor = incidentList.map { incident ->
                    val monitor = repo.getMonitor(incident.monitorId)
                    IncidentWithMonitor(
                        incident = incident,
                        monitorName = monitor?.name ?: "Deleted",
                        monitorUrl = monitor?.url ?: ""
                    )
                }
                _incidents.value = withMonitor
                _isLoading.value = false
            }
        }
    }
}
