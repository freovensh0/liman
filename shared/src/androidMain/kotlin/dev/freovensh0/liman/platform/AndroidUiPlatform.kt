package dev.freovensh0.liman.platform

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.freovensh0.liman.core.model.PickedFile

@Composable
actual fun rememberFilePicker(onPicked: (List<PickedFile>) -> Unit): () -> Unit {
    return {}
}

@Composable
actual fun PlatformWebView(url: String, modifier: Modifier) {
    Box(modifier = modifier)
}

actual fun openInBrowser(url: String) {
    // Replaced with an Activity-aware implementation in the platform slice.
}

actual fun encodeQrMatrix(text: String): List<BooleanArray> = encodeQr(text)
