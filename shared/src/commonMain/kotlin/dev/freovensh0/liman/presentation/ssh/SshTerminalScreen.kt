package dev.freovensh0.liman.presentation.ssh

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.freovensh0.liman.core.model.DeviceKind
import dev.freovensh0.liman.presentation.common.deviceAddress
import dev.freovensh0.liman.ui.components.LimanButton
import dev.freovensh0.liman.ui.components.LimanButtonStyle
import dev.freovensh0.liman.ui.components.LimanIcons
import dev.freovensh0.liman.ui.components.LimanPanel
import dev.freovensh0.liman.ui.components.LimanScreenContainer
import dev.freovensh0.liman.ui.components.LimanTextField
import dev.freovensh0.liman.ui.components.LimanTopBar
import dev.freovensh0.liman.ui.components.MonoLabel
import dev.freovensh0.liman.ui.components.StatusLine
import dev.freovensh0.liman.ui.theme.LimanColors
import dev.freovensh0.liman.ui.theme.LimanSpacing
import dev.freovensh0.liman.ui.theme.LimanType
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun SshTerminalScreen(
    deviceId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SshTerminalViewModel = koinViewModel(
        key = "ssh-terminal-$deviceId",
        parameters = { parametersOf(deviceId) },
    ),
) {
    val state by viewModel.state.collectAsState()
    DisposableEffect(viewModel) {
        onDispose { viewModel.disconnect() }
    }
    LaunchedEffect(viewModel, state.device?.id) {
        viewModel.onScreenShown()
    }
    LimanScreenContainer(modifier = modifier) {
        val wide = maxWidth >= 760.dp
        val horizontalPadding = if (wide) LimanSpacing.x8 else LimanSpacing.x4
        Column(
            modifier = Modifier
                .widthIn(max = 1100.dp)
                .fillMaxWidth()
                .fillMaxHeight()
                .align(Alignment.TopCenter)
                .padding(horizontal = horizontalPadding),
        ) {
            LimanTopBar(
                title = when {
                    state.loadingDevice -> "Terminal"
                    state.device != null -> state.device?.name.orEmpty()
                    else -> "Cihaz bulunamadi"
                },
                subtitle = state.device?.let { device ->
                    val kind = if (device.kind == DeviceKind.COMPANION) "Cihaz terminali" else "SSH terminali"
                    "${deviceAddress(device)} / $kind"
                },
                onBack = onBack,
            )
            when {
                state.loadingDevice -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(top = LimanSpacing.x6),
                    ) {
                        StatusLine(text = "Cihaz yukleniyor", active = false)
                    }
                }
                state.device == null -> {
                    MissingDevicePanel(
                        onBack = onBack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(top = LimanSpacing.x4),
                    )
                }
                else -> {
                    TerminalBody(
                        state = state,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        onComposerChange = viewModel::updateComposer,
                        onSend = viewModel::send,
                        onSendRaw = viewModel::sendRaw,
                        onClear = viewModel::clearOutput,
                        onReconnect = viewModel::reconnect,
                    )
                }
            }
        }
    }
}

@Composable
private fun MissingDevicePanel(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LimanPanel(modifier = modifier) {
        MonoLabel("Cihaz bulunamadi")
        Spacer(Modifier.height(LimanSpacing.x2))
        Text(
            text = "Bu cihaz kaldirilmis olabilir veya kaydi bulunamadi.",
            style = LimanType.Body,
            color = LimanColors.TextSecondary,
        )
        Spacer(Modifier.height(LimanSpacing.x4))
        LimanButton(
            text = "Geri don",
            onClick = onBack,
            style = LimanButtonStyle.Inverted,
            icon = LimanIcons.ArrowBack,
        )
    }
}

