package dev.freovensh0.liman.platform

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.freovensh0.liman.core.model.PickedFile
import dev.freovensh0.liman.ui.components.LimanButton
import dev.freovensh0.liman.ui.components.LimanButtonStyle
import dev.freovensh0.liman.ui.components.MonoLabel
import dev.freovensh0.liman.ui.theme.LimanColors
import dev.freovensh0.liman.ui.theme.LimanSpacing
import dev.freovensh0.liman.ui.theme.LimanType
import okio.Source
import okio.source
import java.awt.Desktop
import java.awt.GraphicsEnvironment
import java.io.File
import java.net.URI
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

@Composable
actual fun PlatformWebView(url: String, modifier: Modifier) {
    Column(
        modifier = modifier
            .background(LimanColors.Panel)
            .border(1.dp, LimanColors.Hairline)
            .padding(LimanSpacing.x6),
        verticalArrangement = Arrangement.spacedBy(LimanSpacing.x3),
    ) {
        Text(
            text = "GOMULU TARAYICI",
            style = LimanType.MonoLabel,
            color = LimanColors.TextSecondary,
        )
        Text(
            text = url,
            style = LimanType.Body,
            color = LimanColors.TextPrimary,
        )
        Text(
            text = "Masaustunde gomulu gorunum sonraki adimda; ustteki dugmeyle tarayicida acabilirsin.",
            style = LimanType.Label,
            color = LimanColors.TextSecondary,
        )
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
