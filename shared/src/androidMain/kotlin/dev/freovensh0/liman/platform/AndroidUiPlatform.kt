package dev.freovensh0.liman.platform

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import dev.freovensh0.liman.core.model.PickedFile
import okio.Source
import okio.source
import java.io.IOException

@Composable
actual fun rememberFilePicker(onPicked: (List<PickedFile>) -> Unit): () -> Unit {
    val context = LocalContext.current.applicationContext
    val resolver = context.contentResolver
    val onPickedState = rememberUpdatedState(onPicked)
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        val picked = uris.mapNotNull { uri ->
            runCatching { resolvePickedFile(resolver, uri) }.getOrNull()
        }
        if (picked.isNotEmpty()) onPickedState.value(picked)
    }
    return remember(launcher) {
        { launcher.launch(arrayOf("*/*")) }
    }
}

private fun resolvePickedFile(resolver: ContentResolver, uri: Uri): PickedFile {
    var displayName: String? = null
    var sizeBytes: Long? = null
    runCatching {
        resolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0 && !cursor.isNull(nameIndex)) {
                    displayName = cursor.getString(nameIndex)
                }
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                    sizeBytes = cursor.getLong(sizeIndex)
                }
            }
        }
    }
    val fallbackName = uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
    val name = displayName?.takeIf { it.isNotBlank() } ?: fallbackName ?: "dosya"
    return AndroidPickedFile(resolver, uri, name, sizeBytes)
}

private class AndroidPickedFile(
    private val resolver: ContentResolver,
    private val uri: Uri,
    override val name: String,
    override val sizeBytes: Long?,
) : PickedFile {
    override fun openSource(): Source =
        resolver.openInputStream(uri)?.source() ?: throw IOException("Dosya acilamadi: $uri")
}

@Composable
actual fun PlatformWebView(url: String, modifier: Modifier) {
    val webViewState = remember { mutableStateOf<WebView?>(null) }
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                setBackgroundColor(0xFF0A0A0A.toInt())
                webViewState.value = this
            }
        },
        update = { view ->
            if (view.tag != url) {
                view.tag = url
                view.loadUrl(url)
            }
        },
    )
    BackHandler(enabled = webViewState.value?.canGoBack() == true) {
        webViewState.value?.goBack()
    }
    DisposableEffect(Unit) {
        onDispose {
            webViewState.value?.apply {
                stopLoading()
                destroy()
            }
        }
    }
}

actual fun openInBrowser(url: String) {
    if (url.isBlank()) return
    val context = AndroidContextHolder.appContext ?: return
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

actual fun encodeQrMatrix(text: String): List<BooleanArray> = encodeQr(text)
