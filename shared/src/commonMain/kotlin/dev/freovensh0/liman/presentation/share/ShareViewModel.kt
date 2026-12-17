package dev.freovensh0.liman.presentation.share

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.freovensh0.liman.companion.ActionOutcome
import dev.freovensh0.liman.companion.CompanionController
import dev.freovensh0.liman.core.model.Device
import dev.freovensh0.liman.core.model.DeviceKind
import dev.freovensh0.liman.core.model.SharedPayload
import dev.freovensh0.liman.data.repository.DeviceRepository
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ShareFeedback(
    val message: String,
    val isError: Boolean,
)

data class ShareUiState(
    val devices: ImmutableList<Device> = persistentListOf(),
    val sendingDeviceId: String? = null,
    val progress: Float? = null,
    val feedback: ShareFeedback? = null,
)

class ShareViewModel(
    deviceRepository: DeviceRepository,
    private val companionController: CompanionController,
) : ViewModel() {
    private val _state = MutableStateFlow(ShareUiState())
    val state: StateFlow<ShareUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            deviceRepository.observeDevices().collect { devices ->
                _state.update {
                    it.copy(devices = devices.filter { device -> device.kind == DeviceKind.COMPANION }.toImmutableList())
                }
            }
        }
    }

    fun clearFeedback() {
        _state.update { it.copy(feedback = null, progress = null) }
    }

    fun send(deviceId: String, payload: SharedPayload) {
        val current = _state.value
        if (current.sendingDeviceId != null) return
        val device = current.devices.firstOrNull { it.id == deviceId } ?: return
        if (payload.isEmpty) return
        _state.update {
            it.copy(
                sendingDeviceId = device.id,
                progress = null,
                feedback = null,
            )
        }
        viewModelScope.launch {
            var lastError: String? = null
            try {
                payload.files.forEach { file ->
                    val outcome = companionController.sendFile(device, file) { sent, total ->
                        val denominator = total ?: file.sizeBytes
                        val fraction = denominator?.takeIf { it > 0L }?.let { size ->
                            (sent.toDouble() / size.toDouble()).toFloat().coerceIn(0f, 1f)
                        }
                        _state.update { it.copy(progress = fraction) }
                    }
                    if (outcome is ActionOutcome.Failure) {
                        lastError = outcome.reason.ifBlank { "Dosya gonderilemedi." }
                    }
                }
                val text = payload.text?.trim().orEmpty()
                if (text.isNotEmpty()) {
                    val outcome = companionController.sendSharedText(device, text)
                    if (outcome is ActionOutcome.Failure) {
                        lastError = outcome.reason.ifBlank { "Metin gonderilemedi." }
                    }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Throwable) {
                lastError = error.message?.takeIf { it.isNotBlank() } ?: "Paylasim gonderilemedi."
            }
            val failure = lastError
            _state.update {
                it.copy(
                    sendingDeviceId = null,
                    progress = null,
                    feedback = if (failure == null) {
                        ShareFeedback("${device.name} cihazina gonderildi.", false)
                    } else {
                        ShareFeedback(failure, true)
                    },
                )
            }
        }
    }
}
