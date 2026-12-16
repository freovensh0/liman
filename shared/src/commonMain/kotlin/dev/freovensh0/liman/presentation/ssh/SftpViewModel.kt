package dev.freovensh0.liman.presentation.ssh

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.freovensh0.liman.core.model.Device
import dev.freovensh0.liman.core.model.DeviceKind
import dev.freovensh0.liman.core.model.PickedFile
import dev.freovensh0.liman.data.repository.DeviceRepository
import dev.freovensh0.liman.presentation.common.formatBytes
import dev.freovensh0.liman.ssh.SftpEntry
import dev.freovensh0.liman.ssh.SshConnectionHandle
import dev.freovensh0.liman.ssh.SshService
import dev.freovensh0.liman.ssh.sftpChildPath
import dev.freovensh0.liman.ssh.sftpParentPath
import dev.freovensh0.liman.ssh.toSshMessage
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class SftpStatus { Loading, Connecting, Connected, Error, Closed }

enum class SftpTransferDirection { Upload, Download }

enum class SftpTransferStatus { Active, Done, Failed }

data class SftpFeedback(
    val message: String,
    val isError: Boolean,
)

data class SftpTransferUi(
    val name: String,
    val direction: SftpTransferDirection,
    val sentBytes: Long = 0L,
    val totalBytes: Long? = null,
    val status: SftpTransferStatus = SftpTransferStatus.Active,
) {
    val fraction: Float?
        get() = totalBytes?.takeIf { it > 0L }?.let { total ->
            (sentBytes.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f)
        }

    val percent: Int?
        get() = fraction?.let { (it * 100f).roundToInt() }
}

data class SftpUiState(
    val device: Device? = null,
    val loadingDevice: Boolean = true,
    val status: SftpStatus = SftpStatus.Loading,
    val currentPath: String = ".",
    val entries: ImmutableList<SftpEntry> = persistentListOf(),
    val listing: Boolean = false,
    val busy: Boolean = false,
    val transfer: SftpTransferUi? = null,
    val error: String? = null,
    val feedback: SftpFeedback? = null,
)

