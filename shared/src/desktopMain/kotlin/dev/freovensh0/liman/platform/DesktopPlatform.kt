package dev.freovensh0.liman.platform

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import dev.freovensh0.liman.core.model.ClipboardAccess
import dev.freovensh0.liman.core.model.ClipboardContent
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
    private val clipboard get() = Toolkit.getDefaultToolkit().systemClipboard

    override suspend fun read(): ClipboardContent? = withContext(Dispatchers.IO) {
        runCatching {
            if (clipboard.isDataFlavorAvailable(DataFlavor.imageFlavor)) {
                val image = clipboard.getData(DataFlavor.imageFlavor) as? Image
                if (image != null) {
                    return@runCatching ClipboardContent.Image("image/png", image.toPngBytes())
                }
            }
            if (clipboard.isDataFlavorAvailable(DataFlavor.stringFlavor)) {
                val text = clipboard.getData(DataFlavor.stringFlavor) as? String
                if (text != null) return@runCatching ClipboardContent.Text(text)
            }
            null
        }.getOrNull()
    }

    override suspend fun write(content: ClipboardContent) {
        withContext(Dispatchers.IO) {
            runCatching {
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

fun desktopPlatformModule(): Module = module {
    single<DatabaseProvider> { DesktopDatabaseProvider() }
    single<PlatformInfo> {
        JvmPlatformInfo(
            kind = desktopPlatformKind(),
            deviceName = defaultHostName(),
        )
    }
    single<ClipboardAccess> { DesktopClipboardAccess() }
}
