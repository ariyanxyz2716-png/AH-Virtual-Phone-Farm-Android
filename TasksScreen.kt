package com.ah.virtualphonefarm.ui.tasks

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ah.virtualphonefarm.domain.FarmTask
import com.ah.virtualphonefarm.domain.NewTask
import com.ah.virtualphonefarm.domain.TaskStatus
import com.ah.virtualphonefarm.domain.TaskType
import com.ah.virtualphonefarm.domain.actions
import com.ah.virtualphonefarm.ui.TasksViewModel
import com.ah.virtualphonefarm.ui.components.ConnectionBanner
import com.ah.virtualphonefarm.ui.components.EmptyState
import com.ah.virtualphonefarm.ui.components.FarmCard
import com.ah.virtualphonefarm.ui.components.StatusPill
import com.ah.virtualphonefarm.ui.components.label
import com.ah.virtualphonefarm.ui.theme.StatusColors

private enum class Filter(val title: String, val statuses: Set<TaskStatus>) {
    QUEUE("Queue", setOf(TaskStatus.QUEUED, TaskStatus.PAUSED)),
    RUNNING("Running", setOf(TaskStatus.RUNNING)),
    COMPLETED("Completed", setOf(TaskStatus.COMPLETED)),
    FAILED("Failed", setOf(TaskStatus.FAILED)),
    CANCELLED("Cancelled", setOf(TaskStatus.CANCELLED)),
}

@Composable
fun TasksScreen(model: TasksViewModel) {
    val state by model.state.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(Filter.QUEUE) }
    var creating by rememberSaveable { mutableStateOf(false) }
    val visible = state.tasks.filter { it.status in filter.statuses }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Text("Task Center", style = MaterialTheme.typography.headlineSmall) }
            item { ConnectionBanner(state.connection, model::reconnect) }
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Filter.entries.forEach { option ->
                        val count = state.tasks.count { it.status in option.statuses }
                        FilterChip(
                            selected = filter == option,
                            onClick = { filter = option },
                            label = { Text("${option.title} $count") },
                        )
                    }
                }
            }
            if (visible.isEmpty()) item { EmptyState("No ${filter.title.lowercase()} tasks", state.loading) }
            items(visible, key = { it.id }) { task ->
                TaskCard(task, !state.stale) { model.act(task.id, it) }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { creating = true },
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text("Create task") },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
    if (creating) {
        CreateTaskDialog(
            deviceIds = state.devices.map { it.id },
            onDismiss = { creating = false },
            onCreate = {
                model.create(it)
                creating = false
                filter = Filter.QUEUE
            },
        )
    }
}

@Composable
private fun TaskCard(task: FarmTask, enabled: Boolean, onAction: (com.ah.virtualphonefarm.domain.TaskAction) -> Unit) {
    val color = when (task.status) {
        TaskStatus.RUNNING -> StatusColors.busy
        TaskStatus.COMPLETED -> StatusColors.good
        TaskStatus.FAILED -> StatusColors.bad
        TaskStatus.PAUSED -> StatusColors.pending
        TaskStatus.QUEUED, TaskStatus.CANCELLED -> StatusColors.idle
    }
    FarmCard {
        Text("#${task.id} ${task.name}", style = MaterialTheme.typography.titleMedium)
        StatusPill(label(task.status), color)
        Text("${task.type.label} · ${task.deviceId ?: task.requestedDeviceId ?: "Any device"}")
        if (task.status == TaskStatus.RUNNING || task.status == TaskStatus.PAUSED) {
            LinearProgressIndicator(progress = { task.progress / 100f }, modifier = Modifier.fillMaxWidth())
        }
        task.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            task.actions().forEach { action ->
                OutlinedButton(onClick = { onAction(action) }, enabled = enabled) { Text(action.label) }
            }
        }
    }
}

@Composable
private fun CreateTaskDialog(deviceIds: List<String>, onDismiss: () -> Unit, onCreate: (NewTask) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf(TaskType.HEALTH_CHECK) }
    var deviceId by rememberSaveable { mutableStateOf<String?>(null) }
    var seconds by rememberSaveable { mutableStateOf("10") }
    var fail by rememberSaveable { mutableStateOf(false) }
    var menu by rememberSaveable { mutableStateOf(false) }
    val duration = seconds.toIntOrNull()?.takeIf { it in 1..3600 }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create task") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it.take(120) }, label = { Text("Task name") }, singleLine = true)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TaskType.entries.forEach {
                        FilterChip(selected = type == it, onClick = { type = it }, label = { Text(it.label) })
                    }
                }
                Box {
                    OutlinedButton(onClick = { menu = true }) { Text("Device: ${deviceId ?: "Any"}") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        (listOf<String?>(null) + deviceIds).forEach { id ->
                            DropdownMenuItem(text = { Text(id ?: "Any") }, onClick = { deviceId = id; menu = false })
                        }
                    }
                }
                OutlinedTextField(
                    seconds,
                    { seconds = it.take(4) },
                    label = { Text("Simulated duration (1–3600 s)") },
                    isError = duration == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Switch(checked = fail, onCheckedChange = { fail = it })
                    Text("Simulate failure")
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && duration != null,
                onClick = { onCreate(NewTask(name.trim(), type, deviceId, duration ?: 10, fail)) },
            ) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
