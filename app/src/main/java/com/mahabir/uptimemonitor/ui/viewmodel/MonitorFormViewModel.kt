package com.mahabir.uptimemonitor.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mahabir.uptimemonitor.UptimeApp
import com.mahabir.uptimemonitor.data.MonitorRepository
import com.mahabir.uptimemonitor.data.local.MonitorEntity
import com.mahabir.uptimemonitor.worker.MonitorWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class MonitorFormState(
    val name: String = "",
    val url: String = "",
    val method: String = "GET",
    val intervalSeconds: Int = 300,
    val timeoutMs: Int = 10000,
    val expectedStatus: Int = 200,
    val isEdit: Boolean = false,
    val editId: Long? = null,
    val isSaving: Boolean = false,
    val error: String? = null
)

class MonitorFormViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = MonitorRepository((application as UptimeApp).database)

    private val _state = MutableStateFlow(MonitorFormState())
    val state: StateFlow<MonitorFormState> = _state.asStateFlow()

    fun loadForEdit(monitorId: Long) {
        viewModelScope.launch {
            val monitor = repo.getMonitor(monitorId) ?: return@launch
            _state.value = MonitorFormState(
                name = monitor.name,
                url = monitor.url,
                method = monitor.method,
                intervalSeconds = monitor.intervalSeconds,
                timeoutMs = monitor.timeoutMs,
                expectedStatus = monitor.expectedStatus,
                isEdit = true,
                editId = monitor.id
            )
        }
    }

    fun updateName(name: String) { _state.value = _state.value.copy(name = name, error = null) }
    fun updateUrl(url: String) { _state.value = _state.value.copy(url = url, error = null) }
    fun updateMethod(method: String) { _state.value = _state.value.copy(method = method) }
    fun updateInterval(seconds: Int) { _state.value = _state.value.copy(intervalSeconds = seconds) }
    fun updateTimeout(ms: Int) { _state.value = _state.value.copy(timeoutMs = ms) }
    fun updateExpectedStatus(status: Int) { _state.value = _state.value.copy(expectedStatus = status) }

    fun save(onSuccess: (Long) -> Unit) {
        val s = _state.value
        if (s.name.isBlank()) {
            _state.value = s.copy(error = "Name is required")
            return
        }
        if (s.url.isBlank()) {
            _state.value = s.copy(error = "URL is required")
            return
        }
        if (!s.url.startsWith("http://") && !s.url.startsWith("https://")) {
            _state.value = s.copy(error = "URL must start with http:// or https://")
            return
        }

        _state.value = s.copy(isSaving = true, error = null)

        viewModelScope.launch {
            try {
                if (s.isEdit && s.editId != null) {
                    val existing = repo.getMonitor(s.editId) ?: throw Exception("Monitor not found")
                    val updated = existing.copy(
                        name = s.name,
                        url = s.url,
                        method = s.method,
                        intervalSeconds = s.intervalSeconds,
                        timeoutMs = s.timeoutMs,
                        expectedStatus = s.expectedStatus
                    )
                    repo.updateMonitor(updated)
                    if (updated.active) {
                        MonitorWorker.enqueue(getApplication(), updated.id, updated.intervalSeconds)
                    }
                    onSuccess(updated.id)
                } else {
                    val entity = MonitorEntity(
                        name = s.name,
                        url = s.url,
                        method = s.method,
                        intervalSeconds = s.intervalSeconds,
                        timeoutMs = s.timeoutMs,
                        expectedStatus = s.expectedStatus
                    )
                    val id = repo.createMonitor(entity)
                    MonitorWorker.enqueue(getApplication(), id, s.intervalSeconds)
                    onSuccess(id)
                }
            } catch (e: Exception) {
                _state.value = _state.value.copy(isSaving = false, error = e.message)
            }
        }
    }
}
