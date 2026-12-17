package dev.freovensh0.liman.companion

import dev.freovensh0.liman.core.model.ClipboardAccess
import dev.freovensh0.liman.core.model.ClipboardContent
import dev.freovensh0.liman.core.model.Device
import dev.freovensh0.liman.core.model.DeviceKind
import dev.freovensh0.liman.core.model.FileStore
import dev.freovensh0.liman.core.model.PickedFile
import dev.freovensh0.liman.core.model.PlatformInfo
import dev.freovensh0.liman.core.model.TransferDirection
import dev.freovensh0.liman.core.model.TransferKind
import dev.freovensh0.liman.core.model.TransferRecord
import dev.freovensh0.liman.core.model.TransferStatus
import dev.freovensh0.liman.data.repository.DeviceRepository
import dev.freovensh0.liman.data.repository.SettingsRepository
import dev.freovensh0.liman.data.repository.TransferRepository
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class CompanionControllerImpl(
    private val deviceRepository: DeviceRepository,
    private val transferRepository: TransferRepository,
    private val settingsRepository: SettingsRepository,
    private val clipboardAccess: ClipboardAccess,
    private val fileStore: FileStore,
    private val platformInfo: PlatformInfo,
    private val client: CompanionClient = CompanionClient(),
) : CompanionController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val deviceIdMutex = Mutex()
    @Volatile
    private var cachedDeviceId: String? = null
    private val pairingLock = Any()
    private var activePairing: ActivePairing? = null
    private val serverMutex = Mutex()
    private var server: CompanionServer? = null

    private val _serverStatus = MutableStateFlow<CompanionServerStatus>(CompanionServerStatus.Stopped)
    override val serverStatus: StateFlow<CompanionServerStatus> = _serverStatus

    private val _pairingSession = MutableStateFlow<PairingSessionInfo?>(null)
    override val pairingSession: StateFlow<PairingSessionInfo?> = _pairingSession

    override suspend fun start() {
        serverMutex.withLock {
            if (_serverStatus.value is CompanionServerStatus.Running) return
            _serverStatus.value = CompanionServerStatus.Starting
            try {
                ensureDeviceId()
                val created = CompanionServer(
                    port = platformInfo.serverPort,
                    deviceInfo = { ownDeviceInfo() },
                    deviceRepository = deviceRepository,
                    transferRepository = transferRepository,
                    clipboardAccess = clipboardAccess,
                    fileStore = fileStore,
                    handlePairClaim = { request, remoteHost -> handlePairClaim(request, remoteHost) },
                )
                created.start()
                server = created
                _serverStatus.value = CompanionServerStatus.Running(platformInfo.serverPort)
            } catch (cancellation: CancellationException) {
                if (!currentCoroutineContext().isActive) {
                    _serverStatus.value = CompanionServerStatus.Failed("Sunucu baslatilamadi")
                    throw cancellation
                }
                runCatching { server?.stop() }
                server = null
                _serverStatus.value = CompanionServerStatus.Failed(
                    cancellation.cause?.message?.takeIf { it.isNotBlank() } ?: "Sunucu baslatilamadi",
                )
            } catch (error: Throwable) {
                runCatching { server?.stop() }
                server = null
                _serverStatus.value = CompanionServerStatus.Failed(
                    error.message?.takeIf { it.isNotBlank() } ?: "Sunucu baslatilamadi",
                )
            }
        }
    }

    override suspend fun stop() {
        serverMutex.withLock {
            val current = server
            server = null
            withContext(Dispatchers.IO) {
                runCatching { current?.stop() }
            }
            _serverStatus.value = CompanionServerStatus.Stopped
        }
    }

    override suspend fun identity(): CompanionIdentity = withContext(Dispatchers.IO) {
        CompanionIdentity(
            deviceId = ensureDeviceId(),
            name = platformInfo.deviceName,
            platform = platformInfo.kind,
            serverPort = platformInfo.serverPort,
            addresses = platformInfo.localAddresses,
        )
    }

    override fun beginPairing() {
        val deviceId = cachedDeviceId ?: takeOrCreateDeviceIdForPairing()
        val now = currentTimeMs()
        val expiresAt = now + PAIRING_CODE_TTL_MS
        val code = generatePairingCode()
        val hosts = platformInfo.localAddresses.toList()
        val host = hosts.firstOrNull() ?: "127.0.0.1"
        val port = platformInfo.serverPort
        val payload = QrPairPayload(
            host = host,
            port = port,
            code = code,
            deviceId = deviceId,
            name = platformInfo.deviceName,
        )
        val info = PairingSessionInfo(
            code = code,
            qrText = payload.toUri(),
            expiresAtEpochMs = expiresAt,
            hosts = hosts,
            port = port,
        )
        synchronized(pairingLock) {
            activePairing = ActivePairing(code = code, expiresAtEpochMs = expiresAt)
            _pairingSession.value = info
        }
    }

    override fun cancelPairing() {
        synchronized(pairingLock) {
            activePairing = null
            _pairingSession.value = null
        }
    }

    override suspend fun claimPairing(host: String, port: Int, code: String): PairingOutcome {
        val normalizedHost = normalizeHost(host)
        if (normalizedHost.isBlank() || port !in 1..65535) {
            return PairingOutcome.Failure("Cihaz adresi gecersiz")
        }
        val trimmedCode = code.trim()
        if (trimmedCode.isEmpty()) {
            return PairingOutcome.Failure("Kod gecersiz veya suresi dolmus")
        }
        return withContext(Dispatchers.IO) {
            val sharedToken = UUID.randomUUID().toString()
            val request = PairClaimRequest(
                code = trimmedCode,
                claimant = ownDeviceInfo(),
                callbackPort = platformInfo.serverPort,
                token = sharedToken,
            )
            val response = try {
                client.claim(normalizedHost, port, request)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: CompanionHttpException) {
                return@withContext PairingOutcome.Failure(
                    when (error.statusCode) {
                        401, 403 -> "Kod gecersiz veya suresi dolmus"
                        else -> "Eslestirme basarisiz"
                    },
                )
            } catch (_: Throwable) {
                return@withContext PairingOutcome.Failure("Cihaza ulasilamadi")
            }
            val now = currentTimeMs()
            val existing = deviceRepository.getDevice(response.host.deviceId)
            val device = Device(
                id = response.host.deviceId,
                name = response.host.name.ifBlank { response.host.deviceId },
                kind = DeviceKind.COMPANION,
                platform = parsePlatformKind(response.host.platform),
                host = normalizedHost,
                port = port,
                token = response.token,
                opencodeUrl = existing?.opencodeUrl,
                sshUser = existing?.sshUser,
                sshPort = existing?.sshPort,
                lastSeenAt = existing?.lastSeenAt,
                createdAt = now,
                updatedAt = now,
            )
            deviceRepository.save(device)
            PairingOutcome.Success(device)
        }
    }

    override suspend fun refreshDevice(device: Device): ActionOutcome {
        if (device.kind != DeviceKind.COMPANION) {
            return ActionOutcome.Failure("Bu cihaz turu desteklenmiyor")
        }
        return withContext(Dispatchers.IO) {
            try {
                val info = client.fetchInfo(device.host, device.port)
                val now = currentTimeMs()
                val updated = device.copy(
                    name = info.name.ifBlank { device.name },
                    platform = parsePlatformKind(info.platform),
                    lastSeenAt = now,
                    updatedAt = now,
                )
                deviceRepository.save(updated)
                ActionOutcome.Success("Cevrimici")
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                ActionOutcome.Failure("Cihaz ulasilamiyor")
            }
        }
    }

    override suspend fun sendClipboard(device: Device): ActionOutcome {
        if (device.kind != DeviceKind.COMPANION) {
            return ActionOutcome.Failure("Bu cihaz turu desteklenmiyor")
        }
        return withContext(Dispatchers.IO) {
            val content = try {
                clipboardAccess.read()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                return@withContext ActionOutcome.Failure("Yerel pano okunamadi")
            } ?: return@withContext ActionOutcome.Failure("Yerel pano bos")
            val kind = content.transferKind()
            val byteCount = content.byteSize()
            val displayName = content.transferDisplayName()
            try {
                client.postClipboard(device, content.toClipboardDto(), ensureDeviceId())
                saveTransfer(
                    deviceId = device.id,
                    direction = TransferDirection.SENT,
                    kind = kind,
                    displayName = displayName,
                    byteCount = byteCount,
                    status = TransferStatus.COMPLETED,
                )
                ActionOutcome.Success("Pano gonderildi")
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                runCatching {
                    saveTransfer(
                        deviceId = device.id,
                        direction = TransferDirection.SENT,
                        kind = kind,
                        displayName = displayName,
                        byteCount = byteCount,
                        status = TransferStatus.FAILED,
                    )
                }
                ActionOutcome.Failure("Pano gonderilemedi")
            }
        }
    }

    override suspend fun sendSharedText(device: Device, text: String): ActionOutcome {
        if (device.kind != DeviceKind.COMPANION) {
            return ActionOutcome.Failure("Bu cihaz turu desteklenmiyor")
        }
        val content = ClipboardContent.Text(text)
        return withContext(Dispatchers.IO) {
            try {
                client.postClipboard(device, content.toClipboardDto(), ensureDeviceId())
                saveTransfer(
                    deviceId = device.id,
                    direction = TransferDirection.SENT,
                    kind = TransferKind.CLIPBOARD_TEXT,
                    displayName = content.transferDisplayName(),
                    byteCount = content.byteSize(),
                    status = TransferStatus.COMPLETED,
                )
                ActionOutcome.Success("Metin gonderildi")
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                runCatching {
                    saveTransfer(
                        deviceId = device.id,
                        direction = TransferDirection.SENT,
                        kind = TransferKind.CLIPBOARD_TEXT,
                        displayName = content.transferDisplayName(),
                        byteCount = content.byteSize(),
                        status = TransferStatus.FAILED,
                    )
                }
                ActionOutcome.Failure("Metin gonderilemedi")
            }
        }
    }

    override suspend fun executeShell(device: Device, sessionId: String?, command: String): ShellOutcome {
        if (device.kind != DeviceKind.COMPANION) {
            return ShellOutcome.Failure("Bu cihaz turu desteklenmiyor")
        }
        if (command.isBlank()) {
            return ShellOutcome.Success(ShellExecutionResult(sessionId.orEmpty(), "", 0, ""))
        }
        return withContext(Dispatchers.IO) {
            try {
                val response = client.executeShell(
                    device = device,
                    request = ShellRequestDto(sessionId = sessionId, command = command),
                    callerDeviceId = ensureDeviceId(),
                )
                ShellOutcome.Success(
                    ShellExecutionResult(
                        sessionId = response.sessionId,
                        output = response.output,
                        exitCode = response.exitCode,
                        cwd = response.cwd,
                    ),
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Throwable) {
                ShellOutcome.Failure(error.message?.takeIf { it.isNotBlank() } ?: "Komut calistirilamadi")
            }
        }
    }

    override suspend fun pullClipboard(device: Device): ActionOutcome {
        if (device.kind != DeviceKind.COMPANION) {
            return ActionOutcome.Failure("Bu cihaz turu desteklenmiyor")
        }
        return withContext(Dispatchers.IO) {
            val payload = try {
                client.getClipboard(device, ensureDeviceId())
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                return@withContext ActionOutcome.Failure("Pano alinamadi")
            } ?: return@withContext ActionOutcome.Failure("Uzak pano bos")
            val content = payload.toClipboardContent()
                ?: return@withContext ActionOutcome.Failure("Uzak pano okunamadi")
            val kind = content.transferKind()
            val byteCount = content.byteSize()
            val displayName = content.transferDisplayName()
            try {
                clipboardAccess.write(content)
                saveTransfer(
                    deviceId = device.id,
                    direction = TransferDirection.RECEIVED,
                    kind = kind,
                    displayName = displayName,
                    byteCount = byteCount,
                    status = TransferStatus.COMPLETED,
                )
                ActionOutcome.Success("Pano alindi")
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                runCatching {
                    saveTransfer(
                        deviceId = device.id,
                        direction = TransferDirection.RECEIVED,
                        kind = kind,
                        displayName = displayName,
                        byteCount = byteCount,
                        status = TransferStatus.FAILED,
                    )
                }
                ActionOutcome.Failure("Pano alinamadi")
            }
        }
    }

    override suspend fun sendFile(
        device: Device,
        file: PickedFile,
        onProgress: (sentBytes: Long, totalBytes: Long?) -> Unit,
    ): ActionOutcome {
        if (device.kind != DeviceKind.COMPANION) {
            return ActionOutcome.Failure("Bu cihaz turu desteklenmiyor")
        }
        return withContext(Dispatchers.IO) {
            var lastError: Throwable? = null
            for (attempt in 0..1) {
                try {
                    if (attempt > 0) onProgress(0L, file.sizeBytes)
                    val response = client.uploadFile(device, file, onProgress, ensureDeviceId())
                    saveTransfer(
                        deviceId = device.id,
                        direction = TransferDirection.SENT,
                        kind = TransferKind.FILE,
                        displayName = response.savedName,
                        byteCount = response.bytes,
                        status = TransferStatus.COMPLETED,
                    )
                    return@withContext ActionOutcome.Success("Dosya gonderildi: ${file.name}")
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (error: Throwable) {
                    lastError = error
                    val retryable = (error as? CompanionHttpException)?.statusCode
                        ?.let { code -> code >= 500 || code == 408 || code == 429 } ?: true
                    if (!retryable) break
                }
            }
            runCatching {
                saveTransfer(
                    deviceId = device.id,
                    direction = TransferDirection.SENT,
                    kind = TransferKind.FILE,
                    displayName = file.name,
                    byteCount = file.sizeBytes ?: 0L,
                    status = TransferStatus.FAILED,
                )
            }
            ActionOutcome.Failure(
                lastError?.message?.takeIf { it.isNotBlank() }?.let { "Dosya gonderilemedi: $it" }
                    ?: "Dosya gonderilemedi",
            )
        }
    }

    internal suspend fun handlePairClaim(request: PairClaimRequest, remoteHost: String): PairClaimResponse? {
        val now = currentTimeMs()
        val accepted = synchronized(pairingLock) {
            val active = activePairing
            when {
                active == null -> false
                now > active.expiresAtEpochMs -> {
                    activePairing = null
                    _pairingSession.value = null
                    false
                }
                active.code != request.code -> false
                else -> {
                    activePairing = null
                    _pairingSession.value = null
                    true
                }
            }
        }
        if (!accepted) return null
        val own = ownDeviceInfo()
        withContext(Dispatchers.IO) {
            val existing = deviceRepository.getDevice(request.claimant.deviceId)
            deviceRepository.save(
                Device(
                    id = request.claimant.deviceId,
                    name = request.claimant.name.ifBlank { request.claimant.deviceId },
                    kind = DeviceKind.COMPANION,
                    platform = parsePlatformKind(request.claimant.platform),
                    host = normalizeHost(remoteHost).ifBlank { remoteHost },
                    port = request.callbackPort,
                    token = request.token,
                    opencodeUrl = existing?.opencodeUrl,
                    sshUser = existing?.sshUser,
                    sshPort = existing?.sshPort,
                    lastSeenAt = existing?.lastSeenAt,
                    createdAt = now,
                    updatedAt = now,
                ),
            )
        }
        return PairClaimResponse(host = own, token = request.token)
    }

    fun close() {
        scope.cancel()
        client.close()
    }

    private suspend fun ownDeviceInfo(): DeviceInfoDto = DeviceInfoDto(
        deviceId = ensureDeviceId(),
        name = platformInfo.deviceName,
        platform = platformInfo.kind.name,
        appVersion = COMPANION_APP_VERSION,
    )

    private suspend fun ensureDeviceId(): String {
        cachedDeviceId?.let { return it }
        return deviceIdMutex.withLock {
            cachedDeviceId?.let { return@withLock it }
            val stored = withContext(Dispatchers.IO) { settingsRepository.get(DEVICE_ID_SETTING_KEY) }
            val id = stored?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString().also { generated ->
                withContext(Dispatchers.IO) { settingsRepository.put(DEVICE_ID_SETTING_KEY, generated) }
            }
            cachedDeviceId = id
            id
        }
    }

    private fun takeOrCreateDeviceIdForPairing(): String {
        cachedDeviceId?.let { return it }
        val generated = UUID.randomUUID().toString()
        cachedDeviceId = generated
        scope.launch {
            deviceIdMutex.withLock {
                val stored = runCatching { settingsRepository.get(DEVICE_ID_SETTING_KEY) }.getOrNull()
                if (stored.isNullOrBlank()) {
                    runCatching { settingsRepository.put(DEVICE_ID_SETTING_KEY, generated) }
                } else if (stored != generated) {
                    cachedDeviceId = stored
                }
            }
        }
        return generated
    }

    private suspend fun saveTransfer(
        deviceId: String,
        direction: TransferDirection,
        kind: TransferKind,
        displayName: String,
        byteCount: Long,
        status: TransferStatus,
    ) {
        val now = currentTimeMs()
        transferRepository.save(
            TransferRecord(
                id = UUID.randomUUID().toString(),
                deviceId = deviceId,
                direction = direction,
                kind = kind,
                displayName = displayName,
                byteCount = byteCount,
                status = status,
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    private data class ActivePairing(
        val code: String,
        val expiresAtEpochMs: Long,
    )
}