@Composable
private fun TerminalBody(
    state: SshTerminalUiState,
    onComposerChange: (String) -> Unit,
    onSend: () -> Unit,
    onSendRaw: (String) -> Unit,
    onClear: () -> Unit,
    onReconnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val connected = state.status == SshTerminalStatus.Connected
    val isCompanion = state.device?.kind == DeviceKind.COMPANION
    val canRetry = state.status == SshTerminalStatus.Error || state.status == SshTerminalStatus.Closed
    Column(modifier = modifier.padding(top = LimanSpacing.x3)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusLine(
                text = statusText(state),
                modifier = Modifier.weight(1f),
                active = connected,
                error = state.status == SshTerminalStatus.Error,
            )
            if (canRetry) {
                Spacer(Modifier.width(LimanSpacing.x2))
                LimanButton(
                    text = "Yeniden baglan",
                    onClick = onReconnect,
                    style = LimanButtonStyle.Inverted,
                    horizontalPadding = 14.dp,
                )
            }
        }
        Spacer(Modifier.height(LimanSpacing.x3))
        TerminalOutput(
            text = state.output,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        )
        Spacer(Modifier.height(LimanSpacing.x3))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(LimanSpacing.x2),
            verticalArrangement = Arrangement.spacedBy(LimanSpacing.x2),
        ) {
            if (!isCompanion) {
                LimanButton(
                    text = "Ctrl+C",
                    onClick = { onSendRaw("\u0003") },
                    enabled = connected,
                    horizontalPadding = 14.dp,
                )
                LimanButton(
                    text = "Tab",
                    onClick = { onSendRaw("\t") },
                    enabled = connected,
                    horizontalPadding = 14.dp,
                )
            }
            LimanButton(
                text = "Temizle",
                onClick = onClear,
                enabled = state.output.isNotEmpty(),
                horizontalPadding = 14.dp,
            )
        }
        Spacer(Modifier.height(LimanSpacing.x2))
        Row(verticalAlignment = Alignment.Bottom) {
            LimanTextField(
                value = state.composer,
                onValueChange = onComposerChange,
                label = "Komut",
                modifier = Modifier.weight(1f),
                placeholder = "Komut yaz",
                enabled = connected && !state.shellBusy,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSend() }),
            )
            Spacer(Modifier.width(LimanSpacing.x2))
            LimanButton(
                text = if (state.shellBusy) "Calisiyor" else "Gonder",
                onClick = onSend,
                enabled = connected && state.composer.isNotEmpty() && !state.shellBusy,
                style = LimanButtonStyle.Inverted,
                icon = LimanIcons.Send,
                horizontalPadding = 16.dp,
            )
        }
        Spacer(Modifier.height(LimanSpacing.x2))
    }
}

@Composable
private fun TerminalOutput(
    text: String,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    LaunchedEffect(text) {
        withFrameNanos { }
        scrollState.scrollTo(Int.MAX_VALUE)
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(LimanColors.Background)
            .border(1.dp, LimanColors.Hairline, RoundedCornerShape(8.dp))
            .padding(horizontal = LimanSpacing.x3, vertical = LimanSpacing.x2),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState),
        ) {
            if (text.isEmpty()) {
                Text(
                    text = "Baglanti kurulunca terminal ciktisi burada gorunur.",
                    style = terminalStyle,
                    color = LimanColors.TextSecondary,
                )
            } else {
                SelectionContainer {
                    Text(
                        text = text,
                        style = terminalStyle,
                        color = LimanColors.TextPrimary,
                    )
                }
            }
        }
    }
}

private val terminalStyle = LimanType.MonoLabel.copy(
    fontFamily = FontFamily.Monospace,
    fontSize = 13.sp,
    lineHeight = 18.sp,
    letterSpacing = 0.sp,
)

private fun statusText(state: SshTerminalUiState): String = when (state.status) {
    SshTerminalStatus.Loading -> "Hazirlaniyor"
    SshTerminalStatus.Connecting -> "Baglaniyor"
    SshTerminalStatus.Connected -> "Bagli"
    SshTerminalStatus.Closed -> state.error ?: "Oturum kapandi"
    SshTerminalStatus.Error -> state.error ?: "Baglanti hatasi"
}
