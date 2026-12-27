package com.ah.virtualphonefarm.domain

enum class DeviceState { OFFLINE, STARTING, ONLINE, BUSY, STOPPING, ERROR }

enum class TaskStatus { QUEUED, RUNNING, PAUSED, COMPLETED, FAILED, CANCELLED }

enum class TaskType(val label: String) {
    HEALTH_CHECK("Health check"),
    SCREENSHOT("Screenshot"),
    OPEN_APP("Open app"),
    WAIT("Wait"),
}

data class Device(
    val id: String,
    val name: String,
    val androidVersion: String,
    val isMock: Boolean,
    val state: DeviceState,
    val health: String,
    val cpuPercent: Double?,
    val ramPercent: Double?,
    val currentTaskName: String?,
    val error: String?,
    val lastActivity: String,
)

data class FarmTask(
    val id: Int,
    val name: String,
    val type: TaskType,
    val requestedDeviceId: String?,
    val deviceId: String?,
    val status: TaskStatus,
    val progress: Int,
    val error: String?,
)

data class LogEntry(
    val id: Int,
    val timestamp: String,
    val deviceId: String?,
    val action: String,
    val result: String,
    val error: String?,
)

data class FarmStats(
    val totalDevices: Int,
    val onlineDevices: Int,
    val offlineDevices: Int,
    val runningTasks: Int,
    val completedTasks: Int,
    val failedTasks: Int,
    val maxActiveDevices: Int,
    val autoAssign: Boolean,
    val systemStatus: String,
)

data class NewTask(
    val name: String,
    val type: TaskType,
    val deviceId: String?,
    val durationSeconds: Int,
    val simulateFailure: Boolean,
)

sealed interface Connection {
    data object Connecting : Connection
    data object Connected : Connection
    data class Disconnected(val reason: String, val retryInSeconds: Long?) : Connection
}

data class FarmState(
    val connection: Connection = Connection.Connecting,
    val devices: List<Device> = emptyList(),
    val tasks: List<FarmTask> = emptyList(),
    val logs: List<LogEntry> = emptyList(),
    val stats: FarmStats? = null,
    val loading: Boolean = true,
) {
    /** Data shown while not connected is cached and may be out of date. */
    val stale: Boolean get() = connection != Connection.Connected
}

sealed interface FarmEvent {
    data class DeviceChanged(val device: Device) : FarmEvent
    data class TaskChanged(val task: FarmTask) : FarmEvent
    data class Logged(val entry: LogEntry) : FarmEvent
    data class StatsChanged(val stats: FarmStats) : FarmEvent
}

enum class ThemeMode { DARK, LIGHT, SYSTEM }

data class AppSettings(
    val host: String = "10.0.2.2",
    val port: Int = 8000,
    val secure: Boolean = false,
    val token: String = "",
    val theme: ThemeMode = ThemeMode.DARK,
    val autoReconnect: Boolean = true,
    val confirmStop: Boolean = true,
)
