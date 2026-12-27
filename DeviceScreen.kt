package com.ah.virtualphonefarm.ui.device

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ah.virtualphonefarm.domain.DeviceState
import com.ah.virtualphonefarm.domain.NewTask
import com.ah.virtualphonefarm.domain.TaskType
import com.ah.virtualphonefarm.ui.DeviceViewModel
import com.ah.virtualphonefarm.ui.components.DeviceControls
import com.ah.virtualphonefarm.ui.components.EmptyState
import com.ah.virtualphonefarm.ui.components.FarmCard
import com.ah.virtualphonefarm.ui.components.SectionTitle
import com.ah.virtualphonefarm.ui.dashboard.DeviceSummary
import com.ah.virtualphonefarm.ui.logs.LogCard

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DeviceScreen(model: DeviceViewModel, deviceId: String, onBack: () -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    val settings by model.settings.collectAsStateWithLifecycle()
    val device = state.devices.firstOrNull { it.id == deviceId }
    val logs = state.logs.filter { it.deviceId == deviceId }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { TextButton(onClick = onBack) { Text("← Back") } }
        if (device == null) {
            item { EmptyState("Device not available", state.loading) }
            return@LazyColumn
        }
        item {
            FarmCard {
                DeviceSummary(device)
                device.error?.let { Text("Error: $it") }
                DeviceControls(device, !state.stale, settings.confirmStop, { model.act(device.id, it) })
            }
        }
        item {
            FarmCard {
                SectionTitle("Run a task on this device")
                Text("Simulated in mock mode. A queued task starts when the device is online.")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TaskType.entries.forEach { type ->
                        FilledTonalButton(
                            enabled = !state.stale,
                            onClick = { model.createTask(NewTask(type.label, type, device.id, 10, false)) },
                        ) { Text(type.label) }
                    }
                }
                if (device.isMock) {
                    OutlinedButton(
                        enabled = !state.stale && device.state != DeviceState.OFFLINE,
                        onClick = { model.simulateError(device.id) },
                    ) { Text("Simulate error (testing)") }
                }
            }
        }
        item { SectionTitle("Device activity") }
        if (logs.isEmpty()) item { EmptyState("No recent activity for this device") }
        items(logs, key = { it.id }) { LogCard(it) }
    }
}
