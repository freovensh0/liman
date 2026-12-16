package dev.freovensh0.liman.platform

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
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

class AndroidClipboardAccess(private val context: Context) : ClipboardAccess {
    private val manager: ClipboardManager?
        get() = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager

    override suspend fun read(): ClipboardContent? = withContext(Dispatchers.Main) {
        val clip = manager?.primaryClip ?: return@withContext null
        if (clip.itemCount == 0) return@withContext null
        val item = clip.getItemAt(0)
        val text = item.text?.toString()
        if (text != null) ClipboardContent.Text(text) else null
    }

    override suspend fun write(content: ClipboardContent) {
        withContext(Dispatchers.Main) {
            when (content) {
                is ClipboardContent.Text -> {
                    manager?.setPrimaryClip(ClipData.newPlainText("liman", content.text))
                }
                is ClipboardContent.Image -> {
                    // Image clipboard needs a content URI backed by FileProvider; added in the companion slice.
                }
            }
        }
    }
}

fun androidPlatformModule(context: Context): Module = module {
    single<DatabaseProvider> { AndroidDatabaseProvider(context) }
    single<PlatformInfo> { AndroidPlatformInfo(context) }
    single<ClipboardAccess> { AndroidClipboardAccess(context) }
}
