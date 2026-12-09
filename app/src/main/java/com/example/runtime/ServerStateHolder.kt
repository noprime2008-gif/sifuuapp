package com.example.runtime

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class RunnerStatus(val label: String) {
    IDLE("IDLE"),
    INSTALLING("INSTALLING"),
    STARTING("STARTING"),
    RUNNING("RUNNING"),
    STOPPED("STOPPED")
}

data class RunnerUiState(
    val status: RunnerStatus = RunnerStatus.IDLE,
    val localhostUrl: String? = null,
    val errorNotice: String? = null
)

object ServerStateHolder {
    private val _state = MutableStateFlow(RunnerUiState())
    val state: StateFlow<RunnerUiState> = _state.asStateFlow()

    fun setInstalling() {
        _state.value = _state.value.copy(
            status = RunnerStatus.INSTALLING,
            errorNotice = null
        )
    }

    fun setStarting() {
        _state.value = _state.value.copy(
            status = RunnerStatus.STARTING,
            errorNotice = null
        )
    }

    fun setRunning(url: String) {
        _state.value = RunnerUiState(
            status = RunnerStatus.RUNNING,
            localhostUrl = url,
            errorNotice = null
        )
    }

    fun setStopped(manualStop: Boolean = true) {
        _state.value = RunnerUiState(
            status = if (manualStop) RunnerStatus.STOPPED else RunnerStatus.IDLE,
            localhostUrl = null,
            errorNotice = null
        )
    }

    fun setIdle(errorNotice: String? = null) {
        _state.value = RunnerUiState(
            status = RunnerStatus.IDLE,
            localhostUrl = null,
            errorNotice = errorNotice
        )
    }
}
