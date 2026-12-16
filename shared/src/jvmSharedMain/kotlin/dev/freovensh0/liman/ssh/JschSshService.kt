package dev.freovensh0.liman.ssh

import dev.freovensh0.liman.core.model.Device
import dev.freovensh0.liman.core.model.FileStore
import dev.freovensh0.liman.core.model.IncomingFileWriter
import dev.freovensh0.liman.core.model.PickedFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.OutputStream

class JschSshService(private val fileStore: FileStore) : SshService {
    override suspend fun connect(device: Device): SshConnectionHandle {
        val connection = SshConnection(device.toSshTarget())
        try {
            connection.connect()
        } catch (error: Throwable) {
            connection.disconnect()
            throw error
        }
        return JschSshConnectionHandle(connection, fileStore)
    }
}

private class JschSshConnectionHandle(
    private val connection: SshConnection,
    private val fileStore: FileStore,
) : SshConnectionHandle {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sftpMutex = Mutex()
    private var sftp: SftpHandle? = null
    private var terminal: JschSshTerminal? = null
    private var closed = false

    private suspend fun sftpHandle(): SftpHandle = sftpMutex.withLock {
        if (closed) throw SshException("SSH baglantisi kapandi")
        sftp ?: connection.openSftp().also { sftp = it }
    }

    override suspend fun list(path: String): List<SftpEntry> = sftpHandle().list(path)

    override suspend fun download(
        remotePath: String,
        onProgress: (sent: Long, total: Long) -> Unit,
    ): SftpDownloadResult {
        val handle = sftpHandle()
        val fileName = remotePath.trimEnd('/').substringAfterLast('/').ifBlank { "dosya" }
        val writer = fileStore.createIncoming(fileName)
        var written = 0L
        try {
            handle.download(remotePath, IncomingWriterOutputStream(writer)) { sent, total ->
                written = sent
                onProgress(sent, total)
            }
            val savedName = writer.close()
            return SftpDownloadResult(savedName = savedName, byteCount = written)
        } catch (error: Throwable) {
            runCatching { writer.close() }
            throw error
        }
    }

    override suspend fun upload(
        file: PickedFile,
        remoteDir: String,
        onProgress: (sent: Long, total: Long?) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val handle = sftpHandle()
        val remotePath = sftpChildPath(remoteDir, file.name)
        val source = file.openSource()
        try {
            handle.upload(remotePath, source) { sent, _ -> onProgress(sent, file.sizeBytes) }
        } finally {
            runCatching { source.close() }
        }
    }

    override suspend fun mkdir(path: String) = sftpHandle().mkdir(path)

    override suspend fun remove(path: String, isDirectory: Boolean) = sftpHandle().remove(path)

    override suspend fun openShell(cols: Int, rows: Int): SshTerminal {
        if (closed) throw SshException("SSH baglantisi kapandi")
        val shell = connection.openShell(scope, cols, rows)
        return JschSshTerminal(shell, scope).also { terminal = it }
    }

    override fun close() {
        if (closed) return
        closed = true
        runCatching { terminal?.close() }
        terminal = null
        runCatching { sftp?.close() }
        sftp = null
        runCatching { connection.disconnect() }
        scope.cancel()
    }
}

/**
 * Bridges the suspend file writer to the blocking OutputStream that JSch expects. JSch invokes
 * writes on an IO dispatcher, so blocking that thread until the writer finishes is safe here.
 */
private class IncomingWriterOutputStream(
    private val writer: IncomingFileWriter,
) : OutputStream() {
    override fun write(b: Int) = write(byteArrayOf(b.toByte()), 0, 1)

    override fun write(b: ByteArray, off: Int, len: Int) {
        if (len == 0) return
        val chunk = if (off == 0 && len == b.size) b else b.copyOfRange(off, off + len)
        runBlocking { writer.write(chunk) }
    }
}

private class JschSshTerminal(
    private val shell: SshShellHandle,
    scope: CoroutineScope,
) : SshTerminal {
    private val _output = MutableSharedFlow<String>(replay = 64, extraBufferCapacity = 256)
    override val output: SharedFlow<String> = _output.asSharedFlow()
    override val closedMessage: StateFlow<String?> = shell.closedMessage
    private val decoder = SshUtf8Decoder()
    private val ansiFilter = SshAnsiFilter()
    private var closed = false

    init {
        scope.launch(Dispatchers.IO) {
            shell.outputFlow.collect { bytes ->
                val text = ansiFilter.strip(decoder.decode(bytes))
                if (text.isNotEmpty()) _output.tryEmit(text)
            }
        }
    }

    override suspend fun send(text: String) = withContext(Dispatchers.IO) {
        shell.sendText(text)
    }

    override fun resize(cols: Int, rows: Int) = shell.resize(cols, rows)

    override fun close() {
        if (closed) return
        closed = true
        shell.close()
    }
}
