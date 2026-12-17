package dev.freovensh0.liman.companion

import dev.freovensh0.liman.core.model.Device
import dev.freovensh0.liman.core.model.PickedFile
import dev.freovensh0.liman.core.model.PlatformKind
import kotlinx.coroutines.flow.StateFlow

data class CompanionIdentity(
    val deviceId: String,
    val name: String,
    val platform: PlatformKind,
    val serverPort: Int,
    val addresses: List<String>,
)

data class PairingSessionInfo(
    val code: String,
    val qrText: String,
    val expiresAtEpochMs: Long,
    val hosts: List<String>,
    val port: Int,
)

sealed interface CompanionServerStatus {
    data object Stopped : CompanionServerStatus
    data object Starting : CompanionServerStatus
    data class Running(val port: Int) : CompanionServerStatus
    data class Failed(val reason: String) : CompanionServerStatus
}

sealed interface PairingOutcome {
    data class Success(val device: Device) : PairingOutcome
    data class Failure(val reason: String) : PairingOutcome
}

sealed interface ActionOutcome {
    data class Success(val message: String = "") : ActionOutcome
    data class Failure(val reason: String) : ActionOutcome
}

data class ShellExecutionResult(
    val sessionId: String,
    val output: String,
    val exitCode: Int,
    val cwd: String,
)

sealed interface ShellOutcome {
    data class Success(val execution: ShellExecutionResult) : ShellOutcome
    data class Failure(val reason: String) : ShellOutcome
}

interface CompanionController {
    val serverStatus: StateFlow<CompanionServerStatus>
    val pairingSession: StateFlow<PairingSessionInfo?>

    suspend fun start()

    suspend fun stop()

    suspend fun identity(): CompanionIdentity

    fun beginPairing()

    fun cancelPairing()

    suspend fun claimPairing(host: String, port: Int, code: String): PairingOutcome

    suspend fun refreshDevice(device: Device): ActionOutcome

    suspend fun sendClipboard(device: Device): ActionOutcome

    suspend fun sendSharedText(device: Device, text: String): ActionOutcome

    suspend fun pullClipboard(device: Device): ActionOutcome

    suspend fun executeShell(device: Device, sessionId: String?, command: String): ShellOutcome

    suspend fun sendFile(
        device: Device,
        file: PickedFile,
        onProgress: (sentBytes: Long, totalBytes: Long?) -> Unit,
    ): ActionOutcome
}
