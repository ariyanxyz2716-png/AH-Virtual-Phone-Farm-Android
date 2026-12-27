package com.ah.virtualphonefarm.ui

import androidx.lifecycle.viewModelScope
import com.ah.virtualphonefarm.domain.AppSettings
import com.ah.virtualphonefarm.domain.FarmRepository
import com.ah.virtualphonefarm.domain.NewTask
import com.ah.virtualphonefarm.domain.ServerAddress
import com.ah.virtualphonefarm.domain.SettingsRepository
import com.ah.virtualphonefarm.domain.TaskAction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DashboardViewModel(farm: FarmRepository, settingsRepository: SettingsRepository) :
    DeviceControlViewModel(farm) {
    val settings = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())
}

class DeviceViewModel(farm: FarmRepository, settingsRepository: SettingsRepository) :
    DeviceControlViewModel(farm) {
    val settings = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    fun createTask(task: NewTask) = send("Task queued") { farm.createTask(task) }
    fun simulateError(deviceId: String) = send { farm.simulateError(deviceId) }
}

class TasksViewModel(farm: FarmRepository) : FarmViewModel(farm) {
    fun create(task: NewTask) = send("Task queued") { farm.createTask(task) }
    fun act(taskId: Int, action: TaskAction) = send { farm.taskAction(taskId, action) }
}

class LogsViewModel(farm: FarmRepository) : FarmViewModel(farm)

data class ServerTestState(val running: Boolean = false, val result: String? = null, val ok: Boolean = false)

class ServerViewModel(farm: FarmRepository, private val settingsRepository: SettingsRepository) :
    FarmViewModel(farm) {
    val settings = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    private val _test = MutableStateFlow(ServerTestState())
    val test = _test.asStateFlow()

    private fun candidate(host: String, port: String, secure: Boolean, token: String): AppSettings? {
        val error = ServerAddress.validate(host, port)
        if (error != null) {
            _test.value = ServerTestState(result = error)
            return null
        }
        return AppSettings(host.trim(), port.trim().toInt(), secure, token.trim())
    }

    fun test(host: String, port: String, secure: Boolean, token: String) {
        val target = candidate(host, port, secure, token) ?: return
        _test.value = ServerTestState(running = true)
        viewModelScope.launch {
            _test.value = farm.testConnection(target).fold(
                onSuccess = { ServerTestState(result = it, ok = true) },
                onFailure = { ServerTestState(result = it.message ?: "Connection failed") },
            )
        }
    }

    fun save(host: String, port: String, secure: Boolean, token: String) {
        val target = candidate(host, port, secure, token) ?: return
        viewModelScope.launch {
            settingsRepository.update {
                it.copy(host = target.host, port = target.port, secure = secure, token = target.token)
            }
            farm.reconnect()
            message("Server saved")
        }
    }
}

class SettingsViewModel(farm: FarmRepository, private val settingsRepository: SettingsRepository) :
    FarmViewModel(farm) {
    val settings = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    fun update(change: (AppSettings) -> AppSettings) {
        viewModelScope.launch { settingsRepository.update(change) }
    }

    fun setLimit(value: Int) = send { farm.updateServerSettings(maxActive = value) }
    fun setAutoAssign(value: Boolean) = send { farm.updateServerSettings(autoAssign = value) }
}
