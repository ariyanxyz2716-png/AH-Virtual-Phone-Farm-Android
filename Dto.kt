package com.ah.virtualphonefarm.data.remote

import com.ah.virtualphonefarm.domain.Device
import com.ah.virtualphonefarm.domain.DeviceState
import com.ah.virtualphonefarm.domain.FarmStats
import com.ah.virtualphonefarm.domain.FarmTask
import com.ah.virtualphonefarm.domain.LogEntry
import com.ah.virtualphonefarm.domain.TaskStatus
import com.ah.virtualphonefarm.domain.TaskType
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

private inline fun <reified T : Enum<T>> enumOr(value: String, fallback: T): T =
    enumValues<T>().firstOrNull { it.name.equals(value, ignoreCase = true) } ?: fallback

@Serializable
data class DeviceDto(
    val id: String,
    val name: String,
    @SerialName("android_version") val androidVersion: String,
    @SerialName("is_mock") val isMock: Boolean,
    val state: String,
    val health: String,
    @SerialName("cpu_percent") val cpuPercent: Double? = null,
    @SerialName("ram_percent") val ramPercent: Double? = null,
    @SerialName("current_task_name") val currentTaskName: String? = null,
    val error: String? = null,
    @SerialName("last_activity") val lastActivity: String,
) {
    fun toDomain() = Device(
        id, name, androidVersion, isMock, enumOr(state, DeviceState.ERROR), health,
        cpuPercent, ramPercent, currentTaskName, error, lastActivity,
    )
}

@Serializable
data class TaskDto(
    val id: Int,
    val name: String,
    val type: String,
    @SerialName("requested_device_id") val requestedDeviceId: String? = null,
    @SerialName("device_id") val deviceId: String? = null,
    val status: String,
    val progress: Int,
    val error: String? = null,
) {
    fun toDomain() = FarmTask(
        id, name, enumOr(type, TaskType.HEALTH_CHECK), requestedDeviceId, deviceId,
        enumOr(status, TaskStatus.FAILED), progress, error,
    )
}

@Serializable
data class LogDto(
    val id: Int,
    val timestamp: String,
    @SerialName("device_id") val deviceId: String? = null,
    val action: String,
    val result: String,
    val error: String? = null,
) {
    fun toDomain() = LogEntry(id, timestamp, deviceId, action, result, error)
}

@Serializable
data class StatsDto(
    @SerialName("total_devices") val totalDevices: Int,
    @SerialName("online_devices") val onlineDevices: Int,
    @SerialName("offline_devices") val offlineDevices: Int,
    @SerialName("running_tasks") val runningTasks: Int,
    @SerialName("completed_tasks") val completedTasks: Int,
    @SerialName("failed_tasks") val failedTasks: Int,
    @SerialName("max_active_devices") val maxActiveDevices: Int,
    @SerialName("auto_assign") val autoAssign: Boolean,
    @SerialName("system_status") val systemStatus: String,
) {
    fun toDomain() = FarmStats(
        totalDevices, onlineDevices, offlineDevices, runningTasks, completedTasks,
        failedTasks, maxActiveDevices, autoAssign, systemStatus,
    )
}

@Serializable
data class HealthDto(val status: String, val version: String)

@Serializable
data class TaskCreateDto(
    val name: String,
    val type: String,
    @SerialName("device_id") val deviceId: String?,
    @SerialName("duration_seconds") val durationSeconds: Int,
    @SerialName("simulate_failure") val simulateFailure: Boolean,
)

@Serializable
data class SettingsUpdateDto(
    @SerialName("max_active_devices") val maxActiveDevices: Int? = null,
    @SerialName("auto_assign") val autoAssign: Boolean? = null,
)
