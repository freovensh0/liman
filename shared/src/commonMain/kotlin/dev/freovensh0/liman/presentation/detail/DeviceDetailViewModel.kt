package dev.freovensh0.liman.presentation.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.freovensh0.liman.companion.ActionOutcome
import dev.freovensh0.liman.companion.CompanionController
import dev.freovensh0.liman.core.model.Device
import dev.freovensh0.liman.core.model.PickedFile
import dev.freovensh0.liman.core.model.TransferDirection
import dev.freovensh0.liman.core.model.TransferKind
import dev.freovensh0.liman.core.model.TransferRecord
import dev.freovensh0.liman.data.repository.DeviceRepository
import dev.freovensh0.liman.data.repository.TransferRepository
import dev.freovensh0.liman.presentation.common.normalizeHttpUrl
import dev.freovensh0.liman.presentation.common.nowEpochMs
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

data class ActionFeedback(
    val message: String,
    val isError: Boolean,
)

data class FileTransferUi(
    val name: String,
    val sentBytes: Long = 0L,
    val totalBytes: Long? = null,
    val status: FileTransferStatus = FileTransferStatus.Active,
    val error: String? = null,
) {
    enum class FileTransferStatus { Active, Done, Failed }

    val fraction: Float?
        get() = totalBytes?.takeIf { it > 0L }?.let { total ->
            (sentBytes.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f)
        }

    val percent: Int?
        get() = fraction?.let { (it * 100f).roundToInt() }
}

data class DeviceDetailUiState(
    val device: Device? = null,
    val loading: Boolean = true,
    val transfers: ImmutableList<TransferRecord> = persistentListOf(),
    val opencodeDraft: String = "",
    val opencodeDraftReady: Boolean = false,
    val refreshing: Boolean = false,
    val clipboardBusy: Boolean = false,
    val urlSaving: Boolean = false,
    val filesBusy: Boolean = false,
    val fileProgress: ImmutableList<FileTransferUi> = persistentListOf(),
    val deleting: Boolean = false,
    val deleted: Boolean = false,
    val headerFeedback: ActionFeedback? = null,
    val clipboardFeedback: ActionFeedback? = null,
    val urlFeedback: ActionFeedback? = null,
    val filesFeedback: ActionFeedback? = null,
)

