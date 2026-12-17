package dev.freovensh0.liman.companion

import kotlinx.serialization.Serializable

const val DEFAULT_COMPANION_PORT = 47800

@Serializable
data class DeviceInfoDto(
    val deviceId: String,
    val name: String,
    val platform: String,
    val appVersion: String,
    val capabilities: List<String> = listOf(
        CAPABILITY_CLIPBOARD_TEXT,
        CAPABILITY_CLIPBOARD_IMAGE,
        CAPABILITY_FILES,
        CAPABILITY_SHELL,
    ),
)

@Serializable
data class PairClaimRequest(
    val code: String,
    val claimant: DeviceInfoDto,
    val callbackPort: Int,
    val token: String,
)

@Serializable
data class PairClaimResponse(
    val host: DeviceInfoDto,
    val token: String,
)

@Serializable
data class ClipboardPayloadDto(
    val kind: String,
    val text: String? = null,
    val mimeType: String? = null,
    val imageBase64: String? = null,
)

@Serializable
data class FileSendResponse(
    val savedName: String,
    val bytes: Long,
)

@Serializable
data class ShellRequestDto(
    val sessionId: String? = null,
    val command: String,
)

@Serializable
data class ShellResponseDto(
    val sessionId: String,
    val output: String,
    val exitCode: Int,
    val cwd: String,
)

@Serializable
data class QrPairPayload(
    val host: String,
    val port: Int,
    val code: String,
    val deviceId: String,
    val name: String,
) {
    fun toUri(): String = buildString {
        append("liman://pair?host=").append(percentEncode(host))
        append("&port=").append(port)
        append("&code=").append(code)
        append("&deviceId=").append(percentEncode(deviceId))
        append("&name=").append(percentEncode(name))
    }

    companion object {
        fun parse(uri: String): QrPairPayload? {
            val prefix = "liman://pair?"
            if (!uri.startsWith(prefix)) return null
            val params = uri.removePrefix(prefix)
                .split('&')
                .mapNotNull { pair ->
                    val index = pair.indexOf('=')
                    if (index <= 0) null else percentDecode(pair.substring(0, index)) to percentDecode(pair.substring(index + 1))
                }
                .toMap()
            val host = params["host"] ?: return null
            val port = params["port"]?.toIntOrNull() ?: return null
            val code = params["code"] ?: return null
            val deviceId = params["deviceId"] ?: return null
            val name = params["name"] ?: ""
            return QrPairPayload(host, port, code, deviceId, name)
        }
    }
}

internal fun percentEncode(value: String): String {
    val bytes = value.encodeToByteArray()
    return buildString {
        for (byte in bytes) {
            val code = byte.toInt() and 0xFF
            val char = code.toChar()
            if (char.isLetterOrDigit() || char == '-' || char == '_' || char == '.' || char == '~') {
                append(char)
            } else {
                append('%')
                append(HEX[code shr 4])
                append(HEX[code and 0x0F])
            }
        }
    }
}

internal fun percentDecode(value: String): String {
    val result = ByteArray(value.length)
    var count = 0
    var index = 0
    while (index < value.length) {
        val char = value[index]
        if (char == '%' && index + 2 < value.length) {
            val high = value[index + 1].digitToIntOrNull(16)
            val low = value[index + 2].digitToIntOrNull(16)
            if (high != null && low != null) {
                result[count++] = ((high shl 4) or low).toByte()
                index += 3
                continue
            }
        }
        result[count++] = char.code.toByte()
        index++
    }
    return result.decodeToString(0, count)
}

private const val HEX = "0123456789ABCDEF"

const val CAPABILITY_CLIPBOARD_TEXT = "clipboard.text"
const val CAPABILITY_CLIPBOARD_IMAGE = "clipboard.image"
const val CAPABILITY_FILES = "files"
const val CAPABILITY_SHELL = "shell"

const val HEADER_DEVICE_ID = "X-Liman-Device-Id"
const val HEADER_FILE_NAME = "X-Liman-File-Name"
const val PAIRING_CODE_TTL_MS = 5 * 60 * 1000L
