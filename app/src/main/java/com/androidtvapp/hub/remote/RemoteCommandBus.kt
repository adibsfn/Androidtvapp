package com.androidtvapp.hub.remote

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

data class RemoteServerState(
    val isRunning: Boolean = false,
    val wifiConnected: Boolean = false,
    val url: String = "",
    val mdnsName: String = "",
    val connectedClients: Int = 0,
    val lastCommand: String = "Belum ada perintah"
)

object RemoteCommandBus {
    private val _state = MutableStateFlow(RemoteServerState())
    val state = _state.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 32)
    val events = _events.asSharedFlow()

    fun updateState(transform: (RemoteServerState) -> RemoteServerState) {
        _state.value = transform(_state.value)
    }

    fun emitCommand(message: String) {
        _state.value = _state.value.copy(lastCommand = message)
        _events.tryEmit(message)
    }
}
