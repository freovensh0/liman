@file:OptIn(ExperimentalUuidApi::class)

package dev.freovensh0.liman.presentation.adddevice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.freovensh0.liman.companion.CompanionController
import dev.freovensh0.liman.companion.DEFAULT_COMPANION_PORT
import dev.freovensh0.liman.companion.PairingOutcome
import dev.freovensh0.liman.companion.PairingSessionInfo
import dev.freovensh0.liman.core.model.Device
import dev.freovensh0.liman.core.model.DeviceKind
import dev.freovensh0.liman.core.model.PlatformKind
import dev.freovensh0.liman.data.repository.DeviceRepository
import dev.freovensh0.liman.presentation.common.normalizeHttpUrl
import dev.freovensh0.liman.presentation.common.nowEpochMs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

enum class AddDeviceMode { Pair, Join, Ssh }

data class AddDeviceUiState(
    val mode: AddDeviceMode = AddDeviceMode.Pair,
    val pairingSession: PairingSessionInfo? = null,
    val pairingError: String? = null,
    val joinHost: String = "",
    val joinPort: String = DEFAULT_COMPANION_PORT.toString(),
    val joinCode: String = "",
    val claimInProgress: Boolean = false,
    val claimError: String? = null,
    val sshName: String = "",
    val sshHost: String = "",
    val sshPort: String = "22",
    val sshUser: String = "",
    val sshOpencodeUrl: String = "",
    val sshSaving: Boolean = false,
    val sshError: String? = null,
    val savedDeviceId: String? = null,
)

class AddDeviceViewModel(
    private val deviceRepository: DeviceRepository,
    private val companionController: CompanionController,
) : ViewModel() {
    private val _state = MutableStateFlow(AddDeviceUiState())
    val state: StateFlow<AddDeviceUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            companionController.pairingSession.collect { session ->
                _state.update { it.copy(pairingSession = session) }
            }
        }
    }

    fun setMode(mode: AddDeviceMode) {
        _state.update { it.copy(mode = mode, claimError = null, sshError = null) }
    }

    fun beginPairing() {
        _state.update { it.copy(pairingError = null) }
        runCatching { companionController.beginPairing() }.onFailure { error ->
            _state.update {
                it.copy(
                    pairingError = error.message?.takeIf { message -> message.isNotBlank() }
                        ?: "Eslestirme oturumu baslatilamadi.",
                )
            }
        }
    }

    fun cancelPairing() {
        runCatching { companionController.cancelPairing() }
    }

    fun updateJoinHost(value: String) {
        _state.update { it.copy(joinHost = value, claimError = null) }
    }

    fun updateJoinPort(value: String) {
        _state.update {
            it.copy(joinPort = value.filter { char -> char.isDigit() }.take(5), claimError = null)
        }
    }

    fun updateJoinCode(value: String) {
        _state.update {
            it.copy(joinCode = value.filter { char -> char.isDigit() }.take(6), claimError = null)
        }
    }

    fun applyScannedPayload(raw: String): Boolean {
        val form = pairingPayloadToJoinForm(raw)
        if (form == null) {
            _state.update { it.copy(claimError = "QR kod gecersiz.") }
            return false
        }
        _state.update {
            it.copy(
                joinHost = form.host,
                joinPort = form.port,
                joinCode = form.code,
                claimError = null,
            )
        }
        return true
    }

    fun claimPairing() {
        val current = _state.value
        if (current.claimInProgress) return
        val host = current.joinHost.trim()
        val port = current.joinPort.toIntOrNull()
        val code = current.joinCode
        val validationError = when {
            host.isEmpty() -> "Hedef adresi bos olamaz."
            port == null || port !in 1..65535 -> "Port 1 ile 65535 arasinda olmali."
            code.length != 6 -> "6 haneli kodu girin."
            else -> null
        }
        if (validationError != null) {
            _state.update { it.copy(claimError = validationError) }
            return
        }
        _state.update { it.copy(claimInProgress = true, claimError = null) }
        viewModelScope.launch {
            val outcome = try {
                companionController.claimPairing(host, port!!, code)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                PairingOutcome.Failure(e.message?.takeIf { it.isNotBlank() } ?: "Eslestirme baslatilamadi.")
            }
            when (outcome) {
                is PairingOutcome.Success -> _state.update {
                    it.copy(
                        claimInProgress = false,
                        claimError = null,
                        joinCode = "",
                        savedDeviceId = outcome.device.id,
                    )
                }
                is PairingOutcome.Failure -> _state.update {
                    it.copy(
                        claimInProgress = false,
                        claimError = outcome.reason.ifBlank { "Eslestirme basarisiz." },
                    )
                }
            }
        }
    }

    fun updateSshName(value: String) {
        _state.update { it.copy(sshName = value, sshError = null) }
    }

    fun updateSshHost(value: String) {
        _state.update { it.copy(sshHost = value, sshError = null) }
    }

    fun updateSshPort(value: String) {
        _state.update {
            it.copy(sshPort = value.filter { char -> char.isDigit() }.take(5), sshError = null)
        }
    }

    fun updateSshUser(value: String) {
        _state.update { it.copy(sshUser = value, sshError = null) }
    }

    fun updateSshOpencodeUrl(value: String) {
        _state.update { it.copy(sshOpencodeUrl = value, sshError = null) }
    }

    fun saveSshDevice() {
        val current = _state.value
        if (current.sshSaving) return
        val name = current.sshName.trim()
        val host = current.sshHost.trim()
        val port = current.sshPort.toIntOrNull()
        val user = current.sshUser.trim()
        val validationError = when {
            name.isEmpty() -> "Cihaz adi bos olamaz."
            host.isEmpty() -> "SSH adresi bos olamaz."
            port == null || port !in 1..65535 -> "SSH portu 1 ile 65535 arasinda olmali."
            user.isEmpty() -> "Kullanici adi bos olamaz."
            else -> null
        }
        if (validationError != null) {
            _state.update { it.copy(sshError = validationError) }
            return
        }
        val opencodeUrl = current.sshOpencodeUrl.trim().let { raw ->
            if (raw.isEmpty()) null else normalizeHttpUrl(raw)
        }
        _state.update { it.copy(sshSaving = true, sshError = null) }
        viewModelScope.launch {
            val now = nowEpochMs()
            val device = Device(
                id = Uuid.random().toString(),
                name = name,
                kind = DeviceKind.SSH,
                platform = PlatformKind.LINUX,
                host = host,
                port = DEFAULT_COMPANION_PORT,
                token = null,
                opencodeUrl = opencodeUrl,
                sshUser = user,
                sshPort = port,
                lastSeenAt = null,
                createdAt = now,
                updatedAt = now,
            )
            try {
                withContext(Dispatchers.IO) { deviceRepository.save(device) }
                _state.update {
                    it.copy(sshSaving = false, savedDeviceId = device.id, sshError = null)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _state.update {
                    it.copy(
                        sshSaving = false,
                        sshError = e.message?.takeIf { message -> message.isNotBlank() }
                            ?: "SSH hedefi kaydedilemedi.",
                    )
                }
            }
        }
    }

    fun consumeSavedDevice() {
        _state.update { it.copy(savedDeviceId = null) }
    }
}
