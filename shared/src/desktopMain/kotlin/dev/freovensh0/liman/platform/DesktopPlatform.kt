package dev.freovensh0.liman.platform

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import dev.freovensh0.liman.core.model.ClipboardAccess
import dev.freovensh0.liman.core.model.ClipboardContent
import dev.freovensh0.liman.core.model.FileStore
import dev.freovensh0.liman.core.model.IncomingFileWriter
import dev.freovensh0.liman.core.model.PlatformInfo
import dev.freovensh0.liman.core.model.PlatformKind
import dev.freovensh0.liman.data.local.DatabaseProvider
import dev.freovensh0.liman.data.local.LimanDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.core.module.Module
import org.koin.dsl.module
import java.awt.Image
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import javax.imageio.ImageIO

class DesktopDatabaseProvider : DatabaseProvider {
    override fun build(): LimanDatabase {
        val dir = File(System.getProperty("user.home"), ".liman").apply { mkdirs() }
        val dbFile = File(dir, "liman.db")
        return Room.databaseBuilder<LimanDatabase>(name = dbFile.absolutePath)
            .setDriver(BundledSQLiteDriver())
            .build()
    }
}

private fun desktopPlatformKind(): PlatformKind {
    val os = System.getProperty("os.name").orEmpty().lowercase()
    return when {
        os.contains("win") -> PlatformKind.WINDOWS
        os.contains("linux") -> PlatformKind.LINUX
        else -> PlatformKind.UNKNOWN
    }
}

class DesktopClipboardAccess : ClipboardAccess {
    override suspend fun read(): ClipboardContent? = withContext(Dispatchers.IO) {
        runCatching {
            val clipboard = Toolkit.getDefaultToolkit().systemClipboard
            if (clipboard.isDataFlavorAvailable(DataFlavor.stringFlavor)) {
                val text = clipboard.getData(DataFlavor.stringFlavor) as? String
                if (text != null) return@runCatching ClipboardContent.Text(text)
            }
            if (clipboard.isDataFlavorAvailable(DataFlavor.imageFlavor)) {
                val image = clipboard.getData(DataFlavor.imageFlavor) as? Image
                if (image != null) {
                    return@runCatching ClipboardContent.Image("image/png", image.toPngBytes())
                }
            }
            null
        }.getOrNull()
    }

    override suspend fun write(content: ClipboardContent) {
        withContext(Dispatchers.IO) {
            runCatching {
                val clipboard = Toolkit.getDefaultToolkit().systemClipboard
                when (content) {
                    is ClipboardContent.Text -> clipboard.setContents(StringSelection(content.text), null)
                    is ClipboardContent.Image -> {
                        val image = ImageIO.read(ByteArrayInputStream(content.bytes))
                        if (image != null) {
                            clipboard.setContents(TransferableImage(image), null)
                        }
                    }
                }
            }
        }
    }
}

private fun Image.toPngBytes(): ByteArray {
    val buffered = if (this is BufferedImage) this else {
        BufferedImage(getWidth(null), getHeight(null), BufferedImage.TYPE_INT_ARGB).also { copy ->
            copy.createGraphics().drawImage(this, 0, 0, null)
        }
    }
    return ByteArrayOutputStream().also { ImageIO.write(buffered, "png", it) }.toByteArray()
}

private class TransferableImage(private val image: Image) : java.awt.datatransfer.Transferable {
    override fun getTransferDataFlavors(): Array<DataFlavor> = arrayOf(DataFlavor.imageFlavor)

    override fun isDataFlavorSupported(flavor: DataFlavor): Boolean = flavor == DataFlavor.imageFlavor

    override fun getTransferData(flavor: DataFlavor): Any = image
}

class DesktopFileStore(
    private val rootDir: File = defaultDownloadDir(),
) : FileStore {
    override suspend fun createIncoming(fileName: String): IncomingFileWriter = withContext(Dispatchers.IO) {
        if (!rootDir.exists() && !rootDir.mkdirs()) {
            throw IOException("Indirme klasoru olusturulamadi")
        }
        if (!rootDir.isDirectory) throw IOException("Indirme hedefi klasor degil")
        val baseName = sanitizeFileName(fileName)
        val pair = reserveUniqueFile(rootDir, baseName)
        val stream = try {
            FileOutputStream(pair.first)
        } catch (t: Throwable) {
            runCatching { pair.first.delete() }
            throw t
        }
        DesktopIncomingFileWriter(pair.first, pair.second, stream)
    }
}

private class DesktopIncomingFileWriter(
    private val file: File,
    private val displayName: String,
    private val stream: FileOutputStream,
) : IncomingFileWriter {
    private var closed = false

    private fun cleanup() {
        runCatching { stream.close() }
        runCatching { file.delete() }
    }

    override suspend fun write(chunk: ByteArray) {
        withContext(Dispatchers.IO) {
            check(!closed)
            try {
                stream.write(chunk)
            } catch (t: Throwable) {
                closed = true
                cleanup()
                throw t
            }
        }
    }

    override suspend fun close(): String = withContext(Dispatchers.IO) {
        check(!closed)
        closed = true
        try {
            stream.flush()
            stream.close()
            displayName
        } catch (t: Throwable) {
            cleanup()
            throw t
        }
    }
}

internal fun defaultDownloadDir(): File {
    val home = File(System.getProperty("user.home") ?: ".")
    val downloads = File(home, "Downloads")
    return if (downloads.isDirectory) {
        File(downloads, "Liman")
    } else {
        File(File(home, ".liman"), "downloads")
    }
}

internal fun sanitizeFileName(raw: String): String {
    val base = raw.substringAfterLast('/').substringAfterLast('\\')
    val cleaned = buildString {
        for (ch in base) {
            if (!ch.isISOControl() && ch != '/' && ch != '\\') append(ch)
        }
    }.trim()
    return when {
        cleaned.isEmpty() || cleaned == "." || cleaned == ".." -> "dosya"
        else -> cleaned
    }
}

internal fun uniqueFileName(dir: File, baseName: String): String {
    val dot = baseName.lastIndexOf('.')
    val stem = if (dot > 0) baseName.substring(0, dot) else baseName
    val ext = if (dot > 0) baseName.substring(dot) else ""
    var index = 0
    while (true) {
        val candidate = if (index == 0) baseName else "$stem ($index)$ext"
        if (!File(dir, candidate).exists()) return candidate
        index++
    }
}

private fun reserveUniqueFile(dir: File, baseName: String): Pair<File, String> {
    val dot = baseName.lastIndexOf('.')
    val stem = if (dot > 0) baseName.substring(0, dot) else baseName
    val ext = if (dot > 0) baseName.substring(dot) else ""
    var index = 0
    while (true) {
        val candidate = if (index == 0) baseName else "$stem ($index)$ext"
        val file = File(dir, candidate)
        if (file.createNewFile()) return file to candidate
        index++
    }
}

fun desktopPlatformModule(): Module = module {
    single<DatabaseProvider> { DesktopDatabaseProvider() }
    single<PlatformInfo> {
        JvmPlatformInfo(
            kind = desktopPlatformKind(),
            deviceName = defaultHostName(),
        )
    }
    single<ClipboardAccess> { DesktopClipboardAccess() }
    single<FileStore> { DesktopFileStore() }
}
