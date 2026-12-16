package dev.freovensh0.liman.presentation.adddevice

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.freovensh0.liman.companion.PairingSessionInfo
import dev.freovensh0.liman.platform.QrScannerPanel
import dev.freovensh0.liman.platform.encodeQrMatrix
import dev.freovensh0.liman.presentation.common.formatCountdown
import dev.freovensh0.liman.presentation.common.nowEpochMs
import dev.freovensh0.liman.ui.components.DotMatrixCode
import dev.freovensh0.liman.ui.components.Hairline
import dev.freovensh0.liman.ui.components.LimanButton
import dev.freovensh0.liman.ui.components.LimanButtonStyle
import dev.freovensh0.liman.ui.components.LimanIcons
import dev.freovensh0.liman.ui.components.LimanPanel
import dev.freovensh0.liman.ui.components.LimanScreenContainer
import dev.freovensh0.liman.ui.components.LimanTextField
import dev.freovensh0.liman.ui.components.LimanTopBar
import dev.freovensh0.liman.ui.components.MonoLabel
import dev.freovensh0.liman.ui.components.QrCodeView
import dev.freovensh0.liman.ui.components.SegmentedPills
import dev.freovensh0.liman.ui.components.StatusLine
import dev.freovensh0.liman.ui.theme.LimanColors
import dev.freovensh0.liman.ui.theme.LimanSpacing
import dev.freovensh0.liman.ui.theme.LimanType
import kotlinx.coroutines.delay
import org.koin.compose.viewmodel.koinViewModel

private val ModeLabels = listOf("Eslestir", "Kod gir", "SSH hedefi")

@Composable
fun AddDeviceScreen(
    onBack: () -> Unit,
    onDeviceSaved: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AddDeviceViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsState()
    LaunchedEffect(state.savedDeviceId) {
        val deviceId = state.savedDeviceId
        if (deviceId != null) {
            viewModel.consumeSavedDevice()
            onDeviceSaved(deviceId)
        }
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
            LimanTopBar(title = "Cihaz ekle", onBack = onBack)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = LimanSpacing.x4, bottom = LimanSpacing.x8),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Column(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                        SegmentedPills(
                            options = ModeLabels,
                            selectedIndex = state.mode.ordinal,
                            onSelect = { index -> viewModel.setMode(AddDeviceMode.entries[index]) },
                        )
                        Spacer(Modifier.height(LimanSpacing.x6))
                        when (state.mode) {
                            AddDeviceMode.Pair -> PairPanel(
                                state = state,
                                wide = wide,
                                onBeginPairing = viewModel::beginPairing,
                                onCancelPairing = viewModel::cancelPairing,
                            )
                            AddDeviceMode.Join -> JoinPanel(
                                state = state,
                                onHostChange = viewModel::updateJoinHost,
                                onPortChange = viewModel::updateJoinPort,
                                onCodeChange = viewModel::updateJoinCode,
                                onClaim = viewModel::claimPairing,
                                onScannedPayload = viewModel::applyScannedPayload,
                            )
                            AddDeviceMode.Ssh -> SshPanel(
                                state = state,
                                onNameChange = viewModel::updateSshName,
                                onHostChange = viewModel::updateSshHost,
                                onPortChange = viewModel::updateSshPort,
                                onUserChange = viewModel::updateSshUser,
                                onOpencodeUrlChange = viewModel::updateSshOpencodeUrl,
                                onSave = viewModel::saveSshDevice,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PairPanel(
    state: AddDeviceUiState,
    wide: Boolean,
    onBeginPairing: () -> Unit,
    onCancelPairing: () -> Unit,
) {
    LaunchedEffect(Unit) { onBeginPairing() }
    DisposableEffect(Unit) {
        onDispose { onCancelPairing() }
    }
    val session = state.pairingSession
    if (session == null) {
        LimanPanel(modifier = Modifier.fillMaxWidth()) {
            MonoLabel("Es cihaz eslestirme")
            Spacer(Modifier.height(LimanSpacing.x3))
            val pairingError = state.pairingError
            if (pairingError != null) {
                StatusLine(text = pairingError, error = true, mono = false)
            } else {
                StatusLine(text = "Kod hazirlaniyor", active = false)
            }
            Spacer(Modifier.height(LimanSpacing.x2))
            Text(
                text = "Eslestirme oturumu baslatiliyor. Bu cihazda eslestirme sunucusunun acik olmasi gerekir.",
                style = LimanType.Body,
                color = LimanColors.TextSecondary,
            )
        }
        return
    }
    val qrMatrix = remember(session.qrText) {
        runCatching { encodeQrMatrix(session.qrText) }.getOrDefault(emptyList())
    }
    if (wide) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LimanSpacing.x6),
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                PairingCodeSection(session = session, onBeginPairing = onBeginPairing)
                Spacer(Modifier.height(LimanSpacing.x4))
                PairingAddressesSection(session = session)
                Spacer(Modifier.height(LimanSpacing.x4))
                PairingHint()
            }
            Column(modifier = Modifier.width(280.dp)) {
                QrCard(matrix = qrMatrix)
            }
        }
    } else {
        Column(modifier = Modifier.fillMaxWidth()) {
            PairingCodeSection(session = session, onBeginPairing = onBeginPairing)
            Spacer(Modifier.height(LimanSpacing.x4))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                QrCard(matrix = qrMatrix, modifier = Modifier.widthIn(max = 260.dp).fillMaxWidth())
            }
            Spacer(Modifier.height(LimanSpacing.x4))
            PairingAddressesSection(session = session)
            Spacer(Modifier.height(LimanSpacing.x4))
            PairingHint()
        }
    }
}

