package dev.freovensh0.liman.presentation.common

import dev.freovensh0.liman.core.model.DeviceKind
import dev.freovensh0.liman.core.model.PlatformKind
import dev.freovensh0.liman.core.model.TransferDirection
import dev.freovensh0.liman.core.model.TransferKind
import dev.freovensh0.liman.core.model.TransferStatus
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.math.roundToLong
import kotlin.time.Clock
import kotlin.time.Instant

fun nowEpochMs(): Long = Clock.System.now().toEpochMilliseconds()

fun normalizeHttpUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    val lower = trimmed.lowercase()
    return if (lower.startsWith("http://") || lower.startsWith("https://")) trimmed else "http://$trimmed"
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    if (bytes < 1024L) return "$bytes B"
    val units = listOf("KB", "MB", "GB", "TB")
    var value = bytes.toDouble() / 1024.0
    var unitIndex = 0
    while (value >= 1024.0 && unitIndex < units.lastIndex) {
        value /= 1024.0
        unitIndex++
    }
    val tenths = (value * 10.0).roundToLong()
    val whole = tenths / 10
    val fraction = tenths % 10
    val number = if (fraction == 0L) "$whole" else "$whole.$fraction"
    return "$number ${units[unitIndex]}"
}

fun formatCountdown(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val minutes = safe / 60
    val seconds = safe % 60
    return "${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
}

fun formatTimestamp(epochMs: Long): String {
    val dateTime = Instant.fromEpochMilliseconds(epochMs)
        .toLocalDateTime(TimeZone.currentSystemDefault())
    fun twoDigits(value: Int) = value.toString().padStart(2, '0')
    val month = dateTime.month.ordinal + 1
    return "${twoDigits(dateTime.day)}.${twoDigits(month)} ${twoDigits(dateTime.hour)}:${twoDigits(dateTime.minute)}"
}

fun platformLabel(platform: PlatformKind): String = when (platform) {
    PlatformKind.ANDROID -> "Android"
    PlatformKind.WINDOWS -> "Windows"
    PlatformKind.LINUX -> "Linux"
    PlatformKind.UNKNOWN -> "Bilinmiyor"
}

fun deviceKindLabel(kind: DeviceKind): String = when (kind) {
    DeviceKind.COMPANION -> "Es cihaz"
    DeviceKind.SSH -> "SSH hedefi"
}

fun deviceAddress(device: dev.freovensh0.liman.core.model.Device): String = when (device.kind) {
    DeviceKind.COMPANION -> "${device.host}:${device.port}"
    DeviceKind.SSH -> "${device.sshUser ?: "-"}@${device.host}:${device.sshPort ?: 22}"
}

fun transferDirectionLabel(direction: TransferDirection): String = when (direction) {
    TransferDirection.SENT -> "Gonderildi"
    TransferDirection.RECEIVED -> "Alindi"
}

fun transferKindLabel(kind: TransferKind): String = when (kind) {
    TransferKind.CLIPBOARD_TEXT -> "Pano metni"
    TransferKind.CLIPBOARD_IMAGE -> "Pano gorseli"
    TransferKind.FILE -> "Dosya"
}

fun transferStatusLabel(status: TransferStatus): String = when (status) {
    TransferStatus.IN_PROGRESS -> "Suruyor"
    TransferStatus.COMPLETED -> "Tamamlandi"
    TransferStatus.FAILED -> "Hata"
    TransferStatus.CANCELLED -> "Iptal"
}