class SftpViewModel(
    private val deviceId: String,
    private val deviceRepository: DeviceRepository,
    private val sshService: SshService,
) : ViewModel() {
    private val _state = MutableStateFlow(SftpUiState())
    val state: StateFlow<SftpUiState> = _state.asStateFlow()

    private var handle: SshConnectionHandle? = null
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
        if (current.status == SftpStatus.Connected || current.status == SftpStatus.Connecting) return
        if (current.status == SftpStatus.Closed) {
            _state.update {
                it.copy(
                    currentPath = ".",
                    entries = persistentListOf(),
                    transfer = null,
                    error = null,
                    feedback = null,
                )
            }
        }
        connect(device)
    }

    fun reconnect() {
        val device = _state.value.device ?: return
        connect(device)
    }

    fun refresh() {
        val path = _state.value.currentPath
        viewModelScope.launch { loadEntries(path) }
    }

    fun open(entry: SftpEntry) {
        if (!entry.isDirectory) return
        viewModelScope.launch { loadEntries(entry.path) }
    }

    fun goUp() {
        val parent = sftpParentPath(_state.value.currentPath)
        if (parent == _state.value.currentPath) return
        viewModelScope.launch { loadEntries(parent) }
    }

    fun download(entry: SftpEntry) {
        if (entry.isDirectory) return
        val active = handle ?: return
        if (_state.value.transfer?.status == SftpTransferStatus.Active) return
        _state.update {
            it.copy(
                transfer = SftpTransferUi(
                    name = entry.name,
                    direction = SftpTransferDirection.Download,
                    totalBytes = entry.size.takeIf { size -> size > 0L },
                ),
                feedback = null,
            )
        }
        viewModelScope.launch {
            try {
                val result = active.download(entry.path) { sent, total ->
                    _state.update { current ->
                        val transfer = current.transfer ?: return@update current
                        current.copy(
                            transfer = transfer.copy(
                                sentBytes = sent,
                                totalBytes = total.takeIf { value -> value > 0L } ?: transfer.totalBytes,
                            ),
                        )
                    }
                }
                _state.update {
                    it.copy(
                        transfer = it.transfer?.copy(
                            sentBytes = result.byteCount,
                            status = SftpTransferStatus.Done,
                        ),
                        feedback = SftpFeedback(
                            message = "${result.savedName} indirildi (${formatBytes(result.byteCount)}).",
                            isError = false,
                        ),
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                _state.update {
                    it.copy(
                        transfer = it.transfer?.copy(status = SftpTransferStatus.Failed),
                        feedback = SftpFeedback(
                            message = error.toSshMessage("Dosya indirilemedi."),
                            isError = true,
                        ),
                    )
                }
            }
        }
    }

    fun upload(files: List<PickedFile>) {
        if (files.isEmpty()) return
        val active = handle ?: return
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, feedback = null) }
        viewModelScope.launch {
            var failed = 0
            var lastError: String? = null
            files.forEach { file ->
                _state.update {
                    it.copy(
                        transfer = SftpTransferUi(
                            name = file.name,
                            direction = SftpTransferDirection.Upload,
                            totalBytes = file.sizeBytes,
                        ),
                    )
                }
                try {
                    active.upload(file, _state.value.currentPath) { sent, total ->
                        _state.update { current ->
                            val transfer = current.transfer ?: return@update current
                            current.copy(
                                transfer = transfer.copy(
                                    sentBytes = sent,
                                    totalBytes = total ?: transfer.totalBytes,
                                ),
                            )
                        }
                    }
                    _state.update {
                        it.copy(transfer = it.transfer?.copy(status = SftpTransferStatus.Done))
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Throwable) {
                    failed++
                    lastError = error.toSshMessage("Dosya yuklenemedi.")
                    _state.update {
                        it.copy(transfer = it.transfer?.copy(status = SftpTransferStatus.Failed))
                    }
                }
            }
            val message = if (failed == 0) {
                "${files.size} dosya gonderildi."
            } else {
                "$failed dosya gonderilemedi. ${lastError.orEmpty()}".trim()
            }
            _state.update {
                it.copy(
                    busy = false,
                    feedback = SftpFeedback(message = message, isError = failed > 0),
                )
            }
            loadEntries(_state.value.currentPath)
        }
    }

    fun createDirectory(rawName: String) {
        val name = rawName.trim()
        val validation = when {
            name.isEmpty() -> "Klasor adi bos olamaz."
            name.contains('/') -> "Klasor adi egik cizgi iceremez."
            else -> null
        }
        if (validation != null) {
            _state.update { it.copy(feedback = SftpFeedback(validation, true)) }
            return
        }
        val active = handle ?: return
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, feedback = null) }
        viewModelScope.launch {
            val path = sftpChildPath(_state.value.currentPath, name)
            try {
                active.mkdir(path)
                _state.update {
                    it.copy(
                        busy = false,
                        feedback = SftpFeedback("Klasor olusturuldu: $name", false),
                    )
                }
                loadEntries(_state.value.currentPath)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                _state.update {
                    it.copy(
                        busy = false,
                        feedback = SftpFeedback(
                            error.toSshMessage("Klasor olusturulamadi."),
                            true,
                        ),
                    )
                }
            }
        }
    }

    fun delete(entry: SftpEntry) {
        val active = handle ?: return
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, feedback = null) }
        viewModelScope.launch {
            try {
                active.remove(entry.path, entry.isDirectory)
                _state.update {
                    it.copy(
                        busy = false,
                        feedback = SftpFeedback("Silindi: ${entry.name}", false),
                    )
                }
                loadEntries(_state.value.currentPath)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                _state.update {
                    it.copy(
                        busy = false,
                        feedback = SftpFeedback(
                            error.toSshMessage("Silinemedi."),
                            true,
                        ),
                    )
                }
            }
        }
    }

    fun disconnect() {
        generation++
        connecting = false
        connectJob?.cancel()
        connectJob = null
        closeHandle()
        _state.update {
            if (it.status == SftpStatus.Loading) it else it.copy(status = SftpStatus.Closed, listing = false)
        }
    }

    override fun onCleared() {
        generation++
        connectJob?.cancel()
        connectJob = null
        closeHandle()
    }

    private fun connect(device: Device) {
        if (connecting) return
        connecting = true
        val token = ++generation
        connectJob?.cancel()
        connectJob = null
        closeHandle()
        _state.update {
            it.copy(
                status = SftpStatus.Connecting,
                error = null,
                feedback = null,
            )
        }
        connectJob = viewModelScope.launch {
            var localHandle: SshConnectionHandle? = null
            try {
                if (device.kind != DeviceKind.SSH) {
                    _state.update {
                        it.copy(
                            status = SftpStatus.Error,
                            error = "Bu cihaz SSH hedefi degil.",
                        )
                    }
                    return@launch
                }
                val created = sshService.connect(device)
                localHandle = created
                handle = created
                _state.update { it.copy(status = SftpStatus.Connected, error = null) }
                loadEntries(".")
            } catch (error: CancellationException) {
                runCatching { localHandle?.close() }
                if (token == generation && handle === localHandle) {
                    handle = null
                }
                throw error
            } catch (error: Throwable) {
                if (token == generation) {
                    closeHandle()
                    _state.update {
                        it.copy(
                            status = SftpStatus.Error,
                            error = error.toSshMessage("SFTP baglantisi kurulamadi."),
                        )
                    }
                } else {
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

    private suspend fun loadEntries(path: String) {
        val active = handle ?: return
        _state.update { it.copy(listing = true) }
        try {
            val entries = active.list(path)
            _state.update {
                it.copy(
                    currentPath = path,
                    entries = entries.toImmutableList(),
                    listing = false,
                    error = null,
                )
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            _state.update {
                it.copy(
                    listing = false,
                    error = error.toSshMessage("Klasor listelenemedi."),
                )
            }
        }
    }

    private fun closeHandle() {
        val active = handle
        handle = null
        runCatching { active?.close() }
    }
}
