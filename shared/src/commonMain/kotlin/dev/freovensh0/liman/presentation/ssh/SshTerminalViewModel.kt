package dev.freovensh0.liman.presentation.ssh

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.freovensh0.liman.core.model.Device
import dev.freovensh0.liman.core.model.DeviceKind
import dev.freovensh0.liman.data.repository.DeviceRepository
import dev.freovensh0.liman.ssh.SshConnectionHandle
import dev.freovensh0.liman.ssh.SshService
import dev.freovensh0.liman.ssh.SshTerminal
import dev.freovensh0.liman.ssh.SshTerminalBuffer
import dev.freovensh0.liman.ssh.toSshMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SshTerminalStatus { Loading, Connecting, Connected, Closed, Error }

data class SshTerminalUiState(
    val device: Device? = null,
    val loadingDevice: Boolean = true,
    val status: SshTerminalStatus = SshTerminalStatus.Loading,
    val output: String = "",
    val composer: String = "",
    val error: String? = null,
)

class SshTerminalViewModel(
    private val deviceId: String,
    private val deviceRepository: DeviceRepository,
    private val sshService: SshService,
) : ViewModel() {
    private val _state = MutableStateFlow(SshTerminalUiState())
    val state: StateFlow<SshTerminalUiState> = _state.asStateFlow()

    private val buffer = SshTerminalBuffer()
    private var connection: SshConnectionHandle? = null
    private var session: SshTerminal? = null
    private var outputJob: Job? = null
    private var closedJob: Job? = null
    private var connectJob: Job? = null
    private var connecting = false
    private var generation = 0

    init {
        viewModelScope.launch {
            deviceRepository.observeDevice(deviceId).collect { device ->
                _state.update { it.copy(device = device, loadingDevice = false) }
            }
        }
    }

    fun onScreenShown() {
        val current = _state.value
        val device = current.device ?: return
        if (current.status == SshTerminalStatus.Connected || current.status == SshTerminalStatus.Connecting) {
            return
        }
        if (current.status == SshTerminalStatus.Closed) {
            buffer.clear()
            _state.update { it.copy(output = "", error = null) }
        }
        connect(device)
    }

    fun reconnect() {
        val device = _state.value.device ?: return
        buffer.clear()
        _state.update { it.copy(output = "", error = null) }
        connect(device)
    }

    fun updateComposer(value: String) {
        _state.update { it.copy(composer = value) }
    }

    fun send() {
        val text = _state.value.composer
        if (text.isEmpty()) return
        _state.update { it.copy(composer = "") }
        sendRaw("$text\n")
    }

    fun sendRaw(text: String) {
        val active = session ?: return
        viewModelScope.launch {
            runCatching { active.send(text) }
        }
    }

    fun clearOutput() {
        buffer.clear()
        _state.update { it.copy(output = "") }
    }

    fun disconnect() {
        generation++
        connecting = false
        connectJob?.cancel()
        connectJob = null
        closeSession()
        _state.update {
            if (it.status == SshTerminalStatus.Loading) it else it.copy(status = SshTerminalStatus.Closed)
        }
    }

    override fun onCleared() {
        generation++
        connectJob?.cancel()
        connectJob = null
        closeSession()
    }

    private fun connect(device: Device) {
        if (connecting) return
        connecting = true
        val token = ++generation
        connectJob?.cancel()
        connectJob = null
        closeSession()
        _state.update { it.copy(status = SshTerminalStatus.Connecting, error = null) }
        connectJob = viewModelScope.launch {
            var localHandle: SshConnectionHandle? = null
            var localTerminal: SshTerminal? = null
            try {
                if (device.kind != DeviceKind.SSH) {
                    _state.update {
                        it.copy(
                            status = SshTerminalStatus.Error,
                            error = "Bu cihaz SSH hedefi degil.",
                        )
                    }
                    return@launch
                }
                val handle = sshService.connect(device)
                localHandle = handle
                connection = handle
                val terminal = handle.openShell()
                localTerminal = terminal
                session = terminal
                _state.update { it.copy(status = SshTerminalStatus.Connected, error = null) }
                observe(terminal)
            } catch (error: CancellationException) {
                runCatching { localTerminal?.close() }
                runCatching { localHandle?.close() }
                if (token == generation) {
                    cancelObserving()
                    if (session === localTerminal) session = null
                    if (connection === localHandle) connection = null
                }
                throw error
            } catch (error: Throwable) {
                if (token == generation) {
                    closeSession()
                    _state.update {
                        it.copy(
                            status = SshTerminalStatus.Error,
                            error = error.toSshMessage("SSH baglantisi kurulamadi."),
                        )
                    }
                } else {
                    runCatching { localTerminal?.close() }
                    runCatching { localHandle?.close() }
                }
            } finally {
                if (token == generation) {
                    connecting = false
                    connectJob = null
                }
            }
        }
    }

    private fun observe(terminal: SshTerminal) {
        outputJob?.cancel()
        closedJob?.cancel()
        outputJob = viewModelScope.launch {
            terminal.output.collect { chunk ->
                buffer.append(chunk)
                _state.update { it.copy(output = buffer.text()) }
            }
        }
        closedJob = viewModelScope.launch {
            terminal.closedMessage.collect { message ->
                if (message != null) {
                    _state.update {
                        it.copy(status = SshTerminalStatus.Closed, error = message)
                    }
                }
            }
        }
    }

    private fun cancelObserving() {
        outputJob?.cancel()
        outputJob = null
        closedJob?.cancel()
        closedJob = null
    }

    private fun closeResources() {
        runCatching { session?.close() }
        session = null
        runCatching { connection?.close() }
        connection = null
    }

    private fun closeSession() {
        cancelObserving()
        closeResources()
    }
}
