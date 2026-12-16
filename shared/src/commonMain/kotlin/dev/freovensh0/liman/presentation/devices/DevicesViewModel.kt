package dev.freovensh0.liman.presentation.devices

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.freovensh0.liman.companion.CompanionController
import dev.freovensh0.liman.companion.CompanionServerStatus
import dev.freovensh0.liman.core.model.Device
import dev.freovensh0.liman.core.model.PlatformInfo
import dev.freovensh0.liman.data.repository.DeviceRepository
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

data class DevicesUiState(
    val devices: ImmutableList<Device> = persistentListOf(),
    val loaded: Boolean = false,
    val serverStatus: CompanionServerStatus = CompanionServerStatus.Stopped,
)

class DevicesViewModel(
    private val deviceRepository: DeviceRepository,
    val platformInfo: PlatformInfo,
    companionController: CompanionController,
) : ViewModel() {
    val state: StateFlow<DevicesUiState> = combine(
        deviceRepository.observeDevices()
            .map { devices -> devices to true }
            .onStart { emit(emptyList<Device>() to false) },
        companionController.serverStatus,
    ) { (devices, loaded), serverStatus ->
        DevicesUiState(
            devices = devices.toImmutableList(),
            loaded = loaded,
            serverStatus = serverStatus,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DevicesUiState(),
    )
}
