package com.ah.virtualphonefarm.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface FarmRepository {
    val state: StateFlow<FarmState>
    fun reconnect()
    suspend fun testConnection(settings: AppSettings): Result<String>
    suspend fun deviceAction(deviceId: String, action: DeviceAction): Result<Unit>
    suspend fun simulateError(deviceId: String): Result<Unit>
    suspend fun createTask(task: NewTask): Result<Unit>
    suspend fun taskAction(taskId: Int, action: TaskAction): Result<Unit>
    suspend fun updateServerSettings(maxActive: Int? = null, autoAssign: Boolean? = null): Result<Unit>
}

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun update(change: (AppSettings) -> AppSettings)
}
