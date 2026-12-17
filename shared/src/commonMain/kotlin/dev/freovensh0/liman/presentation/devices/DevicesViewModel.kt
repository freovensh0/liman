package dev.freovensh0.liman.presentation.devices

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.freovensh0.liman.companion.CompanionController
import dev.freovensh0.liman.companion.CompanionServerStatus
import dev.freovensh0.liman.core.model.Device
import dev.freovensh0.liman.core.model.PlatformInfo
import dev.freovensh0.liman.data.repository.DeviceRepository
import dev.freovensh0.liman.platform.TailscaleStatus
import dev.freovensh0.liman.platform.currentTailscaleStatus
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

data class DevicesUiState(
    val devices: ImmutableList<Device> = persistentListOf(),
    val loaded: Boolean = false,
    val serverStatus: CompanionServerStatus = CompanionServerStatus.Stopped,
    val tailscaleStatus: TailscaleStatus = TailscaleStatus.Checking,
)

class DevicesViewModel(
    private val deviceRepository: DeviceRepository,
    val platformInfo: PlatformInfo,
    companionController: CompanionController,
) : ViewModel() {
    private val tailscaleStatus: Flow<TailscaleStatus> = flow {
        while (true) {
            emit(currentTailscaleStatus())
            delay(TAILSCALE_POLL_MS)
        }
    }.flowOn(Dispatchers.IO)

    val state: StateFlow<DevicesUiState> = combine(
        deviceRepository.observeDevices()
            .map { devices -> devices to true }
            .onStart { emit(emptyList<Device>() to false) },
        companionController.serverStatus,
        tailscaleStatus,
    ) { (devices, loaded), serverStatus, tailscale ->
        DevicesUiState(
            devices = devices.toImmutableList(),
            loaded = loaded,
            serverStatus = serverStatus,
            tailscaleStatus = tailscale,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DevicesUiState(),
    )

    private companion object {
        const val TAILSCALE_POLL_MS = 3_000L
    }
}
