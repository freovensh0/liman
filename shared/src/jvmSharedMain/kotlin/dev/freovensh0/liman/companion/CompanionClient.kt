package dev.freovensh0.liman.companion

import dev.freovensh0.liman.core.model.Device
import dev.freovensh0.liman.core.model.PickedFile
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import io.ktor.utils.io.ByteWriteChannel
import io.ktor.utils.io.writeFully
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okio.buffer

class CompanionHttpException(
    val statusCode: Int,
    message: String,
) : Exception(message)

class CompanionClient(
    private val httpClient: HttpClient = createCompanionHttpClient(),
) {
    suspend fun fetchInfo(host: String, port: Int): DeviceInfoDto = withContext(Dispatchers.IO) {
        val response = httpClient.get("${baseUrl(host, port)}/api/v1/info")
        ensureSuccess(response)
        response.body()
    }

    suspend fun claim(host: String, port: Int, request: PairClaimRequest): PairClaimResponse = withContext(Dispatchers.IO) {
        val response = httpClient.post("${baseUrl(host, port)}/api/v1/pair/claim") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }
        ensureSuccess(response)
        response.body()
    }

    suspend fun getClipboard(device: Device, callerDeviceId: String? = null): ClipboardPayloadDto? = withContext(Dispatchers.IO) {
        val response = httpClient.get("${baseUrl(device.host, device.port)}/api/v1/clipboard") {
            authenticate(device, callerDeviceId ?: device.id)
        }
        ensureSuccess(response)
        if (response.status == HttpStatusCode.NoContent) null else response.body()
    }

    suspend fun postClipboard(device: Device, payload: ClipboardPayloadDto, callerDeviceId: String? = null) = withContext(Dispatchers.IO) {
        val response = httpClient.post("${baseUrl(device.host, device.port)}/api/v1/clipboard") {
            authenticate(device, callerDeviceId ?: device.id)
            contentType(ContentType.Application.Json)
            setBody(payload)
        }
        ensureSuccess(response)
    }

    suspend fun uploadFile(
        device: Device,
        file: PickedFile,
        onProgress: (sentBytes: Long, totalBytes: Long?) -> Unit,
        callerDeviceId: String? = null,
    ): FileSendResponse = withContext(Dispatchers.IO) {
        val token = device.token?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Cihaz tokeni eksik")
        val response = httpClient.post("${baseUrl(device.host, device.port)}/api/v1/files") {
            header(HEADER_DEVICE_ID, callerDeviceId ?: device.id)
            header(HttpHeaders.Authorization, "Bearer $token")
            header(HEADER_FILE_NAME, percentEncode(file.name))
            setBody(FileUploadContent(file, onProgress))
        }
        ensureSuccess(response)
        response.body()
    }

    suspend fun executeShell(
        device: Device,
        request: ShellRequestDto,
        callerDeviceId: String,
    ): ShellResponseDto = withContext(Dispatchers.IO) {
        val response = httpClient.post("${baseUrl(device.host, device.port)}/api/v1/shell") {
            authenticate(device, callerDeviceId)
            contentType(ContentType.Application.Json)
            setBody(request)
        }
        ensureSuccess(response)
        response.body()
    }

    fun close() {
        httpClient.close()
    }

    private fun HttpRequestBuilder.authenticate(device: Device, callerDeviceId: String) {
        val token = device.token?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Cihaz tokeni eksik")
        header(HEADER_DEVICE_ID, callerDeviceId)
        header(HttpHeaders.Authorization, "Bearer $token")
    }

    private suspend fun ensureSuccess(response: HttpResponse) {
        if (response.status.isSuccess()) return
        val detail = try {
            response.bodyAsText()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Throwable) {
            ""
        }
        throw CompanionHttpException(
            statusCode = response.status.value,
            message = detail.ifBlank { "HTTP ${response.status.value}" },
        )
    }

    private fun baseUrl(host: String, port: Int): String = "http://${normalizeHost(host)}:$port"
}

private class FileUploadContent(
    private val file: PickedFile,
    private val onProgress: (sentBytes: Long, totalBytes: Long?) -> Unit,
) : OutgoingContent.WriteChannelContent() {
    override val contentType: ContentType = ContentType.Application.OctetStream

    override val contentLength: Long? = file.sizeBytes

    override suspend fun writeTo(channel: ByteWriteChannel) {
        val total = file.sizeBytes
        var sent = 0L
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        file.openSource().buffer().use { source ->
            while (true) {
                val read = source.read(buffer, 0, buffer.size)
                if (read == -1) break
                if (read == 0) continue
                channel.writeFully(buffer, 0, read)
                sent += read
                onProgress(sent, total)
            }
        }
        channel.flush()
    }
}

private fun createCompanionHttpClient(): HttpClient = HttpClient(CIO) {
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true })
    }
    install(HttpTimeout) {
        connectTimeoutMillis = REQUEST_TIMEOUT_MS
        requestTimeoutMillis = REQUEST_TIMEOUT_MS
        socketTimeoutMillis = REQUEST_TIMEOUT_MS
    }
}

private const val REQUEST_TIMEOUT_MS = 8_000L
