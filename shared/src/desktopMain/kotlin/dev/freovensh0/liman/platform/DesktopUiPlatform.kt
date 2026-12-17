package dev.freovensh0.liman.platform

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.multiplatform.webview.web.WebView
import com.multiplatform.webview.web.rememberWebViewState
import dev.datlag.kcef.KCEF
import dev.freovensh0.liman.core.model.PickedFile
import dev.freovensh0.liman.ui.components.FlatProgressBar
import dev.freovensh0.liman.ui.components.LimanButton
import dev.freovensh0.liman.ui.components.LimanButtonStyle
import dev.freovensh0.liman.ui.components.MonoLabel
import dev.freovensh0.liman.ui.theme.LimanColors
import dev.freovensh0.liman.ui.theme.LimanSpacing
import dev.freovensh0.liman.ui.theme.LimanType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import okio.Source
import okio.source
import java.awt.Desktop
import java.awt.GraphicsEnvironment
import java.io.File
import java.net.URI
import java.util.concurrent.atomic.AtomicBoolean
import javax.swing.JFileChooser

@Composable
actual fun rememberFilePicker(onPicked: (List<PickedFile>) -> Unit): () -> Unit {
    val onPickedState = rememberUpdatedState(onPicked)
    return remember {
        {
            runCatching {
                if (GraphicsEnvironment.isHeadless()) return@runCatching
                val chooser = JFileChooser().apply {
                    isMultiSelectionEnabled = true
                    fileSelectionMode = JFileChooser.FILES_ONLY
                    dialogTitle = "Dosya sec"
                }
                if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                    val picked = chooser.selectedFiles.orEmpty()
                        .filter { it.isFile }
                        .map(::DesktopPickedFile)
                    if (picked.isNotEmpty()) onPickedState.value(picked)
                }
            }
        }
    }
}

private class DesktopPickedFile(private val file: File) : PickedFile {
    override val name: String = file.name
    override val sizeBytes: Long? = file.length()

    override fun openSource(): Source = file.source()
}

private sealed interface DesktopCefState {
    data class Preparing(val progress: Float) : DesktopCefState

    data object Ready : DesktopCefState

    data class Failed(val message: String) : DesktopCefState
}

private object DesktopCefRuntime {
    val state = MutableStateFlow<DesktopCefState>(DesktopCefState.Preparing(0f))
    private val started = AtomicBoolean(false)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun ensureStarted() {
        if (!started.compareAndSet(false, true)) return
        scope.launch {
            var failed = false
            try {
                val baseDir = File(System.getProperty("user.home") ?: ".", ".liman")
                KCEF.init(
                    builder = {
                        installDir(File(baseDir, "cef-bundle"))
                        settings {
                            cachePath = File(baseDir, "cef-cache").absolutePath
                        }
                        progress {
                            onDownloading { percent ->
                                state.value = DesktopCefState.Preparing((percent / 100f).coerceIn(0f, 1f))
                            }
                            onInitialized {
                                state.value = DesktopCefState.Ready
                            }
                        }
                    },
                    onError = { error ->
                        failed = true
                        state.value = DesktopCefState.Failed(
                            error?.message?.takeIf { it.isNotBlank() } ?: "Gomulu tarayici baslatilamadi",
                        )
                    },
                    onRestartRequired = {
                        failed = true
                        state.value = DesktopCefState.Failed("Gomulu tarayici icin uygulamayi yeniden baslatin.")
                    },
                )
                if (!failed && state.value !is DesktopCefState.Ready) {
                    state.value = DesktopCefState.Ready
                }
            } catch (error: Throwable) {
                state.value = DesktopCefState.Failed(
                    error.message?.takeIf { it.isNotBlank() } ?: "Gomulu tarayici baslatilamadi",
                )
            }
        }
    }

    fun retry() {
        started.set(false)
        state.value = DesktopCefState.Preparing(0f)
        ensureStarted()
    }
}