@Composable
private fun PairingCodeSection(
    session: PairingSessionInfo,
    onBeginPairing: () -> Unit,
) {
    var nowMs by remember(session.expiresAtEpochMs) { mutableStateOf(nowEpochMs()) }
    LaunchedEffect(session.expiresAtEpochMs) {
        while (true) {
            val current = nowEpochMs()
            nowMs = current
            if (current >= session.expiresAtEpochMs) break
            delay(1_000L)
        }
    }
    val remainingSeconds = ((session.expiresAtEpochMs - nowMs).coerceAtLeast(0L) / 1000L).toInt()
    val expired = remainingSeconds <= 0
    LimanPanel(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MonoLabel("Eslestirme kodu")
            MonoLabel(
                text = if (expired) "Suresi doldu" else "Kalan ${formatCountdown(remainingSeconds)}",
                color = if (expired) LimanColors.Signal else LimanColors.TextSecondary,
            )
        }
        Spacer(Modifier.height(LimanSpacing.x4))
        DotMatrixCode(
            code = session.code,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(5.4f),
        )
        Spacer(Modifier.height(LimanSpacing.x4))
        Hairline(Modifier.fillMaxWidth())
        Spacer(Modifier.height(LimanSpacing.x3))
        if (expired) {
            StatusLine(
                text = "Kodun suresi doldu. Yeni kod olusturun.",
                error = true,
                mono = false,
            )
            Spacer(Modifier.height(LimanSpacing.x3))
        }
        LimanButton(
            text = "Yeni kod",
            onClick = onBeginPairing,
            style = if (expired) LimanButtonStyle.Inverted else LimanButtonStyle.Idle,
            icon = LimanIcons.Refresh,
        )
    }
}

@Composable
private fun PairingAddressesSection(session: PairingSessionInfo) {
    LimanPanel(modifier = Modifier.fillMaxWidth()) {
        MonoLabel("Adresler")
        Spacer(Modifier.height(LimanSpacing.x2))
        if (session.hosts.isEmpty()) {
            Text(
                text = "Ag adresi bulunamadi",
                style = LimanType.Label,
                color = LimanColors.TextSecondary,
            )
        } else {
            session.hosts.forEachIndexed { index, host ->
                Text(
                    text = "$host:${session.port}",
                    style = LimanType.Label,
                    color = LimanColors.TextPrimary,
                )
                if (index != session.hosts.lastIndex) {
                    Spacer(Modifier.height(LimanSpacing.x1))
                }
            }
        }
    }
}

@Composable
private fun PairingHint() {
    Text(
        text = "Diger cihazda Liman > Cihaz ekle > Kod gir > QR tara veya adresi elle gir.",
        style = LimanType.Body,
        color = LimanColors.TextSecondary,
    )
}

@Composable
private fun QrCard(
    matrix: List<BooleanArray>,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White)
                .padding(8.dp),
        ) {
            if (matrix.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "QR kod uretilemedi",
                        style = LimanType.Label,
                        color = Color.Black,
                    )
                }
            } else {
                QrCodeView(
                    matrix = matrix,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f),
                )
            }
        }
        Spacer(Modifier.height(LimanSpacing.x2))
        MonoLabel("QR kodu taratin")
    }
}

