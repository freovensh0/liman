package dev.freovensh0.liman.presentation.devices

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.freovensh0.liman.core.model.Device
import dev.freovensh0.liman.core.model.PlatformInfo
import dev.freovensh0.liman.data.repository.DeviceRepository
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class DevicesUiState(
    val devices: ImmutableList<Device> = persistentListOf(),
)

class DevicesViewModel(
    private val deviceRepository: DeviceRepository,
    val platformInfo: PlatformInfo,
) : ViewModel() {
    val state: StateFlow<DevicesUiState> = deviceRepository.observeDevices()
        .map { DevicesUiState(devices = it.toImmutableList()) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = DevicesUiState(),
        )
}
