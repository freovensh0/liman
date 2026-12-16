package dev.freovensh0.liman.ssh

import dev.freovensh0.liman.core.model.Device
import dev.freovensh0.liman.core.model.PickedFile
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

sealed interface SshAuth {
    data object DefaultKeys : SshAuth

    data class KeyFile(
        val path: String,
        val passphrase: String? = null,
    ) : SshAuth

    data class Password(val password: String) : SshAuth
}

data class SshTarget(
    val host: String,
    val port: Int = 22,
    val username: String,
    val auth: SshAuth = SshAuth.DefaultKeys,
)

data class SftpEntry(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val size: Long,
    val modifiedAt: Long?,
)

data class SftpDownloadResult(
    val savedName: String,
    val byteCount: Long,
)

data class SshException(val userMessage: String, override val cause: Throwable? = null) : Exception(userMessage, cause)

fun Device.toSshTarget(): SshTarget = SshTarget(
    host = host,
    port = sshPort ?: 22,
    username = sshUser?.takeIf { it.isNotBlank() } ?: "root",
    auth = SshAuth.DefaultKeys,
)

fun Throwable.toSshMessage(fallback: String): String =
    (this as? SshException)?.userMessage?.takeIf { it.isNotBlank() }
        ?: message?.takeIf { it.isNotBlank() }
        ?: fallback

interface SshService {
    suspend fun connect(device: Device): SshConnectionHandle
}

interface SshConnectionHandle {
    suspend fun list(path: String): List<SftpEntry>

    suspend fun download(
        remotePath: String,
        onProgress: (sent: Long, total: Long) -> Unit = { _, _ -> },
    ): SftpDownloadResult

    suspend fun upload(
        file: PickedFile,
        remoteDir: String,
        onProgress: (sent: Long, total: Long?) -> Unit = { _, _ -> },
    )

    suspend fun mkdir(path: String)

    suspend fun remove(path: String, isDirectory: Boolean)

    suspend fun openShell(cols: Int = 120, rows: Int = 36): SshTerminal

    fun close()
}

interface SshTerminal {
    val output: SharedFlow<String>

    val closedMessage: StateFlow<String?>

    suspend fun send(text: String)

    fun resize(cols: Int, rows: Int)

    fun close()
}

fun remoteChildPath(parent: String, name: String): String {
    val cleanParent = parent.trimEnd('/').ifEmpty { "/" }
    val cleanName = name.trimStart('/')
    return if (cleanParent == "/") "/$cleanName" else "$cleanParent/$cleanName"
}

fun splitRemotePath(path: String): Pair<String, String> {
    val normalized = path.trim().ifEmpty { "/" }
    val index = normalized.trimEnd('/').lastIndexOf('/')
    if (index <= 0) {
        val name = normalized.trim('/').ifEmpty { "/" }
        return "/" to name
    }
    val parent = normalized.substring(0, index).ifEmpty { "/" }
    val name = normalized.substring(index + 1)
    return parent to name
}

fun sftpChildPath(current: String, name: String): String {
    val base = current.trim().ifEmpty { "." }
    val child = name.trimStart('/')
    return if (base == ".") child else remoteChildPath(base, child)
}

fun sftpParentPath(current: String): String {
    val normalized = current.trim().ifEmpty { "." }
    if (normalized == "." || normalized == "/") return normalized
    val trimmed = normalized.trimEnd('/')
    val index = trimmed.lastIndexOf('/')
    return when {
        index < 0 -> "."
        index == 0 -> "/"
        else -> trimmed.substring(0, index)
    }
}

fun sftpDisplayPath(current: String): String = if (current == ".") "~" else current

/**
 * Decodes UTF-8 chunks while holding back a trailing incomplete multi-byte sequence so a split
 * character is not replaced with a broken glyph.
 */
class SshUtf8Decoder {
    private var pending = ByteArray(0)

    fun decode(chunk: ByteArray): String {
        if (chunk.isEmpty()) return ""
        val bytes = if (pending.isEmpty()) chunk else pending + chunk
        val complete = completeUtf8Length(bytes)
        pending = if (complete >= bytes.size) ByteArray(0) else bytes.copyOfRange(complete, bytes.size)
        return bytes.decodeToString(0, complete)
    }
}

private fun completeUtf8Length(bytes: ByteArray): Int {
    var index = bytes.size - 1
    var continuations = 0
    while (index >= 0 && (bytes[index].toInt() and 0xC0) == 0x80) {
        index--
        continuations++
        if (continuations > 3) return bytes.size
    }
    if (index < 0) return bytes.size
    val lead = bytes[index].toInt() and 0xFF
    val expected = when {
        lead and 0x80 == 0 -> 1
        lead and 0xE0 == 0xC0 -> 2
        lead and 0xF0 == 0xE0 -> 3
        lead and 0xF8 == 0xF0 -> 4
        else -> return bytes.size
    }
    return if (bytes.size - index < expected) index else bytes.size
}

/**
 * Removes CSI and OSC escape sequences that a shell uses for colour, cursor and title control.
 * State is kept between calls because a sequence may span output chunks.
 */
class SshAnsiFilter {
    private var state = State.Text

    fun strip(chunk: String): String {
        if (chunk.isEmpty()) return chunk
        val output = StringBuilder(chunk.length)
        for (char in chunk) {
            when (state) {
                State.Text -> if (char == Escape) state = State.Escape else output.append(char)
                State.Escape -> state = when (char) {
                    '[' -> State.Csi
                    ']' -> State.Osc
                    else -> State.Text
                }
                State.Csi -> if (char in '\u0040'..'\u007E') state = State.Text
                State.Osc -> state = when (char) {
                    '\u0007' -> State.Text
                    Escape -> State.OscEscape
                    else -> State.Osc
                }
                State.OscEscape -> state = if (char == '\\') State.Text else State.Osc
            }
        }
        return output.toString()
    }

    private enum class State { Text, Escape, Csi, Osc, OscEscape }

    private companion object {
        const val Escape = '\u001B'
    }
}

fun stripAnsiSequences(text: String): String = SshAnsiFilter().strip(text)

/**
 * Bounded text buffer for shell output. A lone CR rewrites the current line, which turns
 * progress bars into a readable last state instead of one long line.
 */
class SshTerminalBuffer(private val maxChars: Int = 200_000) {
    private val content = StringBuilder()
    private var lineStart = 0
    private var pendingCarriageReturn = false

    val length: Int
        get() = content.length

    fun append(text: String) {
        if (text.isEmpty()) return
        for (char in text) {
            if (pendingCarriageReturn) {
                pendingCarriageReturn = false
                if (char != '\n') {
                    content.setLength(lineStart)
                }
            }
            when (char) {
                '\r' -> pendingCarriageReturn = true
                '\n' -> {
                    content.append('\n')
                    lineStart = content.length
                }
                '\b' -> if (content.length > lineStart) content.setLength(content.length - 1)
                else -> content.append(char)
            }
        }
        trimToLimit()
    }

    fun text(): String = content.toString()

    fun clear() {
        content.setLength(0)
        lineStart = 0
        pendingCarriageReturn = false
    }

    private fun trimToLimit() {
        if (content.length <= maxChars) return
        val removed = content.length - maxChars
        content.delete(0, removed)
        lineStart = (lineStart - removed).coerceAtLeast(0)
    }
}
