package dev.freovensh0.liman.platform

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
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
import java.io.File
import java.io.IOException
import java.io.OutputStream

object AndroidContextHolder {
    @Volatile
    var appContext: Context? = null
}

class AndroidDatabaseProvider(private val context: Context) : DatabaseProvider {
    override fun build(): LimanDatabase {
        val dbFile = context.getDatabasePath("liman.db")
        return Room.databaseBuilder<LimanDatabase>(
            context = context.applicationContext,
            name = dbFile.absolutePath,
        )
            .setDriver(BundledSQLiteDriver())
            .build()
    }
}

private fun androidDeviceName(): String = listOf(Build.MANUFACTURER, Build.MODEL)
    .filter { it.isNotBlank() }
    .joinToString(" ")

class AndroidPlatformInfo(context: Context) : JvmPlatformInfo(
    kind = PlatformKind.ANDROID,
    deviceName = androidDeviceName(),
)

class AndroidClipboardAccess(context: Context) : ClipboardAccess {
    private val appContext = context.applicationContext
    private val manager: ClipboardManager?
        get() = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager

    override suspend fun read(): ClipboardContent? {
        val item = withContext(Dispatchers.Main) {
            runCatching {
                val clip = manager?.primaryClip ?: return@runCatching null
                if (clip.itemCount == 0) return@runCatching null
                clip.getItemAt(0)
            }.getOrNull()
        } ?: return null
        val text = runCatching { item.text?.toString() }.getOrNull()
        if (text != null) return ClipboardContent.Text(text)
        val uri = runCatching { item.uri ?: item.intent?.data }.getOrNull() ?: return null
        if (uri.scheme != "content" && uri.scheme != "file") return null
        return withContext(Dispatchers.IO) {
            runCatching {
                val bytes = appContext.contentResolver.openInputStream(uri)
                    ?.use { it.readBytes() } ?: return@runCatching null
                val mime = appContext.contentResolver.getType(uri) ?: "image/png"
                ClipboardContent.Image(mime, bytes)
            }.getOrNull()
        }
    }

    override suspend fun write(content: ClipboardContent) {
        when (content) {
            is ClipboardContent.Text -> withContext(Dispatchers.Main) {
                runCatching { manager?.setPrimaryClip(ClipData.newPlainText("liman", content.text)) }
            }
            is ClipboardContent.Image -> {
                val uri = withContext(Dispatchers.IO) {
                    runCatching {
                        val dir = File(appContext.cacheDir, "clipboard").apply { mkdirs() }
                        val file = File(dir, "liman_clip_${System.currentTimeMillis()}.png")
                        file.writeBytes(content.bytes)
                        FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
                    }.getOrNull()
                } ?: return
                withContext(Dispatchers.Main) {
                    runCatching {
                        val clip = ClipData(
                            ClipDescription("liman", arrayOf("image/png")),
                            ClipData.Item(uri),
                        )
                        manager?.setPrimaryClip(clip)
                    }
                }
            }
        }
    }
}

class AndroidFileStore(context: Context) : FileStore {
    private val appContext = context.applicationContext

    override suspend fun createIncoming(fileName: String): IncomingFileWriter = withContext(Dispatchers.IO) {
        val resolver = appContext.contentResolver
        val displayName = uniqueDisplayName(resolver, sanitizeFileName(fileName))
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, displayName)
            put(MediaStore.Downloads.MIME_TYPE, mimeTypeFor(displayName))
            put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Liman")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Medya deposu kaydi olusturulamadi")
        val stream = try {
            resolver.openOutputStream(uri) ?: throw IOException("Hedef akis acilamadi")
        } catch (t: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            throw t
        }
        AndroidIncomingFileWriter(resolver, uri, displayName, stream)
    }
}

private class AndroidIncomingFileWriter(
    private val resolver: ContentResolver,
    private val uri: Uri,
    private val displayName: String,
    private val stream: OutputStream,
) : IncomingFileWriter {
    private var closed = false

    private fun cleanup() {
        runCatching { stream.close() }
        runCatching { resolver.delete(uri, null, null) }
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
            val values = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
            if (resolver.update(uri, values, null, null) <= 0) {
                throw IOException("Kayit tamamlanamadi")
            }
            displayName
        } catch (t: Throwable) {
            cleanup()
            throw t
        }
    }
}

internal fun sanitizeAndroidFileName(raw: String): String {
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

private fun sanitizeFileName(raw: String): String = sanitizeAndroidFileName(raw)

private fun mimeTypeFor(name: String): String {
    val ext = name.substringAfterLast('.', "").lowercase()
    if (ext.isEmpty()) return "application/octet-stream"
    return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
}

private fun uniqueDisplayName(resolver: ContentResolver, baseName: String): String {
    val existing = runCatching {
        resolver.query(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Downloads.DISPLAY_NAME),
            "${MediaStore.Downloads.RELATIVE_PATH} LIKE ?",
            arrayOf("${Environment.DIRECTORY_DOWNLOADS}/Liman%"),
            null,
        )?.use { cursor ->
            val names = mutableSetOf<String>()
            val index = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DISPLAY_NAME)
            while (cursor.moveToNext()) {
                cursor.getString(index)?.let(names::add)
            }
            names
        }.orEmpty()
    }.getOrDefault(emptySet())
    if (baseName !in existing) return baseName
    val dot = baseName.lastIndexOf('.')
    val stem = if (dot > 0) baseName.substring(0, dot) else baseName
    val ext = if (dot > 0) baseName.substring(dot) else ""
    var counter = 1
    while (true) {
        val candidate = "$stem ($counter)$ext"
        if (candidate !in existing) return candidate
        counter++
    }
}

fun androidPlatformModule(context: Context): Module = module {
    single<DatabaseProvider> { AndroidDatabaseProvider(context) }
    single<PlatformInfo> { AndroidPlatformInfo(context) }
    single<ClipboardAccess> { AndroidClipboardAccess(context) }
    single<FileStore> { AndroidFileStore(context) }
}
