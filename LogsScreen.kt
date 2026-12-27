package com.ah.virtualphonefarm.ui.logs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ah.virtualphonefarm.domain.LogEntry
import com.ah.virtualphonefarm.ui.LogsViewModel
import com.ah.virtualphonefarm.ui.components.ConnectionBanner
import com.ah.virtualphonefarm.ui.components.EmptyState
import com.ah.virtualphonefarm.ui.components.FarmCard
import com.ah.virtualphonefarm.ui.components.formatTime

@Composable
fun LogsScreen(model: LogsViewModel) {
    val state by model.state.collectAsStateWithLifecycle()
    var failuresOnly by rememberSaveable { mutableStateOf(false) }
    val logs = state.logs.filter { !failuresOnly || it.result == "failure" }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { Text("Activity Logs", style = MaterialTheme.typography.headlineSmall) }
        item { ConnectionBanner(state.connection, model::reconnect) }
        item {
            FilterChip(selected = failuresOnly, onClick = { failuresOnly = !failuresOnly }, label = { Text("Failures only") })
        }
        if (logs.isEmpty()) item { EmptyState("No log entries", state.loading) }
        items(logs, key = { it.id }) { LogCard(it) }
    }
}

@Composable
fun LogCard(entry: LogEntry) {
    FarmCard {
        Text(entry.action, style = MaterialTheme.typography.titleSmall)
        Text(
            "${formatTime(entry.timestamp)} · ${entry.deviceId ?: "Server"} · ${entry.result}",
            style = MaterialTheme.typography.bodySmall,
        )
        entry.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}