@Composable
private fun JoinPanel(
    state: AddDeviceUiState,
    onHostChange: (String) -> Unit,
    onPortChange: (String) -> Unit,
    onCodeChange: (String) -> Unit,
    onClaim: () -> Unit,
    onScannedPayload: (String) -> Boolean,
) {
    var scannerVisible by rememberSaveable { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth()) {
        if (scannerVisible) {
            QrScannerPanel(
                onScanned = { raw ->
                    scannerVisible = false
                    onScannedPayload(raw)
                },
                onCancel = { scannerVisible = false },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp),
            )
            Spacer(Modifier.height(LimanSpacing.x3))
            Text(
                text = "QR kod okunmazsa adresi ve 6 haneli kodu elle girebilirsiniz.",
                style = LimanType.Body,
                color = LimanColors.TextSecondary,
            )
            return@Column
        }
        Text(
            text = "Karsi cihazdaki 6 haneli kodu ve adresi girin veya QR kodu tarayin.",
            style = LimanType.Body,
            color = LimanColors.TextSecondary,
        )
        Spacer(Modifier.height(LimanSpacing.x4))
        LimanButton(
            text = "QR tara",
            onClick = { scannerVisible = true },
            style = LimanButtonStyle.Idle,
            enabled = !state.claimInProgress,
        )
        Spacer(Modifier.height(LimanSpacing.x4))
        LimanTextField(
            value = state.joinHost,
            onValueChange = onHostChange,
            label = "Hedef adresi",
            placeholder = "100.x.x.x",
            enabled = !state.claimInProgress,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        )
        Spacer(Modifier.height(LimanSpacing.x4))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LimanSpacing.x3),
        ) {
            LimanTextField(
                value = state.joinPort,
                onValueChange = onPortChange,
                label = "Port",
                placeholder = "47800",
                enabled = !state.claimInProgress,
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            LimanTextField(
                value = state.joinCode,
                onValueChange = onCodeChange,
                label = "6 haneli kod",
                placeholder = "000000",
                enabled = !state.claimInProgress,
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        }
        if (state.claimError != null) {
            Spacer(Modifier.height(LimanSpacing.x3))
            StatusLine(text = state.claimError, error = true, mono = false)
        }
        Spacer(Modifier.height(LimanSpacing.x6))
        Row(verticalAlignment = Alignment.CenterVertically) {
            LimanButton(
                text = if (state.claimInProgress) "Eslestiriliyor" else "Eslestir",
                onClick = onClaim,
                style = LimanButtonStyle.Inverted,
                enabled = !state.claimInProgress,
                icon = LimanIcons.Link,
            )
            if (state.claimInProgress) {
                Spacer(Modifier.width(LimanSpacing.x4))
                StatusLine(text = "Baglanti kuruluyor", active = false)
            }
        }
    }
}

@Composable
private fun SshPanel(
    state: AddDeviceUiState,
    onNameChange: (String) -> Unit,
    onHostChange: (String) -> Unit,
    onPortChange: (String) -> Unit,
    onUserChange: (String) -> Unit,
    onOpencodeUrlChange: (String) -> Unit,
    onSave: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "SSH hedefi icin adres ve kullanici bilgilerini girin.",
            style = LimanType.Body,
            color = LimanColors.TextSecondary,
        )
        Spacer(Modifier.height(LimanSpacing.x4))
        LimanTextField(
            value = state.sshName,
            onValueChange = onNameChange,
            label = "Cihaz adi",
            placeholder = "VPS",
            enabled = !state.sshSaving,
        )
        Spacer(Modifier.height(LimanSpacing.x4))
        LimanTextField(
            value = state.sshHost,
            onValueChange = onHostChange,
            label = "SSH adresi",
            placeholder = "100.x.x.x veya alan adi",
            enabled = !state.sshSaving,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        )
        Spacer(Modifier.height(LimanSpacing.x4))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LimanSpacing.x3),
        ) {
            LimanTextField(
                value = state.sshPort,
                onValueChange = onPortChange,
                label = "SSH portu",
                placeholder = "22",
                enabled = !state.sshSaving,
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            LimanTextField(
                value = state.sshUser,
                onValueChange = onUserChange,
                label = "Kullanici",
                placeholder = "deploy",
                enabled = !state.sshSaving,
                modifier = Modifier.weight(1.4f),
            )
        }
        Spacer(Modifier.height(LimanSpacing.x4))
        LimanTextField(
            value = state.sshOpencodeUrl,
            onValueChange = onOpencodeUrlChange,
            label = "OpenCode adresi (istege bagli)",
            placeholder = "http://100.x.x.x:4096",
            enabled = !state.sshSaving,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        )
        if (state.sshError != null) {
            Spacer(Modifier.height(LimanSpacing.x3))
            StatusLine(text = state.sshError, error = true, mono = false)
        }
        Spacer(Modifier.height(LimanSpacing.x6))
        LimanButton(
            text = if (state.sshSaving) "Kaydediliyor" else "Hedefi kaydet",
            onClick = onSave,
            style = LimanButtonStyle.Inverted,
            enabled = !state.sshSaving,
            icon = LimanIcons.Plus,
        )
    }
}