@Composable
actual fun PlatformWebView(url: String, modifier: Modifier) {
    val cefState by DesktopCefRuntime.state.collectAsState()
    remember(url) {
        DesktopCefRuntime.ensureStarted()
        url
    }
    when (val state = cefState) {
        is DesktopCefState.Ready -> {
            val webState = rememberWebViewState(url)
            WebView(
                state = webState,
                modifier = modifier,
                captureBackPresses = false,
            )
        }
        is DesktopCefState.Preparing -> WebViewMessagePanel(
            url = url,
            modifier = modifier,
            label = "GOMULU TARAYICI HAZIRLANIYOR",
            message = "Gomulu tarayici bilesenleri ilk acilista indiriliyor. Bu islem yalnizca bir kez yapilir.",
        ) {
            FlatProgressBar(fraction = state.progress)
            Text(
                text = "%${(state.progress * 100f).toInt()}",
                style = LimanType.MonoLabel,
                color = LimanColors.TextSecondary,
            )
        }
        is DesktopCefState.Failed -> WebViewMessagePanel(
            url = url,
            modifier = modifier,
            label = "GOMULU TARAYICI",
            message = "Gomulu gorunum baslatilamadi: ${state.message}. Ustteki dugmeyle tarayicida acabilirsin.",
        ) {
            LimanButton(
                text = "Tekrar dene",
                onClick = DesktopCefRuntime::retry,
                style = LimanButtonStyle.Idle,
            )
        }
    }
}

@Composable
private fun WebViewMessagePanel(
    url: String,
    modifier: Modifier,
    label: String,
    message: String,
    footer: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .background(LimanColors.Panel)
            .border(1.dp, LimanColors.Hairline)
            .padding(LimanSpacing.x6),
        verticalArrangement = Arrangement.spacedBy(LimanSpacing.x3),
    ) {
        MonoLabel(text = label)
        Text(
            text = url,
            style = LimanType.Body,
            color = LimanColors.TextPrimary,
        )
        Text(
            text = message,
            style = LimanType.Label,
            color = LimanColors.TextSecondary,
        )
        footer()
    }
}

actual fun openInBrowser(url: String) {
    if (url.isBlank()) return
    runCatching {
        if (!Desktop.isDesktopSupported()) return@runCatching
        val desktop = Desktop.getDesktop()
        if (!desktop.isSupported(Desktop.Action.BROWSE)) return@runCatching
        desktop.browse(URI(url))
    }
}

actual fun encodeQrMatrix(text: String): List<BooleanArray> = encodeQr(text)

@Composable
actual fun QrScannerPanel(
    onScanned: (String) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier,
) {
    Column(
        modifier = modifier
            .background(LimanColors.Panel)
            .border(1.dp, LimanColors.Hairline, RoundedCornerShape(8.dp))
            .padding(LimanSpacing.x6),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(LimanSpacing.x3)) {
            MonoLabel(text = "QR tarama")
            Text(
                text = "Masaustunde kamera ile QR tarama yok. Telefondaki QR kodu okutun veya adresi ve 6 haneli kodu elle girin.",
                style = LimanType.Body,
                color = LimanColors.TextPrimary,
            )
        }
        LimanButton(
            text = "Geri",
            onClick = onCancel,
            style = LimanButtonStyle.Idle,
        )
    }
}

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
}

actual fun currentTailscaleStatus(): TailscaleStatus =
    if (tailscaleIpv4Addresses().isNotEmpty()) TailscaleStatus.Connected else TailscaleStatus.Disconnected

actual fun openTailscaleApp(): Boolean = false

@Composable
actual fun rememberBiometricUnlock(
    onSuccess: () -> Unit,
    onFailure: (String) -> Unit,
): BiometricUnlock = BiometricUnlock(available = false, request = {})

actual fun hashSecret(value: String): String = sha256Hex(value)

actual fun showLocalNotification(title: String, body: String) {
    val os = System.getProperty("os.name").orEmpty().lowercase()
    if (!os.contains("linux")) return
    runCatching {
        ProcessBuilder("notify-send", title, body).start()
    }
}

actual fun currentAutostartState(): AutostartState = desktopAutostartState()

actual fun setAutostartEnabled(enabled: Boolean): Boolean = setDesktopAutostart(enabled)
