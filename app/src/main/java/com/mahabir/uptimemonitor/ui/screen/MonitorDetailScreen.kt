package com.mahabir.uptimemonitor.ui.screen

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mahabir.uptimemonitor.data.local.CheckEntity
import com.mahabir.uptimemonitor.data.local.IncidentEntity
import com.mahabir.uptimemonitor.ui.viewmodel.MonitorDetailViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonitorDetailScreen(
    monitorId: Long,
    viewModel: MonitorDetailViewModel,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit
) {
    val state by viewModel.state.collectAsState()
    var showDeleteDialog by remember { mutableStateOf(false) }

    LaunchedEffect(monitorId) {
        viewModel.load(monitorId)
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete Monitor") },
            text = { Text("Delete \"${state.monitor?.name}\"? This removes all check history.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteMonitor { onBack() }
                        showDeleteDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = StatusDown)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.monitor?.name ?: "Monitor", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                },
                actions = {
                    state.monitor?.let { monitor ->
                        IconButton(onClick = { viewModel.togglePause() }) {
                            Icon(
                                if (monitor.active) Icons.Default.Pause else Icons.Default.PlayArrow,
                                if (monitor.active) "Pause" else "Resume"
                            )
                        }
                        IconButton(onClick = { onEdit(monitor.id) }) {
                            Icon(Icons.Default.Edit, "Edit")
                        }
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(Icons.Default.Delete, "Delete", tint = StatusDown)
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (state.isLoading) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            val monitor = state.monitor ?: return@Scaffold

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                // Status and URL
                val statusColor = when {
                    !monitor.active -> StatusPaused
                    state.latestCheck?.status == "up" -> StatusUp
                    state.latestCheck?.status == "down" -> StatusDown
                    else -> StatusUnknown
                }

                Text(
                    "${monitor.url} · ${monitor.method} · Every ${formatInterval(monitor.intervalSeconds)}",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Stats row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatCard("Response", state.latestCheck?.responseTimeMs?.let { "${it}ms" } ?: "—", statusColor, Modifier.weight(1f))
                    StatCard("Avg (24h)", state.avgResponseTime?.let { "%.0fms".format(it) } ?: "—", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val u24Color = uptimeColor(state.uptime24h)
                    val u7dColor = uptimeColor(state.uptime7d)
                    val u30dColor = uptimeColor(state.uptime30d)
                    StatCard("24h", state.uptime24h?.let { "%.2f%%".format(it) } ?: "—", u24Color, Modifier.weight(1f))
                    StatCard("7d", state.uptime7d?.let { "%.2f%%".format(it) } ?: "—", u7dColor, Modifier.weight(1f))
                    StatCard("30d", state.uptime30d?.let { "%.2f%%".format(it) } ?: "—", u30dColor, Modifier.weight(1f))
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Response Time Chart
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Response Time", fontWeight = FontWeight.SemiBold)
                            TimeRangeButtons(state.selectedHours) { viewModel.setTimeRange(it) }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        if (state.checks.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxWidth().height(200.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("No data yet", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            ResponseTimeChart(
                                checks = state.checks,
                                modifier = Modifier.fillMaxWidth().height(200.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Recent Checks
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Recent Checks", fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(12.dp))

                        if (state.recentChecks.isEmpty()) {
                            Text("No checks yet", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            state.recentChecks.forEach { check ->
                                CheckRow(check)
                                if (check != state.recentChecks.last()) {
                                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Incidents
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Incident History", fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(12.dp))

                        if (state.incidents.isEmpty()) {
                            Text("No incidents", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            state.incidents.forEach { incident ->
                                IncidentRow(incident)
                                if (incident != state.incidents.last()) {
                                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}

@Composable
fun StatCard(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = valueColor)
        }
    }
}

@Composable
fun TimeRangeButtons(selected: Int, onSelect: (Int) -> Unit) {
    val options = listOf(1 to "1h", 6 to "6h", 24 to "24h", 168 to "7d")
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEach { (hours, label) ->
            FilterChip(
                selected = selected == hours,
                onClick = { onSelect(hours) },
                label = { Text(label, fontSize = 12.sp) },
                modifier = Modifier.height(28.dp)
            )
        }
    }
}

@Composable
fun ResponseTimeChart(checks: List<CheckEntity>, modifier: Modifier = Modifier) {
    val chartColor = MaterialTheme.colorScheme.primary
    val downColor = StatusDown

    Canvas(modifier = modifier) {
        if (checks.isEmpty()) return@Canvas

        val responseTimes = checks.mapNotNull { it.responseTimeMs }
        if (responseTimes.isEmpty()) return@Canvas

        val maxTime = responseTimes.max().toFloat().coerceAtLeast(1f)
        val width = size.width
        val height = size.height
        val stepX = width / (checks.size - 1).coerceAtLeast(1)

        val path = Path()
        var firstPoint = true

        checks.forEachIndexed { index, check ->
            val x = index * stepX
            val rt = check.responseTimeMs ?: 0L
            val y = height - (rt.toFloat() / maxTime * height * 0.9f)

            if (firstPoint) {
                path.moveTo(x, y)
                firstPoint = false
            } else {
                path.lineTo(x, y)
            }

            // Draw red dot for down checks
            if (check.status == "down") {
                drawCircle(
                    color = downColor,
                    radius = 4.dp.toPx(),
                    center = Offset(x, y)
                )
            }
        }

        drawPath(path, color = chartColor, style = Stroke(width = 2.dp.toPx()))
    }
}

@Composable
fun CheckRow(check: CheckEntity) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(formatTimestamp(check.checkedAt), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                check.responseTimeMs?.let { "${it}ms" } ?: "—",
                fontSize = 13.sp
            )
            Text(
                "${check.statusCode ?: "—"}",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (check.status == "down" && check.errorType != null) {
                Text(
                    if (check.errorType == "network") "NET" else "SITE",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (check.errorType == "network") StatusPaused else StatusDown
                )
            }
            Text(
                check.status.uppercase(),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (check.status == "up") StatusUp else StatusDown
            )
        }
    }
}

@Composable
fun IncidentRow(incident: IncidentEntity) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                if (incident.resolvedAt != null) "Resolved" else "Ongoing",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (incident.resolvedAt != null) StatusUp else StatusDown
            )
            Text(
                incident.resolvedAt?.let { formatDuration(incident.startedAt, it) } ?: "Ongoing",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            "${formatTimestamp(incident.startedAt)} → ${incident.resolvedAt?.let { formatTimestamp(it) } ?: "now"}",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        incident.cause?.let {
            Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun uptimeColor(value: Double?): Color {
    return when {
        value == null -> StatusUnknown
        value >= 99.0 -> StatusUp
        value >= 95.0 -> StatusPaused
        else -> StatusDown
    }
}

private fun formatInterval(seconds: Int): String = when {
    seconds < 60 -> "${seconds}s"
    seconds < 3600 -> "${seconds / 60}m"
    else -> "${seconds / 3600}h"
}

private val dateFormat = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())

private fun formatTimestamp(millis: Long): String = dateFormat.format(Date(millis))

private fun formatDuration(start: Long, end: Long): String {
    val seconds = (end - start) / 1000
    return when {
        seconds < 60 -> "${seconds}s"
        seconds < 3600 -> "${seconds / 60}m ${seconds % 60}s"
        else -> "${seconds / 3600}h ${(seconds % 3600) / 60}m"
    }
}
