package dev.freovensh0.liman.core.model

import okio.Source

interface PlatformInfo {
    val kind: PlatformKind
    val deviceName: String
    val localAddresses: List<String>
    val serverPort: Int
}

interface ClipboardAccess {
    suspend fun read(): ClipboardContent?

    suspend fun write(content: ClipboardContent)
}

interface PickedFile {
    val name: String
    val sizeBytes: Long?
    fun openSource(): Source
}

interface IncomingFileWriter {
    suspend fun write(chunk: ByteArray)

    suspend fun close(): String
}

interface FileStore {
    suspend fun createIncoming(fileName: String): IncomingFileWriter
}
