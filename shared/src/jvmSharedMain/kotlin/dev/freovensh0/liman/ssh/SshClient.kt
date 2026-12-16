package dev.freovensh0.liman.ssh

import com.jcraft.jsch.ChannelSftp
import com.jcraft.jsch.ChannelShell
import com.jcraft.jsch.JSch
import com.jcraft.jsch.JSchException
import com.jcraft.jsch.Session
import com.jcraft.jsch.SftpATTRS
import com.jcraft.jsch.SftpException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okio.Source
import okio.buffer
import java.io.FilterInputStream
import java.io.FilterOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.Properties

class SshConnection(private val target: SshTarget) {
    private var session: Session? = null

    suspend fun connect(timeoutMs: Int = 10_000) = withContext(Dispatchers.IO) {
        if (session?.isConnected == true) return@withContext
        try {
            val jsch = JSch()
            configureAuth(jsch)
            val created = jsch.getSession(target.username, target.host, target.port)
            created.setConfig(Properties().apply {
                // Tailnet is the trust boundary in v1; interactive host-key prompts are not available.
                put("StrictHostKeyChecking", "no")
                put("PreferredAuthentications", "publickey,password,keyboard-interactive")
            })
            created.timeout = timeoutMs
            created.connect(timeoutMs)
            session = created
        } catch (error: JSchException) {
            throw SshException(mapJschError(error), error)
        }
    }

    private fun configureAuth(jsch: JSch) {
        when (val auth = target.auth) {
            SshAuth.DefaultKeys -> {
                val keys = defaultPrivateKeyPaths()
                if (keys.isEmpty()) throw SshException("SSH anahtari bulunamadi (~/.ssh)")
                keys.forEach { path -> jsch.addIdentity(path) }
            }
            is SshAuth.KeyFile -> {
                val file = java.io.File(auth.path)
                if (!file.isFile) throw SshException("SSH anahtar dosyasi bulunamadi: ${auth.path}")
                if (auth.passphrase.isNullOrEmpty()) {
                    jsch.addIdentity(file.absolutePath)
                } else {
                    jsch.addIdentity(file.absolutePath, auth.passphrase)
                }
            }
            is SshAuth.Password -> Unit
        }
    }

    fun isConnected(): Boolean = session?.isConnected == true

    fun disconnect() {
        runCatching { session?.disconnect() }
        session = null
    }

    suspend fun openShell(
        scope: CoroutineScope,
        cols: Int = 120,
        rows: Int = 36,
        onOutput: (ByteArray) -> Unit = {},
        onClosed: (String?) -> Unit = {},
    ): SshShellHandle = withContext(Dispatchers.IO) {
        val active = session ?: throw SshException("SSH baglantisi yok")
        try {
            val channel = active.openChannel("shell") as ChannelShell
            channel.setPtyType("xterm-256color", cols, rows, 0, 0)
            channel.setPty(true)
            val input = channel.inputStream
            val output = channel.outputStream
            channel.connect(10_000)
            val handle = SshShellHandle(active, channel, output)
            handle.start(scope, input, onOutput, onClosed)
            handle
        } catch (error: JSchException) {
            throw SshException(mapJschError(error), error)
        }
    }

    suspend fun openSftp(): SftpHandle = withContext(Dispatchers.IO) {
        val active = session ?: throw SshException("SSH baglantisi yok")
        try {
            val channel = active.openChannel("sftp") as ChannelSftp
            channel.connect(10_000)
            SftpHandle(channel)
        } catch (error: JSchException) {
            throw SshException(mapJschError(error), error)
        }
    }
}

class SshShellHandle internal constructor(
    private val session: Session,
    private val channel: ChannelShell,
    private val output: OutputStream,
) {
    private val _output = MutableSharedFlow<ByteArray>(replay = 64, extraBufferCapacity = 256)
    val outputFlow: SharedFlow<ByteArray> = _output.asSharedFlow()

    private val _closedMessage = MutableStateFlow<String?>(null)
    val closedMessage: StateFlow<String?> = _closedMessage.asStateFlow()

    private var readerJob: Job? = null
    private val writeLock = Any()

    internal fun start(
        scope: CoroutineScope,
        input: InputStream,
        onOutput: (ByteArray) -> Unit,
        onClosed: (String?) -> Unit,
    ) {
        readerJob = scope.launch(Dispatchers.IO) {
            val buffer = ByteArray(8192)
            try {
                while (isActive) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    if (read == 0) continue
                    val chunk = buffer.copyOf(read)
                    _output.tryEmit(chunk)
                    onOutput(chunk)
                }
            } catch (_: IOException) {
                // Channel closed while reading.
            } finally {
                val reason = if (channel.exitStatus != -1) {
                    "Baglanti kapandi (${channel.exitStatus})"
                } else {
                    "Oturum kapandi"
                }
                _closedMessage.value = reason
                onClosed(reason)
            }
        }
    }

    fun send(bytes: ByteArray) {
        synchronized(writeLock) {
            runCatching {
                output.write(bytes)
                output.flush()
            }
        }
    }

    fun sendText(text: String) = send(text.encodeToByteArray())

    fun resize(cols: Int, rows: Int) {
        runCatching { channel.setPtySize(cols, rows, 0, 0) }
    }

    fun close() {
        readerJob?.cancel()
        runCatching { channel.disconnect() }
    }
}

