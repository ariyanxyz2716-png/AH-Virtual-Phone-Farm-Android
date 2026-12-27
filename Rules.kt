package com.ah.virtualphonefarm.domain

private const val MAX_LOGS = 200

object ServerAddress {
    private val HOST = Regex("^[A-Za-z0-9]([A-Za-z0-9.-]{0,251}[A-Za-z0-9])?$")

    /** Returns an error message, or null when the address is usable. */
    fun validate(host: String, port: String): String? = when {
        !HOST.matches(host.trim()) -> "Enter an IP address or host name, without http://"
        port.trim().toIntOrNull() !in 1..65535 -> "Port must be between 1 and 65535"
        else -> null
    }

    fun baseUrl(settings: AppSettings): String =
        "${if (settings.secure) "https" else "http"}://${settings.host.trim()}:${settings.port}/"
}

/** 1, 2, 4, 8, 16, then 30 seconds. */
class ReconnectBackoff(private val maxSeconds: Long = 30) {
    private var next = 1L
    fun nextDelaySeconds(): Long = next.also { next = (next * 2).coerceAtMost(maxSeconds) }
    fun reset() {
        next = 1
    }
}

enum class DeviceAction(val path: String, val label: String) {
    START("start", "Start"),
    STOP("stop", "Stop"),
    RESTART("restart", "Restart"),
}

fun Device.allows(action: DeviceAction): Boolean = when (action) {
    DeviceAction.START -> state == DeviceState.OFFLINE
    DeviceAction.STOP -> state != DeviceState.OFFLINE && state != DeviceState.STOPPING
    DeviceAction.RESTART -> state != DeviceState.STOPPING
}

enum class TaskAction(val path: String, val label: String) {
    PAUSE("pause", "Pause"),
    RESUME("resume", "Resume"),
    CANCEL("cancel", "Cancel"),
}

fun FarmTask.actions(): List<TaskAction> = when (status) {
    TaskStatus.QUEUED, TaskStatus.RUNNING -> listOf(TaskAction.PAUSE, TaskAction.CANCEL)
    TaskStatus.PAUSED -> listOf(TaskAction.RESUME, TaskAction.CANCEL)
    else -> emptyList()
}

fun FarmState.reduce(event: FarmEvent): FarmState = when (event) {
    is FarmEvent.DeviceChanged ->
        copy(devices = (devices.filterNot { it.id == event.device.id } + event.device).sortedBy { it.id })
    is FarmEvent.TaskChanged ->
        copy(tasks = (tasks.filterNot { it.id == event.task.id } + event.task).sortedByDescending { it.id })
    is FarmEvent.Logged ->
        copy(logs = (listOf(event.entry) + logs.filterNot { it.id == event.entry.id }).take(MAX_LOGS))
    is FarmEvent.StatsChanged -> copy(stats = event.stats)
}
