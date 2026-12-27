package com.ah.virtualphonefarm.data

import com.ah.virtualphonefarm.data.local.Snapshot
import com.ah.virtualphonefarm.data.local.SnapshotDao
import com.ah.virtualphonefarm.data.remote.ApiFactory
import com.ah.virtualphonefarm.data.remote.DeviceDto
import com.ah.virtualphonefarm.data.remote.FarmApi
import com.ah.virtualphonefarm.data.remote.FarmSocket
import com.ah.virtualphonefarm.data.remote.LogDto
import com.ah.virtualphonefarm.data.remote.SettingsUpdateDto
import com.ah.virtualphonefarm.data.remote.SocketMessage
import com.ah.virtualphonefarm.data.remote.StatsDto
import com.ah.virtualphonefarm.data.remote.TaskCreateDto
import com.ah.virtualphonefarm.data.remote.TaskDto
import com.ah.virtualphonefarm.domain.AppSettings
import com.ah.virtualphonefarm.domain.Connection
import com.ah.virtualphonefarm.domain.DeviceAction
import com.ah.virtualphonefarm.domain.FarmRepository
import com.ah.virtualphonefarm.domain.FarmState
import com.ah.virtualphonefarm.domain.NewTask
import com.ah.virtualphonefarm.domain.ReconnectBackoff
import com.ah.virtualphonefarm.domain.ServerAddress
import com.ah.virtualphonefarm.domain.SettingsRepository
import com.ah.virtualphonefarm.domain.TaskAction
import com.ah.virtualphonefarm.domain.reduce
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.HttpException

class FarmRepositoryImpl(
    private val settingsRepository: SettingsRepository,
    private val factory: ApiFactory,
    private val socket: FarmSocket,
    private val cache: SnapshotDao,
    scope: CoroutineScope,
) : FarmRepository {
    private val _state = MutableStateFlow(FarmState())
    override val state = _state.asStateFlow()
    private val retry = MutableStateFlow(0)

    init {
        scope.launch {
            // Theme changes and the like must not drop the connection.
            val connectionSettings = settingsRepository.settings
                .map { AppSettings(it.host, it.port, it.secure, it.token, autoReconnect = it.autoReconnect) }
                .distinctUntilChanged()
            var server = ""
            combine(connectionSettings, retry) { settings, _ -> settings }.collectLatest { settings ->
                val url = ServerAddress.baseUrl(settings)
                if (url != server) {
                    server = url
                    _state.value = FarmState()
                    restore(url)
                }
                connect(settings)
            }
        }
    }

    override fun reconnect() {
        retry.update { it + 1 }
    }

    private suspend fun connect(settings: AppSettings) {
        val backoff = ReconnectBackoff()
        while (true) {
            _state.update { it.copy(connection = Connection.Connecting) }
            var reason = "Connection closed"
            try {
                val api = factory.api(settings)
                socket.messages(settings).collect { message ->
                    when (message) {
                        SocketMessage.Hello -> {
                            refresh(api, ServerAddress.baseUrl(settings))
                            backoff.reset()
                        }
                        is SocketMessage.Event -> _state.update { it.reduce(message.event) }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                reason = describe(e)
            }
            val wait = if (settings.autoReconnect) backoff.nextDelaySeconds() else null
            _state.update { it.copy(connection = Connection.Disconnected(reason, wait), loading = false) }
            delay((wait ?: return) * 1000)
        }
    }

    private suspend fun refresh(api: FarmApi, server: String) {
        val devices = api.devices()
        val tasks = api.tasks()
        val logs = api.logs()
        val stats = api.status()
        _state.value = FarmState(
            connection = Connection.Connected,
            devices = devices.map { it.toDomain() },
            tasks = tasks.map { it.toDomain() },
            logs = logs.map { it.toDomain() },
            stats = stats.toDomain(),
            loading = false,
        )
        val json = factory.json
        optionalCache {
            cache.replace(
                listOf(
                    Snapshot("devices", server, json.encodeToString(devices)),
                    Snapshot("tasks", server, json.encodeToString(tasks)),
                    Snapshot("logs", server, json.encodeToString(logs)),
                    Snapshot("stats", server, json.encodeToString(stats)),
                ),
            )
        }
    }

    private suspend fun restore(server: String) = optionalCache {
        val json = factory.json
        val rows = cache.load(server).associate { it.kind to it.json }
        _state.update { current ->
            current.copy(
                devices = rows["devices"]?.let { text ->
                    json.decodeFromString<List<DeviceDto>>(text).map { it.toDomain() }
                } ?: current.devices,
                tasks = rows["tasks"]?.let { text ->
                    json.decodeFromString<List<TaskDto>>(text).map { it.toDomain() }
                } ?: current.tasks,
                logs = rows["logs"]?.let { text ->
                    json.decodeFromString<List<LogDto>>(text).map { it.toDomain() }
                } ?: current.logs,
                stats = rows["stats"]?.let { json.decodeFromString<StatsDto>(it).toDomain() } ?: current.stats,
            )
        }
    }

    /** A broken cache must never break the live connection. */
    private suspend fun optionalCache(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w("FarmCache", "Cache unavailable", e)
        }
    }

    override suspend fun testConnection(settings: AppSettings): Result<String> = attempt {
        val api = factory.api(settings)
        val health = api.health()
        api.status() // also verifies the token
        "Backend ${health.status}, version ${health.version}"
    }

    override suspend fun deviceAction(deviceId: String, action: DeviceAction): Result<Unit> =
        command { deviceAction(deviceId, action.path) }

    override suspend fun simulateError(deviceId: String): Result<Unit> =
        command { deviceAction(deviceId, "simulate-error") }

    override suspend fun createTask(task: NewTask): Result<Unit> = command {
        createTask(
            TaskCreateDto(
                task.name, task.type.name.lowercase(), task.deviceId,
                task.durationSeconds, task.simulateFailure,
            ),
        )
    }

    override suspend fun taskAction(taskId: Int, action: TaskAction): Result<Unit> =
        command { taskAction(taskId, action.path) }

    override suspend fun updateServerSettings(maxActive: Int?, autoAssign: Boolean?): Result<Unit> =
        command { updateSettings(SettingsUpdateDto(maxActive, autoAssign)) }

    /** Results reach the UI through WebSocket events, so only success or failure is returned. */
    private suspend fun command(block: suspend FarmApi.() -> Any): Result<Unit> = attempt {
        factory.api(settingsRepository.settings.first()).block()
        Unit
    }

    private suspend fun <T> attempt(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(Exception(describe(e), e))
    }

    private fun describe(e: Exception): String {
        if (e !is HttpException) return e.message ?: "Network error"
        if (e.code() == 401) return "API token rejected"
        val detail = runCatching {
            factory.json.parseToJsonElement(e.response()?.errorBody()?.string().orEmpty())
                .jsonObject["detail"]?.jsonPrimitive?.content
        }.getOrNull()
        return detail ?: "Server error ${e.code()}"
    }
}
