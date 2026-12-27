package com.ah.virtualphonefarm.data.local

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ah.virtualphonefarm.domain.AppSettings
import com.ah.virtualphonefarm.domain.SettingsRepository
import com.ah.virtualphonefarm.domain.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dataStore by preferencesDataStore("settings")

private val HOST = stringPreferencesKey("host")
private val PORT = intPreferencesKey("port")
private val SECURE = booleanPreferencesKey("secure")
private val TOKEN = stringPreferencesKey("token")
private val THEME = stringPreferencesKey("theme")
private val RECONNECT = booleanPreferencesKey("auto_reconnect")
private val CONFIRM = booleanPreferencesKey("confirm_stop")

class SettingsStore(private val context: Context) : SettingsRepository {
    override val settings: Flow<AppSettings> = context.dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it.read() }

    override suspend fun update(change: (AppSettings) -> AppSettings) {
        context.dataStore.edit { it.write(change(it.read())) }
    }

    private fun Preferences.read(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            host = this[HOST] ?: d.host,
            port = this[PORT] ?: d.port,
            secure = this[SECURE] ?: d.secure,
            token = this[TOKEN] ?: d.token,
            theme = ThemeMode.entries.firstOrNull { it.name == this[THEME] } ?: d.theme,
            autoReconnect = this[RECONNECT] ?: d.autoReconnect,
            confirmStop = this[CONFIRM] ?: d.confirmStop,
        )
    }

    private fun MutablePreferences.write(s: AppSettings) {
        this[HOST] = s.host
        this[PORT] = s.port
        this[SECURE] = s.secure
        this[TOKEN] = s.token
        this[THEME] = s.theme.name
        this[RECONNECT] = s.autoReconnect
        this[CONFIRM] = s.confirmStop
    }
}
