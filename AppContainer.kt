package com.ah.virtualphonefarm.di

import android.content.Context
import androidx.room.Room
import com.ah.virtualphonefarm.data.FarmRepositoryImpl
import com.ah.virtualphonefarm.data.local.FarmDatabase
import com.ah.virtualphonefarm.data.local.SettingsStore
import com.ah.virtualphonefarm.data.remote.ApiFactory
import com.ah.virtualphonefarm.data.remote.FarmSocket
import com.ah.virtualphonefarm.domain.FarmRepository
import com.ah.virtualphonefarm.domain.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Manual dependency injection: one place that wires implementations to interfaces. */
class AppContainer(context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val database = Room.databaseBuilder(context, FarmDatabase::class.java, "farm.db").build()
    private val factory = ApiFactory()

    val settings: SettingsRepository = SettingsStore(context)
    val farm: FarmRepository =
        FarmRepositoryImpl(settings, factory, FarmSocket(factory), database.snapshots(), scope)
}