class SftpHandle internal constructor(private val channel: ChannelSftp) {
    suspend fun list(path: String): List<SftpEntry> = withContext(Dispatchers.IO) {
        try {
            val normalized = path.ifBlank { "." }
            val entries = mutableListOf<SftpEntry>()
            val raw = channel.ls(normalized)
            val iterator = raw.elements()
            while (iterator.hasMoreElements()) {
                val entry = iterator.nextElement() as ChannelSftp.LsEntry
                if (entry.filename == "." || entry.filename == "..") continue
                val attrs = entry.attrs
                entries += SftpEntry(
                    name = entry.filename,
                    path = remoteChildPath(normalized, entry.filename),
                    isDirectory = attrs.isDir,
                    size = attrs.size,
                    modifiedAt = attrs.mTime.toLong() * 1000L,
                )
            }
            entries.sortedWith(compareByDescending<SftpEntry> { it.isDirectory }.thenBy { it.name.lowercase() })
        } catch (error: SftpException) {
            throw SshException(mapSftpError(error), error)
        }
    }

    suspend fun download(remotePath: String, sink: OutputStream, onProgress: (Long, Long) -> Unit = { _, _ -> }) =
        withContext(Dispatchers.IO) {
            try {
                val size = runCatching { channel.lstat(remotePath).size }.getOrDefault(0L)
                val counting = ProgressOutputStream(sink, size, onProgress)
                channel.get(remotePath, counting)
                counting.flush()
            } catch (error: SftpException) {
                throw SshException(mapSftpError(error), error)
            } catch (error: IOException) {
                throw SshException("Dosya indirilemedi: ${error.message ?: "bilinmeyen hata"}", error)
            }
        }

    suspend fun upload(remotePath: String, source: Source, onProgress: (Long, Long) -> Unit = { _, _ -> }) =
        withContext(Dispatchers.IO) {
            try {
                val counting = ProgressInputStream(source.buffer().inputStream(), onProgress)
                channel.put(counting, remotePath, ChannelSftp.OVERWRITE)
            } catch (error: SftpException) {
                throw SshException(mapSftpError(error), error)
            } catch (error: IOException) {
                throw SshException("Dosya yuklenemedi: ${error.message ?: "bilinmeyen hata"}", error)
            }
        }

    suspend fun mkdir(path: String) = withContext(Dispatchers.IO) {
        try {
            channel.mkdir(path)
        } catch (error: SftpException) {
            throw SshException(mapSftpError(error), error)
        }
    }

    suspend fun remove(path: String) = withContext(Dispatchers.IO) {
        try {
            val attrs: SftpATTRS = channel.lstat(path)
            if (attrs.isDir) channel.rmdir(path) else channel.rm(path)
        } catch (error: SftpException) {
            throw SshException(mapSftpError(error), error)
        }
    }

    suspend fun rename(from: String, to: String) = withContext(Dispatchers.IO) {
        try {
            channel.rename(from, to)
        } catch (error: SftpException) {
            throw SshException(mapSftpError(error), error)
        }
    }

    fun close() {
        runCatching { channel.disconnect() }
    }
}

private class ProgressOutputStream(
    output: OutputStream,
    private val total: Long,
    private val onProgress: (Long, Long) -> Unit,
) : FilterOutputStream(output) {
    private var written = 0L

    override fun write(b: Int) {
        out.write(b)
        written += 1
        onProgress(written, total)
    }

    override fun write(b: ByteArray, off: Int, len: Int) {
        out.write(b, off, len)
        written += len
        onProgress(written, total)
    }
}

private class ProgressInputStream(
    input: InputStream,
    private val onProgress: (Long, Long) -> Unit,
) : FilterInputStream(input) {
    private var readTotal = 0L

    override fun read(): Int {
        val value = super.read()
        if (value >= 0) {
            readTotal += 1
            onProgress(readTotal, -1L)
        }
        return value
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        val count = super.read(b, off, len)
        if (count > 0) {
            readTotal += count
            onProgress(readTotal, -1L)
        }
        return count
    }
}

private fun mapJschError(error: JSchException): String {
    val message = error.message.orEmpty().lowercase()
    return when {
        message.contains("auth") || message.contains("userauth") -> "SSH kimlik dogrulamasi basarisiz"
        message.contains("timeout") || message.contains("timed out") -> "SSH baglantisi zaman asimina ugradi"
        message.contains("connection refused") -> "SSH baglantisi reddedildi"
        message.contains("unknownhost") || message.contains("name or service not known") -> "Sunucu adi cozumlenemedi"
        else -> "SSH baglantisi kurulamadi: ${error.message ?: "bilinmeyen hata"}"
    }
}

private fun mapSftpError(error: SftpException): String = when (error.id) {
    ChannelSftp.SSH_FX_NO_SUCH_FILE -> "Dosya veya klasor bulunamadi"
    ChannelSftp.SSH_FX_PERMISSION_DENIED -> "Yetki reddedildi"
    else -> "SFTP islemi basarisiz: ${error.message ?: "bilinmeyen hata"}"
}
