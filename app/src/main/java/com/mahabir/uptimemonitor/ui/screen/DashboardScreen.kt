package com.mahabir.uptimemonitor.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mahabir.uptimemonitor.ui.MonitorWithStatus
import com.mahabir.uptimemonitor.ui.viewmodel.DashboardViewModel

val StatusUp = Color(0xFF22C55E)
val StatusDown = Color(0xFFEF4444)
val StatusPaused = Color(0xFFF59E0B)
val StatusUnknown = Color(0xFF6B7280)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onMonitorClick: (Long) -> Unit,
    onAddClick: () -> Unit
) {
    val monitors by viewModel.monitors.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddClick,
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Monitor")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            // Summary bar
            SummaryBar(monitors)

            Spacer(modifier = Modifier.height(16.dp))

            if (isLoading && monitors.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (monitors.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No monitors yet", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Tap + to add your first monitor", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 320.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(monitors) { item ->
                        MonitorCard(item, onClick = { onMonitorClick(item.monitor.id) })
                    }
                }
            }
        }
    }
}

@Composable
fun SummaryBar(monitors: List<MonitorWithStatus>) {
    val upCount = monitors.count { it.currentStatus == "up" }
    val downCount = monitors.count { it.currentStatus == "down" }
    val avgUptime = monitors
        .mapNotNull { it.uptime24h }
        .let { if (it.isEmpty()) null else it.average() }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SummaryCard("Total", "${monitors.size}", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
        SummaryCard("Up", "$upCount", StatusUp, Modifier.weight(1f))
        SummaryCard("Down", "$downCount", StatusDown, Modifier.weight(1f))
        SummaryCard("Uptime", avgUptime?.let { "%.1f%%".format(it) } ?: "—", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
    }
}

@Composable
fun SummaryCard(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = valueColor)
            Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun MonitorCard(item: MonitorWithStatus, onClick: () -> Unit) {
    val statusColor = when {
        !item.monitor.active -> StatusPaused
        item.currentStatus == "up" -> StatusUp
        item.currentStatus == "down" -> StatusDown
        else -> StatusUnknown
    }
    val statusLabel = when {
        !item.monitor.active -> "Paused"
        item.currentStatus == "up" -> "Up"
        item.currentStatus == "down" -> "Down"
        else -> "Pending"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        item.monitor.name,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        item.monitor.url,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(statusColor.copy(alpha = 0.15f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(statusLabel, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = statusColor)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                "Response: ${item.lastResponseTime?.let { "${it}ms" } ?: "—"}",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                UptimeStat("24h", item.uptime24h)
                UptimeStat("7d", item.uptime7d)
                UptimeStat("30d", item.uptime30d)
            }
        }
    }
}

@Composable
fun UptimeStat(label: String, value: Double?) {
    val color = when {
        value == null -> MaterialTheme.colorScheme.onSurfaceVariant
        value >= 99.0 -> StatusUp
        value >= 95.0 -> StatusPaused
        else -> StatusDown
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp))
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            value?.let { "%.1f%%".format(it) } ?: "—",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = color
        )
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
