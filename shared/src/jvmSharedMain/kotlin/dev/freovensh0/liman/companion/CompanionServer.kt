package dev.freovensh0.liman.companion

import dev.freovensh0.liman.core.model.ClipboardAccess
import dev.freovensh0.liman.core.model.Device
import dev.freovensh0.liman.core.model.DeviceKind
import dev.freovensh0.liman.core.model.FileStore
import dev.freovensh0.liman.core.model.TransferDirection
import dev.freovensh0.liman.core.model.TransferKind
import dev.freovensh0.liman.core.model.TransferRecord
import dev.freovensh0.liman.core.model.TransferStatus
import dev.freovensh0.liman.data.repository.DeviceRepository
import dev.freovensh0.liman.data.repository.TransferRepository
import dev.freovensh0.liman.platform.showLocalNotification
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.cio.CIOApplicationEngine
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.origin
import io.ktor.server.request.receive
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.respond
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import io.ktor.utils.io.readAvailable
import java.io.IOException
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
internal data class CompanionErrorResponse(val error: String)

internal class CompanionServer(
    private val port: Int,
    private val deviceInfo: suspend () -> DeviceInfoDto,
    private val deviceRepository: DeviceRepository,
    private val transferRepository: TransferRepository,
    private val clipboardAccess: ClipboardAccess,
    private val fileStore: FileStore,
    private val handlePairClaim: suspend (PairClaimRequest, String) -> PairClaimResponse?,
) {
    private var server: EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration>? = null
    private val shells = CompanionShells()

    suspend fun start() {
        ensurePortAvailable()
        val embedded = embeddedServer(CIO, port = port, host = BIND_HOST) {
            configureApplication()
        }
        try {
            embedded.startSuspend(wait = false)
            embedded.engine.resolvedConnectors()
        } catch (error: Throwable) {
            runCatching { embedded.stop(0, 0) }
            throw error
        }
        server = embedded
    }

    suspend fun stop() {
        val current = server
        server = null
        current?.stopSuspend(STOP_GRACE_MS, STOP_TIMEOUT_MS)
    }

    private fun ensurePortAvailable() {
        try {
            ServerSocket().use { socket ->
                socket.reuseAddress = false
                socket.bind(InetSocketAddress(BIND_HOST, port))
            }
        } catch (error: IOException) {
            throw IllegalStateException("Port $port kullanilamiyor", error)
        }
    }

    private fun Application.configureApplication() {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
        routing {
            route("/api/v1") {
                get("/info") {
                    call.respond(deviceInfo())
                }
                get("/clipboard") {
                    call.requireDevice() ?: return@get
                    val content = withContext(Dispatchers.IO) { clipboardAccess.read() }
                    when (content) {
                        null -> call.respond(HttpStatusCode.NoContent)
                        else -> call.respond(content.toClipboardDto())
                    }
                }
                post("/clipboard") {
                    call.requireDevice() ?: return@post
                    val payload = try {
                        call.receive<ClipboardPayloadDto>()
                    } catch (cancellation: CancellationException) {
                        throw cancellation
                    } catch (_: Throwable) {
                        call.respond(HttpStatusCode.BadRequest, CompanionErrorResponse("Gecersiz pano verisi"))
                        return@post
                    }
                    val content = payload.toClipboardContent()
                    if (content == null) {
                        call.respond(HttpStatusCode.BadRequest, CompanionErrorResponse("Gecersiz pano verisi"))
                        return@post
                    }
                    withContext(Dispatchers.IO) { clipboardAccess.write(content) }
                    runCatching { showLocalNotification("Liman", "Yeni pano alindi") }
                    call.respond(HttpStatusCode.NoContent)
                }
                post("/files") {
                    val device = call.requireDevice() ?: return@post
                    handleFileUpload(call, device)
                }
                post("/shell") {
                    val device = call.requireDevice() ?: return@post
                    val request = try {
                        call.receive<ShellRequestDto>()
                    } catch (cancellation: CancellationException) {
                        throw cancellation
                    } catch (_: Throwable) {
                        call.respond(HttpStatusCode.BadRequest, CompanionErrorResponse("Gecersiz komut istegi"))
                        return@post
                    }
                    val response = runCatching {
                        shells.execute(device.id, request.sessionId, request.command)
                    }.getOrElse { error ->
                        call.respond(
                            HttpStatusCode.InternalServerError,
                            CompanionErrorResponse(error.message ?: "Komut calistirilamadi"),
                        )
                        return@post
                    }
                    call.respond(response)
                }
                post("/pair/claim") {
                    val request = try {
                        call.receive<PairClaimRequest>()
                    } catch (cancellation: CancellationException) {
                        throw cancellation
                    } catch (_: Throwable) {
                        call.respond(HttpStatusCode.BadRequest, CompanionErrorResponse("Gecersiz eslestirme istegi"))
                        return@post
                    }
                    val response = handlePairClaim(request, call.request.origin.remoteHost)
                    if (response == null) {
                        call.respond(HttpStatusCode.Forbidden, CompanionErrorResponse("Kod gecersiz veya suresi dolmus"))
                    } else {
                        call.respond(response)
                    }
                }
            }
        }
    }

    private suspend fun handleFileUpload(call: ApplicationCall, device: Device) {
        val headerName = call.request.headers[HEADER_FILE_NAME]
        val rawName = if (headerName != null) percentDecode(headerName) else call.request.queryParameters["name"]
        val fileName = sanitizeFileName(rawName)
        var written = 0L
        var savedName = fileName
        try {
            val input = call.receiveChannel()
            val saved = withContext(Dispatchers.IO) {
                val writer = fileStore.createIncoming(fileName)
                try {
                    val buffer = ByteArray(FILE_BUFFER_SIZE)
                    var total = 0L
                    while (true) {
                        val read = input.readAvailable(buffer, 0, buffer.size)
                        if (read < 0) break
                        if (read == 0) continue
                        writer.write(buffer.copyOf(read))
                        total += read
                    }
                    writer.close() to total
                } catch (error: Throwable) {
                    runCatching { writer.close() }
                    throw error
                }
            }
            savedName = saved.first
            written = saved.second
            saveTransferRecord(
                deviceId = device.id,
                direction = TransferDirection.RECEIVED,
                kind = TransferKind.FILE,
                displayName = savedName,
                byteCount = written,
                status = TransferStatus.COMPLETED,
            )
            runCatching { showLocalNotification("Liman", "Dosya alindi: $savedName") }
            call.respond(FileSendResponse(savedName = savedName, bytes = written))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Throwable) {
            runCatching {
                saveTransferRecord(
                    deviceId = device.id,
                    direction = TransferDirection.RECEIVED,
                    kind = TransferKind.FILE,
                    displayName = savedName,
                    byteCount = written,
                    status = TransferStatus.FAILED,
                )
            }
            call.respond(HttpStatusCode.InternalServerError, CompanionErrorResponse("Dosya kaydedilemedi"))
        }
    }

    private suspend fun saveTransferRecord(
        deviceId: String,
        direction: TransferDirection,
        kind: TransferKind,
        displayName: String,
        byteCount: Long,
        status: TransferStatus,
    ) {
        val now = currentTimeMs()
        withContext(Dispatchers.IO) {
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
    }

    private suspend fun ApplicationCall.requireDevice(): Device? {
        val device = authenticate()
        if (device == null) {
            respond(HttpStatusCode.Unauthorized, CompanionErrorResponse("Yetkisiz"))
        }
        return device
    }

    private suspend fun ApplicationCall.authenticate(): Device? {
        val deviceId = request.headers[HEADER_DEVICE_ID]?.takeIf { it.isNotBlank() } ?: return null
        val authorization = request.headers[HttpHeaders.Authorization] ?: return null
        val prefix = "Bearer "
        if (!authorization.startsWith(prefix, ignoreCase = true)) return null
        val token = authorization.substring(prefix.length).trim()
        if (token.isEmpty()) return null
        val device = withContext(Dispatchers.IO) { deviceRepository.getDevice(deviceId) } ?: return null
        if (device.kind != DeviceKind.COMPANION) return null
        val stored = device.token?.takeIf { it.isNotBlank() } ?: return null
        if (!MessageDigest.isEqual(stored.encodeToByteArray(), token.encodeToByteArray())) return null
        return device
    }
}

private const val BIND_HOST = "0.0.0.0"
private const val FILE_BUFFER_SIZE = 64 * 1024
private const val STOP_GRACE_MS = 100L
private const val STOP_TIMEOUT_MS = 1_000L
