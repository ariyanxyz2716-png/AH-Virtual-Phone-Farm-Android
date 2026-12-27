package com.ah.virtualphonefarm.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ah.virtualphonefarm.domain.ThemeMode
import com.ah.virtualphonefarm.ui.SettingsViewModel
import com.ah.virtualphonefarm.ui.components.FarmCard
import com.ah.virtualphonefarm.ui.components.SectionTitle
import com.ah.virtualphonefarm.ui.components.label

@Composable
fun SettingsScreen(model: SettingsViewModel, onServer: () -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    val settings by model.settings.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall)
        FarmCard {
            SectionTitle("Devices")
            Text("Maximum devices: 20")
            val limit = state.stats?.maxActiveDevices
            Text("Concurrent device limit (initially 2): ${limit ?: "unavailable"}")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    enabled = !state.stale && limit != null && limit > 1,
                    onClick = { limit?.let { model.setLimit(it - 1) } },
                ) { Text("−") }
                OutlinedButton(
                    enabled = !state.stale && limit != null && limit < 20,
                    onClick = { limit?.let { model.setLimit(it + 1) } },
                ) { Text("+") }
            }
            Text("Lowering the limit does not stop devices already running.", style = MaterialTheme.typography.bodySmall)
        }
        FarmCard {
            SectionTitle("Automation preferences")
            Toggle("Assign unpinned tasks automatically", state.stats?.autoAssign == true, !state.stale, model::setAutoAssign)
            Toggle("Confirm before stop or restart", settings.confirmStop, true) { on ->
                model.update { it.copy(confirmStop = on) }
            }
            Toggle("Reconnect automatically", settings.autoReconnect, true) { on ->
                model.update { it.copy(autoReconnect = on) }
            }
        }
        FarmCard {
            SectionTitle("Theme")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.theme == mode,
                        onClick = { model.update { it.copy(theme = mode) } },
                        label = { Text(label(mode)) },
                    )
                }
            }
        }
        FarmCard {
            SectionTitle("Server configuration")
            Text("${settings.host}:${settings.port}")
            OutlinedButton(onClick = onServer) { Text("Edit in Server Center") }
        }
    }
}

@Composable
private fun Toggle(title: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}
