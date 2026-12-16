package dev.freovensh0.liman.companion

import dev.freovensh0.liman.core.model.ClipboardContent
import dev.freovensh0.liman.core.model.PlatformKind
import dev.freovensh0.liman.core.model.TransferKind
import kotlin.io.encoding.Base64
import kotlin.random.Random
import kotlin.time.Clock

const val COMPANION_APP_VERSION = "0.1.0"
const val DEVICE_ID_SETTING_KEY = "device_id"

internal fun currentTimeMs(): Long = Clock.System.now().toEpochMilliseconds()

internal fun generatePairingCode(random: Random = Random.Default): String =
    formatPairingCode(random.nextInt(1_000_000))

internal fun formatPairingCode(value: Int): String =
    value.coerceIn(0, 999_999).toString().padStart(6, '0')

internal fun parsePlatformKind(raw: String): PlatformKind = when (raw.trim().substringAfterLast('.').uppercase()) {
    "ANDROID" -> PlatformKind.ANDROID
    "WINDOWS", "WIN" -> PlatformKind.WINDOWS
    "LINUX" -> PlatformKind.LINUX
    else -> PlatformKind.UNKNOWN
}

internal fun normalizeHost(raw: String): String {
    var value = raw.trim()
    val schemeIndex = value.indexOf("://")
    if (schemeIndex >= 0) value = value.substring(schemeIndex + 3)
    val pathIndex = value.indexOf('/')
    if (pathIndex >= 0) value = value.substring(0, pathIndex)
    return value.trimEnd('/').trim()
}

internal fun sanitizeFileName(raw: String?): String {
    val base = raw.orEmpty().substringAfterLast('/').substringAfterLast('\\').trim()
    return if (base.isEmpty() || base == "." || base == "..") "dosya" else base
}

internal fun ClipboardContent.toClipboardDto(): ClipboardPayloadDto = when (this) {
    is ClipboardContent.Text -> ClipboardPayloadDto(kind = "text", text = text)
    is ClipboardContent.Image -> ClipboardPayloadDto(
        kind = "image",
        mimeType = mimeType,
        imageBase64 = Base64.encode(bytes),
    )
}

internal fun ClipboardPayloadDto.toClipboardContent(): ClipboardContent? = when (kind.trim().lowercase()) {
    "text" -> text?.let { ClipboardContent.Text(it) }
    "image" -> {
        val encoded = imageBase64 ?: return null
        val mime = mimeType?.takeIf { it.isNotBlank() } ?: "image/png"
        runCatching { ClipboardContent.Image(mime, Base64.decode(encoded)) }.getOrNull()
    }
    else -> null
}

internal fun ClipboardContent.byteSize(): Long = when (this) {
    is ClipboardContent.Text -> text.encodeToByteArray().size.toLong()
    is ClipboardContent.Image -> bytes.size.toLong()
}

internal fun ClipboardContent.transferKind(): TransferKind = when (this) {
    is ClipboardContent.Text -> TransferKind.CLIPBOARD_TEXT
    is ClipboardContent.Image -> TransferKind.CLIPBOARD_IMAGE
}

internal fun ClipboardContent.transferDisplayName(): String = when (this) {
    is ClipboardContent.Text -> text.take(60).ifBlank { "Pano metni" }
    is ClipboardContent.Image -> "Pano gorseli"
}
