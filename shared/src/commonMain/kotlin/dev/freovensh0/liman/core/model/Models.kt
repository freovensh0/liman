package dev.freovensh0.liman.core.model

object ScopeIds {
    const val LOCAL = "local"
}

enum class DeviceKind { COMPANION, SSH }

enum class PlatformKind { ANDROID, WINDOWS, LINUX, UNKNOWN }

data class Device(
    val id: String,
    val name: String,
    val kind: DeviceKind,
    val platform: PlatformKind,
    val host: String,
    val port: Int,
    val token: String?,
    val opencodeUrl: String?,
    val sshUser: String?,
    val sshPort: Int?,
    val lastSeenAt: Long?,
    val createdAt: Long,
    val updatedAt: Long,
)

enum class TransferDirection { SENT, RECEIVED }

enum class TransferKind { CLIPBOARD_TEXT, CLIPBOARD_IMAGE, FILE }

enum class TransferStatus { IN_PROGRESS, COMPLETED, FAILED, CANCELLED }

data class TransferRecord(
    val id: String,
    val deviceId: String,
    val direction: TransferDirection,
    val kind: TransferKind,
    val displayName: String,
    val byteCount: Long,
    val status: TransferStatus,
    val createdAt: Long,
    val updatedAt: Long,
)

data class SharedPayload(
    val text: String? = null,
    val files: List<PickedFile> = emptyList(),
    val error: String? = null,
) {
    val isEmpty: Boolean
        get() = text.isNullOrBlank() && files.isEmpty()
}

sealed interface ClipboardContent {
    data class Text(val text: String) : ClipboardContent

    class Image(val mimeType: String, val bytes: ByteArray) : ClipboardContent {
        override fun equals(other: Any?): Boolean =
            other is Image && mimeType == other.mimeType && bytes.contentEquals(other.bytes)

        override fun hashCode(): Int = 31 * mimeType.hashCode() + bytes.contentHashCode()
    }
}
