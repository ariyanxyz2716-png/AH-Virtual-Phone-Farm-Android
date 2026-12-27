package com.ah.virtualphonefarm.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ah.virtualphonefarm.domain.DeviceAction
import com.ah.virtualphonefarm.domain.FarmRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** Shared state access and error reporting for screen view models. */
abstract class FarmViewModel(protected val farm: FarmRepository) : ViewModel() {
    val state = farm.state
    private val messageChannel = Channel<String>(Channel.BUFFERED)
    val messages = messageChannel.receiveAsFlow()

    protected fun message(text: String) {
        messageChannel.trySend(text)
    }

    protected fun send(success: String? = null, command: suspend () -> Result<*>) {
        viewModelScope.launch {
            command().fold(
                onSuccess = { success?.let(::message) },
                onFailure = { message(it.message ?: "Request failed") },
            )
        }
    }

    fun reconnect() = farm.reconnect()
}

/** For screens that control devices. */
abstract class DeviceControlViewModel(farm: FarmRepository) : FarmViewModel(farm) {
    fun act(deviceId: String, action: DeviceAction) = send { farm.deviceAction(deviceId, action) }
}