class DeviceDetailViewModel(
    private val deviceId: String,
    private val deviceRepository: DeviceRepository,
    transferRepository: TransferRepository,
    private val companionController: CompanionController,
) : ViewModel() {
    private val _state = MutableStateFlow(DeviceDetailUiState())
    val state: StateFlow<DeviceDetailUiState> = _state.asStateFlow()
    private var failedFiles: List<PickedFile> = emptyList()

    init {
        viewModelScope.launch {
            deviceRepository.observeDevice(deviceId).collect { device ->
                _state.update { current ->
                    val initializeDraft = !current.opencodeDraftReady && device != null
                    current.copy(
                        device = device,
                        loading = false,
                        opencodeDraft = if (initializeDraft) device.opencodeUrl.orEmpty() else current.opencodeDraft,
                        opencodeDraftReady = current.opencodeDraftReady || initializeDraft,
                    )
                }
            }
        }
        viewModelScope.launch {
            transferRepository.observeForDevice(deviceId).collect { transfers ->
                _state.update { it.copy(transfers = transfers.toImmutableList()) }
            }
        }
    }

    fun refresh() {
        val device = _state.value.device ?: return
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = true, headerFeedback = null) }
        viewModelScope.launch {
            val outcome = runAction("Cihaz bilgisi yenilenemedi.") {
                companionController.refreshDevice(device)
            }
            _state.update {
                it.copy(
                    refreshing = false,
                    headerFeedback = outcome.toFeedback("Cihaz bilgisi guncellendi."),
                )
            }
        }
    }

    fun sendClipboard() {
        runClipboard("Pano gonderildi.") { device -> companionController.sendClipboard(device) }
    }

    fun pullClipboard() {
        runClipboard("Pano alindi.") { device -> companionController.pullClipboard(device) }
    }

    private fun runClipboard(successDefault: String, action: suspend (Device) -> ActionOutcome) {
        val device = _state.value.device ?: return
        if (_state.value.clipboardBusy) return
        _state.update { it.copy(clipboardBusy = true, clipboardFeedback = null) }
        viewModelScope.launch {
            val outcome = runAction(successDefault) { action(device) }
            _state.update {
                it.copy(
                    clipboardBusy = false,
                    clipboardFeedback = outcome.toFeedback(successDefault),
                )
            }
        }
    }

    fun sendFiles(files: List<PickedFile>) {
        if (files.isEmpty()) return
        val device = _state.value.device ?: return
        if (_state.value.filesBusy) return
        val initial = files.map { FileTransferUi(name = it.name, totalBytes = it.sizeBytes) }.toImmutableList()
        _state.update { it.copy(filesBusy = true, fileProgress = initial, filesFeedback = null) }
        viewModelScope.launch {
            var failedCount = 0
            var lastFailure: String? = null
            val failedIndices = mutableSetOf<Int>()
            files.forEachIndexed { index, file ->
                val outcome = runAction("Dosya gonderilemedi.") {
                    companionController.sendFile(device, file) { sentBytes, totalBytes ->
                        _state.update { current ->
                            current.copy(
                                fileProgress = current.fileProgress.mapIndexed { itemIndex, item ->
                                    if (itemIndex == index) {
                                        item.copy(
                                            sentBytes = sentBytes,
                                            totalBytes = totalBytes ?: item.totalBytes,
                                        )
                                    } else {
                                        item
                                    }
                                }.toImmutableList(),
                            )
                        }
                    }
                }
                when (outcome) {
                    is ActionOutcome.Success -> _state.update { current ->
                        current.copy(
                            fileProgress = current.fileProgress.mapIndexed { itemIndex, item ->
                                if (itemIndex == index) {
                                    val total = item.totalBytes
                                    item.copy(
                                        sentBytes = if (total != null) total else item.sentBytes,
                                        status = FileTransferUi.FileTransferStatus.Done,
                                    )
                                } else {
                                    item
                                }
                            }.toImmutableList(),
                        )
                    }
                    is ActionOutcome.Failure -> {
                        failedCount++
                        failedIndices.add(index)
                        val reason = outcome.reason.ifBlank { "Dosya gonderilemedi." }
                        lastFailure = reason
                        _state.update { current ->
                            current.copy(
                                fileProgress = current.fileProgress.mapIndexed { itemIndex, item ->
                                    if (itemIndex == index) {
                                        item.copy(
                                            status = FileTransferUi.FileTransferStatus.Failed,
                                            error = reason,
                                        )
                                    } else {
                                        item
                                    }
                                }.toImmutableList(),
                            )
                        }
                    }
                }
            }
            failedFiles = files.filterIndexed { index, _ -> index in failedIndices }
            val feedback = if (failedCount == 0) {
                ActionFeedback("${files.size} dosya gonderildi.", false)
            } else {
                val suffix = lastFailure?.let { " $it" }.orEmpty()
                ActionFeedback("$failedCount dosya gonderilemedi.$suffix", true)
            }
            _state.update { it.copy(filesBusy = false, filesFeedback = feedback) }
        }
    }

    fun retryFailedFiles() {
        val retryFiles = failedFiles
        if (retryFiles.isEmpty() || _state.value.filesBusy) return
        sendFiles(retryFiles)
    }

    fun retryTransfer(record: TransferRecord) {
        val device = _state.value.device ?: return
        when {
            record.kind != TransferKind.FILE -> {
                if (record.direction == TransferDirection.SENT) {
                    sendClipboard()
                } else {
                    pullClipboard()
                }
            }
            record.direction == TransferDirection.SENT -> {
                val match = failedFiles.firstOrNull { it.name == record.displayName }
                if (match != null) {
                    sendFiles(listOf(match))
                } else {
                    _state.update {
                        it.copy(
                            filesFeedback = ActionFeedback(
                                "Dosyanin kaynagi yok. Dosyayi yeniden secin.",
                                true,
                            ),
                        )
                    }
                }
            }
            else -> _state.update {
                it.copy(
                    headerFeedback = ActionFeedback(
                        "Karsi cihazdan gelen dosya otomatik yeniden denenemez.",
                        true,
                    ),
                )
            }
        }
    }

    fun updateOpencodeDraft(value: String) {
        _state.update { it.copy(opencodeDraft = value, urlFeedback = null) }
    }

    fun saveOpencodeUrl() {
        val device = _state.value.device ?: return
        if (_state.value.urlSaving) return
        val trimmed = _state.value.opencodeDraft.trim()
        val normalized = if (trimmed.isEmpty()) null else normalizeHttpUrl(trimmed)
        _state.update { it.copy(urlSaving = true, urlFeedback = null) }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    deviceRepository.save(device.copy(opencodeUrl = normalized, updatedAt = nowEpochMs()))
                }
                _state.update {
                    it.copy(
                        urlSaving = false,
                        opencodeDraft = normalized.orEmpty(),
                        urlFeedback = ActionFeedback(
                            message = if (normalized == null) {
                                "OpenCode adresi temizlendi."
                            } else {
                                "OpenCode adresi kaydedildi."
                            },
                            isError = false,
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _state.update {
                    it.copy(
                        urlSaving = false,
                        urlFeedback = ActionFeedback(
                            message = e.message?.takeIf { message -> message.isNotBlank() }
                                ?: "Adres kaydedilemedi.",
                            isError = true,
                        ),
                    )
                }
            }
        }
    }

    fun deleteDevice() {
        if (_state.value.deleting) return
        _state.update { it.copy(deleting = true, headerFeedback = null) }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { deviceRepository.delete(deviceId, nowEpochMs()) }
                _state.update { it.copy(deleting = false, deleted = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _state.update {
                    it.copy(
                        deleting = false,
                        headerFeedback = ActionFeedback(
                            message = e.message?.takeIf { message -> message.isNotBlank() }
                                ?: "Cihaz silinemedi.",
                            isError = true,
                        ),
                    )
                }
            }
        }
    }

    private suspend fun runAction(defaultMessage: String, block: suspend () -> ActionOutcome): ActionOutcome =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            ActionOutcome.Failure(e.message?.takeIf { it.isNotBlank() } ?: defaultMessage)
        }

    private fun ActionOutcome.toFeedback(successDefault: String): ActionFeedback = when (this) {
        is ActionOutcome.Success -> ActionFeedback(message.ifBlank { successDefault }, false)
        is ActionOutcome.Failure -> ActionFeedback(reason.ifBlank { successDefault }, true)
    }
}
