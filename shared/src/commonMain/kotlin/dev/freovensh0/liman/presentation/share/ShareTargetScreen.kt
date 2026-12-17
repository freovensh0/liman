package dev.freovensh0.liman.presentation.share

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.freovensh0.liman.core.model.SharedPayload
import dev.freovensh0.liman.platform.PlatformBackHandler
import dev.freovensh0.liman.presentation.common.deviceAddress
import dev.freovensh0.liman.presentation.common.formatBytes
import dev.freovensh0.liman.presentation.common.platformLabel
import dev.freovensh0.liman.ui.components.LimanButton
import dev.freovensh0.liman.ui.components.LimanButtonStyle
import dev.freovensh0.liman.ui.components.LimanPanel
import dev.freovensh0.liman.ui.components.LimanScreenContainer
import dev.freovensh0.liman.ui.components.LimanTopBar
import dev.freovensh0.liman.ui.components.MonoLabel
import dev.freovensh0.liman.ui.components.StatusLine
import dev.freovensh0.liman.ui.theme.LimanColors
import dev.freovensh0.liman.ui.theme.LimanSpacing
import dev.freovensh0.liman.ui.theme.LimanType
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ShareTargetScreen(
    payload: SharedPayload,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ShareViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsState()
    LaunchedEffect(payload) { viewModel.clearFeedback() }
    PlatformBackHandler(enabled = true, onBack = onDone)
    LimanScreenContainer(modifier = modifier) {
        val wide = maxWidth >= 760.dp
        val horizontalPadding = if (wide) LimanSpacing.x8 else LimanSpacing.x4
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .fillMaxHeight()
                .align(Alignment.TopCenter)
                .padding(horizontal = horizontalPadding),
        ) {
            LimanTopBar(
                title = "Cihaza paylas",
                subtitle = "Android paylasim menusu",
                onBack = onDone,
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(top = LimanSpacing.x4, bottom = LimanSpacing.x8),
                verticalArrangement = Arrangement.spacedBy(LimanSpacing.x4),
            ) {
                PayloadPanel(payload = payload)
                if (state.devices.isEmpty()) {
                    Text(
                        text = "Es cihaz yok. Once ana ekrandan Cihaz ekle ile bir cihaz eslestirin.",
                        style = LimanType.Body,
                        color = LimanColors.TextSecondary,
                    )
                } else {
                    state.devices.forEach { device ->
                        LimanPanel(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = device.name,
                                        style = LimanType.Label,
                                        color = LimanColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    MonoLabel("${platformLabel(device.platform)} / ${deviceAddress(device)}")
                                }
                                Spacer(Modifier.width(LimanSpacing.x3))
                                LimanButton(
                                    text = if (state.sendingDeviceId == device.id) {
                                        "Gonderiliyor"
                                    } else {
                                        "Gonder"
                                    },
                                    onClick = { viewModel.send(device.id, payload) },
                                    enabled = state.sendingDeviceId == null && !payload.isEmpty,
                                    style = LimanButtonStyle.Inverted,
                                )
                            }
                            if (state.sendingDeviceId == device.id && state.progress != null) {
                                Spacer(Modifier.height(LimanSpacing.x2))
                                StatusLine(
                                    text = "Aktarim %${(state.progress!! * 100f).toInt()}",
                                    active = false,
                                )
                            }
                        }
                    }
                }
                val feedback = state.feedback
                if (feedback != null) {
                    StatusLine(
                        text = feedback.message,
                        active = !feedback.isError,
                        error = feedback.isError,
                        mono = false,
                    )
                }
                LimanButton(
                    text = "Kapat",
                    onClick = onDone,
                    enabled = state.sendingDeviceId == null,
                )
            }
        }
    }
}

@Composable
private fun PayloadPanel(
    payload: SharedPayload,
    modifier: Modifier = Modifier,
) {
    LimanPanel(modifier = modifier.fillMaxWidth()) {
        MonoLabel("Paylasilan icerik")
        Spacer(Modifier.height(LimanSpacing.x2))
        val error = payload.error
        if (error != null) {
            StatusLine(text = error, error = true, mono = false)
            Spacer(Modifier.height(LimanSpacing.x2))
        }
        val text = payload.text
        if (!text.isNullOrBlank()) {
            Text(
                text = text,
                style = LimanType.Body,
                color = LimanColors.TextPrimary,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(LimanSpacing.x2))
        }
        payload.files.forEach { file ->
            StatusLine(
                text = "${file.name} / ${formatBytes(file.sizeBytes ?: 0L)}",
                active = true,
            )
            Spacer(Modifier.height(LimanSpacing.x1))
        }
        if (payload.isEmpty && error == null) {
            Text(
                text = "Paylasilan icerik bos.",
                style = LimanType.Body,
                color = LimanColors.TextSecondary,
            )
        }
    }
}
