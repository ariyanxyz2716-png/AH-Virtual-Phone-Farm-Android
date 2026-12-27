package com.ah.virtualphonefarm.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ah.virtualphonefarm.domain.Connection
import com.ah.virtualphonefarm.domain.Device
import com.ah.virtualphonefarm.domain.DeviceAction
import com.ah.virtualphonefarm.domain.DeviceState
import com.ah.virtualphonefarm.domain.allows
import com.ah.virtualphonefarm.ui.theme.StatusColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val timeFormat = DateTimeFormatter.ofPattern("dd MMM, HH:mm:ss")

fun formatTime(iso: String): String =
    runCatching { timeFormat.format(Instant.parse(iso).atZone(ZoneId.systemDefault())) }.getOrDefault(iso)

fun DeviceState.color(): Color = when (this) {
    DeviceState.ONLINE -> StatusColors.good
    DeviceState.BUSY -> StatusColors.busy
    DeviceState.STARTING, DeviceState.STOPPING -> StatusColors.pending
    DeviceState.ERROR -> StatusColors.bad
    DeviceState.OFFLINE -> StatusColors.idle
}

fun label(value: Enum<*>): String = value.name.lowercase().replaceFirstChar { it.uppercase() }

@Composable
fun FarmCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

@Composable
fun StatusPill(text: String, color: Color) {
    val animated by animateColorAsState(color, label = "status")
    Row(
        Modifier
            .background(animated.copy(alpha = 0.14f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).background(animated, CircleShape))
        Text(text, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun ConnectionBanner(connection: Connection, onReconnect: () -> Unit) {
    when (connection) {
        Connection.Connected -> StatusPill("Server connected", StatusColors.good)
        Connection.Connecting -> StatusPill("Connecting…", StatusColors.pending)
        is Connection.Disconnected -> FarmCard {
            StatusPill("Disconnected", StatusColors.bad)
            Text(connection.reason, style = MaterialTheme.typography.bodyMedium)
            connection.retryInSeconds?.let { Text("Retrying after $it s. Data shown may be out of date.") }
            TextButton(onClick = onReconnect) { Text("Reconnect now") }
        }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
}

@Composable
fun EmptyState(text: String, loading: Boolean = false) {
    Column(
        Modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (loading) CircularProgressIndicator()
        Text(if (loading) "Loading…" else text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Start, Stop and Restart, with optional confirmation for the disruptive two. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DeviceControls(
    device: Device,
    enabled: Boolean,
    confirm: Boolean,
    onAction: (DeviceAction) -> Unit,
    leading: @Composable () -> Unit = {},
    trailing: @Composable () -> Unit = {},
) {
    var pending by remember { mutableStateOf<DeviceAction?>(null) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        leading()
        DeviceAction.entries.forEach { action ->
            val usable = enabled && device.allows(action)
            val click: () -> Unit = {
                if (confirm && action != DeviceAction.START) {
                    pending = action
                } else {
                    onAction(action)
                }
            }
            if (action == DeviceAction.START) {
                FilledTonalButton(onClick = click, enabled = usable) { Text(action.label) }
            } else {
                OutlinedButton(onClick = click, enabled = usable) { Text(action.label) }
            }
        }
        trailing()
    }
    pending?.let { action ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("${action.label} ${device.id}?") },
            text = { Text("A running task on this device will fail.") },
            confirmButton = {
                TextButton(onClick = { onAction(action); pending = null }) { Text(action.label) }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Keep running") } },
        )
    }
}
