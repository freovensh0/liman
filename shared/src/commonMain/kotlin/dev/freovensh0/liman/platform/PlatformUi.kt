package dev.freovensh0.liman.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.freovensh0.liman.core.model.PickedFile

@Composable
expect fun rememberFilePicker(onPicked: (List<PickedFile>) -> Unit): () -> Unit

@Composable
expect fun PlatformWebView(url: String, modifier: Modifier = Modifier)

@Composable
expect fun QrScannerPanel(
    onScanned: (String) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
)

expect fun openInBrowser(url: String)

expect fun encodeQrMatrix(text: String): List<BooleanArray>

enum class TailscaleStatus {
    Checking,
    Connected,
    Disconnected,
}

@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)

expect fun currentTailscaleStatus(): TailscaleStatus

expect fun openTailscaleApp(): Boolean

data class BiometricUnlock(
    val available: Boolean,
    val request: () -> Unit,
)

@Composable
expect fun rememberBiometricUnlock(
    onSuccess: () -> Unit,
    onFailure: (String) -> Unit,
): BiometricUnlock

expect fun hashSecret(value: String): String

expect fun showLocalNotification(title: String, body: String)

data class AutostartState(
    val supported: Boolean,
    val enabled: Boolean,
)

expect fun currentAutostartState(): AutostartState

expect fun setAutostartEnabled(enabled: Boolean): Boolean
