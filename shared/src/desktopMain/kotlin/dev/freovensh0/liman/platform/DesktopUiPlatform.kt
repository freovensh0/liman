package dev.freovensh0.liman.platform

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.freovensh0.liman.core.model.PickedFile
import java.awt.Desktop
import java.net.URI

@Composable
actual fun rememberFilePicker(onPicked: (List<PickedFile>) -> Unit): () -> Unit {
    return {}
}

@Composable
actual fun PlatformWebView(url: String, modifier: Modifier) {
    Box(modifier = modifier)
}

actual fun openInBrowser(url: String) {
    runCatching { Desktop.getDesktop().browse(URI(url)) }
}

actual fun encodeQrMatrix(text: String): List<BooleanArray> = encodeQr(text)
