package com.ah.virtualphonefarm.ui.server

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ah.virtualphonefarm.domain.AppSettings
import com.ah.virtualphonefarm.ui.ServerViewModel
import com.ah.virtualphonefarm.ui.components.ConnectionBanner
import com.ah.virtualphonefarm.ui.components.FarmCard
import com.ah.virtualphonefarm.ui.theme.StatusColors

@Composable
fun ServerScreen(model: ServerViewModel) {
    val state by model.state.collectAsStateWithLifecycle()
    val saved by model.settings.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Server Center", style = MaterialTheme.typography.headlineSmall)
        ConnectionBanner(state.connection, model::reconnect)
        // Wait for stored values so the form is not filled with defaults.
        saved?.let { ServerForm(it, model) }
        OutlinedButton(onClick = model::reconnect, modifier = Modifier.fillMaxWidth()) { Text("Reconnect") }
    }
}

@Composable
private fun ServerForm(saved: AppSettings, model: ServerViewModel) {
    val test by model.test.collectAsStateWithLifecycle()
    var host by rememberSaveable { mutableStateOf(saved.host) }
    var port by rememberSaveable { mutableStateOf(saved.port.toString()) }
    var secure by rememberSaveable { mutableStateOf(saved.secure) }
    var token by rememberSaveable { mutableStateOf(saved.token) }

    FarmCard {
        OutlinedTextField(host, { host = it }, Modifier.fillMaxWidth(), label = { Text("Server IP") }, singleLine = true)
        OutlinedTextField(
            port, { port = it }, Modifier.fillMaxWidth(),
            label = { Text("Server port") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
        )
        OutlinedTextField(
            token, { token = it }, Modifier.fillMaxWidth(),
            label = { Text("API token (if the server requires one)") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Switch(checked = secure, onCheckedChange = { secure = it })
            Text("Use HTTPS")
        }
        Text("Emulator on the same PC: 10.0.2.2. Real phone: the PC's LAN IP.", style = MaterialTheme.typography.bodySmall)
        OutlinedButton(
            onClick = { model.test(host, port, secure, token) },
            enabled = !test.running,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (test.running) "Testing…" else "Test connection") }
        test.result?.let { Text("Backend health: $it", color = if (test.ok) StatusColors.good else StatusColors.bad) }
        Button(onClick = { model.save(host, port, secure, token) }, modifier = Modifier.fillMaxWidth()) {
            Text("Save and connect")
        }
    }
}
