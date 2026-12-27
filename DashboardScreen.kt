package com.ah.virtualphonefarm.ui.dashboard

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ah.virtualphonefarm.domain.Device
import com.ah.virtualphonefarm.domain.FarmStats
import com.ah.virtualphonefarm.ui.DashboardViewModel
import com.ah.virtualphonefarm.ui.components.ConnectionBanner
import com.ah.virtualphonefarm.ui.components.DeviceControls
import com.ah.virtualphonefarm.ui.components.EmptyState
import com.ah.virtualphonefarm.ui.components.FarmCard
import com.ah.virtualphonefarm.ui.components.SectionTitle
import com.ah.virtualphonefarm.ui.components.StatusPill
import com.ah.virtualphonefarm.ui.components.color
import com.ah.virtualphonefarm.ui.components.formatTime
import com.ah.virtualphonefarm.ui.components.label
import com.ah.virtualphonefarm.ui.theme.StatusColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(model: DashboardViewModel, onOpen: (String) -> Unit, onServer: () -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    val settings by model.settings.collectAsStateWithLifecycle()
    var detailsId by rememberSaveable { mutableStateOf<String?>(null) }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(300.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("AH Virtual Phone Farm", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                ConnectionBanner(state.connection, model::reconnect)
                if (state.devices.any { it.isMock }) {
                    StatusPill("MOCK MODE: simulated devices, not real emulators", StatusColors.pending)
                }
                state.stats?.let { Overview(it, state.stale) }
                SectionTitle("Devices")
            }
        }
        if (state.devices.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    EmptyState("No devices yet. Check the server connection.", state.loading)
                    TextButton(onClick = onServer) { Text("Open Server Center") }
                }
            }
        }
        items(state.devices, key = { it.id }) { device ->
            FarmCard(Modifier.animateContentSize()) {
                DeviceSummary(device)
                DeviceControls(
                    device = device,
                    enabled = !state.stale,
                    confirm = settings.confirmStop,
                    onAction = { model.act(device.id, it) },
                    leading = { TextButton(onClick = { onOpen(device.id) }) { Text("Open") } },
                    trailing = { TextButton(onClick = { detailsId = device.id }) { Text("Details") } },
                )
            }
        }
    }

    state.devices.firstOrNull { it.id == detailsId }?.let { device ->
        ModalBottomSheet(onDismissRequest = { detailsId = null }) {
            Column(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DeviceSummary(device)
                Text("Simulated health: ${device.health}")
                Text("Type: ${if (device.isMock) "Mock (simulated)" else "Emulator"}")
                Text("Last error: ${device.error ?: "None"}")
            }
        }
    }
}

@Composable
private fun Overview(stats: FarmStats, stale: Boolean) {
    val tiles = listOf(
        "Total devices" to stats.totalDevices,
        "Online" to stats.onlineDevices,
        "Offline" to stats.offlineDevices,
        "Running tasks" to stats.runningTasks,
        "Completed" to stats.completedTasks,
        "Failed" to stats.failedTasks,
    )
    FarmCard {
        tiles.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { (title, value) ->
                    Column(Modifier.weight(1f)) {
                        Text("$value", style = MaterialTheme.typography.headlineMedium)
                        Text(title, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        val status = if (stale) "unknown (offline)" else stats.systemStatus
        StatusPill(
            "System status: $status",
            when (status) {
                "operational" -> StatusColors.good
                "degraded" -> StatusColors.bad
                else -> StatusColors.idle
            },
        )
    }
}

@Composable
fun DeviceSummary(device: Device) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(device.name, style = MaterialTheme.typography.titleMedium)
            Text(
                "${device.id} · Android ${device.androidVersion}${if (device.isMock) " · MOCK" else ""}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        StatusPill(label(device.state), device.state.color())
    }
    val cpu = device.cpuPercent?.let { "${it.toInt()}%" } ?: "N/A"
    val ram = device.ramPercent?.let { "${it.toInt()}%" } ?: "N/A"
    Text("CPU $cpu · RAM $ram", style = MaterialTheme.typography.bodySmall)
    Text("Task: ${device.currentTaskName ?: "None"}", style = MaterialTheme.typography.bodySmall)
    Text("Last activity: ${formatTime(device.lastActivity)}", style = MaterialTheme.typography.bodySmall)
}
