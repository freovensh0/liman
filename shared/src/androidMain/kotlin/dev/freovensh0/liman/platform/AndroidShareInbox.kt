package dev.freovensh0.liman.platform

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import dev.freovensh0.liman.core.model.PickedFile
import dev.freovensh0.liman.core.model.SharedPayload
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okio.Source
import okio.source

object AndroidShareInbox {
    private val _payload = MutableStateFlow<SharedPayload?>(null)
    val payload: StateFlow<SharedPayload?> = _payload.asStateFlow()

    fun publish(value: SharedPayload) {
        _payload.value = value
    }

    fun consume() {
        _payload.value = null
    }
}

suspend fun readSharedPayload(context: Context, intent: Intent?): SharedPayload? = withContext(Dispatchers.IO) {
    if (intent?.action != Intent.ACTION_SEND) return@withContext null
    val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)
        ?.toString()
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
    val uri = intent.sharedStreamUri()
    if (uri == null) {
        if (text == null) null else SharedPayload(text = text)
    } else {
        readSharedFile(context, uri, text)
    }
}

private fun readSharedFile(context: Context, uri: Uri, text: String?): SharedPayload {
    val resolver = context.contentResolver
    var displayName = "paylasim"
    runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0 && !cursor.isNull(index)) {
                    cursor.getString(index)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                }
            }
        }
    }
    val safeName = sanitizeAndroidFileName(displayName)
    val dir = File(context.cacheDir, "shared").apply { mkdirs() }
    val target = File(dir, "${System.currentTimeMillis()}_$safeName")
    val copied = runCatching {
        val input = resolver.openInputStream(uri) ?: error("Akis acilamadi")
        input.use { source ->
            target.outputStream().use { destination -> source.copyTo(destination) }
        }
    }.isSuccess
    if (!copied) {
        runCatching { target.delete() }
        return SharedPayload(text = text, error = "Paylasilan dosya okunamadi.")
    }
    pruneSharedCache(dir, target)
    return SharedPayload(
        text = text,
        files = listOf(AndroidSharedFile(target, safeName, target.length())),
    )
}

private fun pruneSharedCache(dir: File, keep: File) {
    val cutoff = System.currentTimeMillis() - SHARED_CACHE_TTL_MS
    dir.listFiles()?.forEach { file ->
        if (file != keep && file.lastModified() < cutoff) {
            runCatching { file.delete() }
        }
    }
}

private class AndroidSharedFile(
    private val file: File,
    override val name: String,
    override val sizeBytes: Long,
) : PickedFile {
    override fun openSource(): Source = file.inputStream().source()
}

@Suppress("DEPRECATION")
private fun Intent.sharedStreamUri(): Uri? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
    } else {
        getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
    }

private const val SHARED_CACHE_TTL_MS = 24 * 60 * 60 * 1000L
