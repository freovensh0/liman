package dev.freovensh0.liman.presentation.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.freovensh0.liman.core.model.Device
import dev.freovensh0.liman.core.model.DeviceKind
import dev.freovensh0.liman.core.model.TransferRecord
import dev.freovensh0.liman.core.model.TransferStatus
import dev.freovensh0.liman.platform.openInBrowser
import dev.freovensh0.liman.platform.rememberFilePicker
import dev.freovensh0.liman.presentation.common.deviceAddress
import dev.freovensh0.liman.presentation.common.deviceKindLabel
import dev.freovensh0.liman.presentation.common.formatBytes
import dev.freovensh0.liman.presentation.common.formatTimestamp
import dev.freovensh0.liman.presentation.common.normalizeHttpUrl
import dev.freovensh0.liman.presentation.common.platformLabel
import dev.freovensh0.liman.presentation.common.transferDirectionLabel
import dev.freovensh0.liman.presentation.common.transferKindLabel
import dev.freovensh0.liman.presentation.common.transferStatusLabel
import dev.freovensh0.liman.ui.components.FlatProgressBar
import dev.freovensh0.liman.ui.components.Hairline
import dev.freovensh0.liman.ui.components.LimanButton
import dev.freovensh0.liman.ui.components.LimanButtonStyle
import dev.freovensh0.liman.ui.components.LimanIcons
import dev.freovensh0.liman.ui.components.LimanPanel
import dev.freovensh0.liman.ui.components.LimanScreenContainer
import dev.freovensh0.liman.ui.components.LimanTextField
import dev.freovensh0.liman.ui.components.LimanTopBar
import dev.freovensh0.liman.ui.components.MonoLabel
import dev.freovensh0.liman.ui.components.StatusDot
import dev.freovensh0.liman.ui.components.StatusLine
import dev.freovensh0.liman.ui.theme.LimanColors
import dev.freovensh0.liman.ui.theme.LimanSpacing
import dev.freovensh0.liman.ui.theme.LimanType
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun DeviceDetailScreen(
    deviceId: String,
    onBack: () -> Unit,
    onOpenWeb: (Device, String) -> Unit,
    onOpenTerminal: () -> Unit,
    onOpenSftp: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DeviceDetailViewModel = koinViewModel(
        key = "device-detail-$deviceId",
        parameters = { parametersOf(deviceId) },
    ),
) {
    val state by viewModel.state.collectAsState()
    val pickFiles = rememberFilePicker { files -> viewModel.sendFiles(files) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    val device = state.device

    LaunchedEffect(state.deleted) {
        if (state.deleted) onBack()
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
                    state.loading -> "Cihaz"
                    device != null -> device.name
                    else -> "Cihaz bulunamadi"
                },
                subtitle = device?.let {
                    "${deviceKindLabel(it.kind)} / ${platformLabel(it.platform)} / ${deviceAddress(it)}"
                },
                onBack = onBack,
            )
            when {
                state.loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(top = LimanSpacing.x6),
                    ) {
                        StatusLine(text = "Cihaz yukleniyor", active = false)
                    }
                }
                device == null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(top = LimanSpacing.x4),
                    ) {
                        LimanPanel(modifier = Modifier.fillMaxWidth()) {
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
                }
                else -> {
                    DeviceDetailBody(
                        device = device,
                        state = state,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        onRefresh = viewModel::refresh,
                        onDeleteClick = { showDeleteDialog = true },
                        onOpencodeDraftChange = viewModel::updateOpencodeDraft,
                        onSaveOpencode = viewModel::saveOpencodeUrl,
                        onOpenWeb = { url -> onOpenWeb(device, url) },
                        onOpenBrowser = { url -> openInBrowser(url) },
                        onSendClipboard = viewModel::sendClipboard,
                        onPullClipboard = viewModel::pullClipboard,
                        onPickFiles = { pickFiles() },
                        onRetryFailedFiles = viewModel::retryFailedFiles,
                        onRetryTransfer = viewModel::retryTransfer,
                        onOpenTerminal = onOpenTerminal,
                        onOpenSftp = onOpenSftp,
                    )
                }
            }
        }
    }

    if (showDeleteDialog && device != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = LimanColors.Panel,
            shape = RoundedCornerShape(8.dp),
            tonalElevation = 0.dp,
            titleContentColor = LimanColors.TextPrimary,
            textContentColor = LimanColors.TextSecondary,
            title = {
                Text(
                    text = "Cihazi sil",
                    style = LimanType.Title,
                    color = LimanColors.TextPrimary,
                )
            },
            text = {
                Text(
                    text = "${device.name} kayitlardan kaldirilacak. Bu islem geri alinamaz.",
                    style = LimanType.Body,
                    color = LimanColors.TextSecondary,
                )
            },
            confirmButton = {
                LimanButton(
                    text = "Sil",
                    onClick = {
                        showDeleteDialog = false
                        viewModel.deleteDevice()
                    },
                    style = LimanButtonStyle.Signal,
                    icon = LimanIcons.Trash,
                )
            },
            dismissButton = {
                LimanButton(
                    text = "Vazgec",
                    onClick = { showDeleteDialog = false },
                    style = LimanButtonStyle.Idle,
                )
            },
        )
    }
}

@Composable
private fun DeviceDetailBody(
    device: Device,
    state: DeviceDetailUiState,
    modifier: Modifier = Modifier,
    onRefresh: () -> Unit,
    onDeleteClick: () -> Unit,
    onOpencodeDraftChange: (String) -> Unit,
    onSaveOpencode: () -> Unit,
    onOpenWeb: (String) -> Unit,
    onOpenBrowser: (String) -> Unit,
    onSendClipboard: () -> Unit,
    onPullClipboard: () -> Unit,
    onPickFiles: () -> Unit,
    onRetryFailedFiles: () -> Unit,
    onRetryTransfer: (TransferRecord) -> Unit,
    onOpenTerminal: () -> Unit,
    onOpenSftp: () -> Unit,
) {
    val isCompanion = device.kind == DeviceKind.COMPANION
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(top = LimanSpacing.x4, bottom = LimanSpacing.x8),
    ) {
        item(key = "header-actions") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = LimanSpacing.x4),
            ) {
                val lastSeen = device.lastSeenAt
                StatusLine(
                    text = if (lastSeen == null) {
                        "Henuz gorulmedi"
                    } else {
                        "Son gorulme ${formatTimestamp(lastSeen)}"
                    },
                    active = lastSeen != null,
                )
                Spacer(Modifier.height(LimanSpacing.x3))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(LimanSpacing.x2),
                    verticalArrangement = Arrangement.spacedBy(LimanSpacing.x2),
                ) {
                    if (isCompanion) {
                        LimanButton(
                            text = if (state.refreshing) "Yenileniyor" else "Bilgiyi yenile",
                            onClick = onRefresh,
                            enabled = !state.refreshing && !state.deleting,
                            icon = LimanIcons.Refresh,
                        )
                    }
                    LimanButton(
                        text = "Sil",
                        onClick = onDeleteClick,
                        enabled = !state.deleting,
                        style = LimanButtonStyle.Signal,
                        icon = LimanIcons.Trash,
                    )
                }
                FeedbackLine(state.headerFeedback)
            }
        }

        if (device.kind == DeviceKind.SSH) {
            item(key = "ssh-info") {
                SshInfoPanel(
                    device = device,
                    onOpenTerminal = onOpenTerminal,
                    onOpenSftp = onOpenSftp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = LimanSpacing.x4),
                )
            }
        } else if (isCompanion) {
            item(key = "companion-terminal") {
                CompanionTerminalPanel(
                    onOpenTerminal = onOpenTerminal,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = LimanSpacing.x4),
                )
            }
        }

        item(key = "opencode") {
            OpencodePanel(
                device = device,
                state = state,
                onDraftChange = onOpencodeDraftChange,
                onSave = onSaveOpencode,
                onOpenWeb = onOpenWeb,
                onOpenBrowser = onOpenBrowser,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = LimanSpacing.x4),
            )
        }

        if (isCompanion) {
            item(key = "clipboard") {
                ClipboardPanel(
                    state = state,
                    onSend = onSendClipboard,
                    onPull = onPullClipboard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = LimanSpacing.x4),
                )
            }
            item(key = "files") {
                FilesPanel(
                    state = state,
                    onPickFiles = onPickFiles,
                    onRetryFailedFiles = onRetryFailedFiles,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = LimanSpacing.x4),
                )
            }
        }

        item(key = "transfers-header") {
            MonoLabel("Aktarim gecmisi")
            if (state.transfers.isEmpty()) {
                Spacer(Modifier.height(LimanSpacing.x2))
                Text(
                    text = "Henuz aktarim yok.",
                    style = LimanType.Body,
                    color = LimanColors.TextSecondary,
                )
            } else {
                Spacer(Modifier.height(LimanSpacing.x1))
            }
        }
        items(
            items = state.transfers,
            key = { record -> record.id },
            contentType = { "transfer" },
        ) { record ->
            TransferRow(
                record = record,
                onRetry = { onRetryTransfer(record) },
            )
        }
    }
}

@Composable
private fun CompanionTerminalPanel(
    onOpenTerminal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LimanPanel(modifier = modifier) {
        MonoLabel("Terminal")
        Spacer(Modifier.height(LimanSpacing.x2))
        Text(
            text = "Cihazin komut satirini uygulama icinde ac. Ek SSH ayari gerekmez.",
            style = LimanType.Body,
            color = LimanColors.TextSecondary,
        )
        Spacer(Modifier.height(LimanSpacing.x4))
        LimanButton(
            text = "Terminali ac",
            onClick = onOpenTerminal,
            style = LimanButtonStyle.Inverted,
        )
    }
}

@Composable
private fun SshInfoPanel(
    device: Device,
    onOpenTerminal: () -> Unit,
    onOpenSftp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LimanPanel(modifier = modifier) {
        MonoLabel("SSH hedefi")
        Spacer(Modifier.height(LimanSpacing.x3))
        Text(
            text = "${device.sshUser ?: "-"}@${device.host}:${device.sshPort ?: 22}",
            style = LimanType.Body,
            color = LimanColors.TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(LimanSpacing.x2))
        Text(
            text = "Baglanti ~/.ssh anahtarlariyla kurulur.",
            style = LimanType.Body,
            color = LimanColors.TextSecondary,
        )
        Spacer(Modifier.height(LimanSpacing.x4))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(LimanSpacing.x2),
            verticalArrangement = Arrangement.spacedBy(LimanSpacing.x2),
        ) {
            LimanButton(
                text = "Terminal",
                onClick = onOpenTerminal,
                style = LimanButtonStyle.Inverted,
            )
            LimanButton(
                text = "SFTP dosyalari",
                onClick = onOpenSftp,
                icon = LimanIcons.Folder,
            )
        }
    }
}

@Composable
private fun OpencodePanel(
    device: Device,
    state: DeviceDetailUiState,
    onDraftChange: (String) -> Unit,
    onSave: () -> Unit,
    onOpenWeb: (String) -> Unit,
    onOpenBrowser: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val savedUrl = device.opencodeUrl?.trim().orEmpty()
    val normalized = if (savedUrl.isEmpty()) "" else normalizeHttpUrl(savedUrl)
    LimanPanel(modifier = modifier) {
        MonoLabel("OpenCode")
        Spacer(Modifier.height(LimanSpacing.x2))
        Text(
            text = "Cihazdaki OpenCode web arayuzunun adresi.",
            style = LimanType.Body,
            color = LimanColors.TextSecondary,
        )
        Spacer(Modifier.height(LimanSpacing.x4))
        LimanTextField(
            value = state.opencodeDraft,
            onValueChange = onDraftChange,
            label = "Adres",
            placeholder = "http://100.x.x.x:4096",
            enabled = !state.urlSaving,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        )
        Spacer(Modifier.height(LimanSpacing.x3))
        LimanButton(
            text = if (state.urlSaving) "Kaydediliyor" else "Kaydet",
            onClick = onSave,
            enabled = !state.urlSaving,
        )
        FeedbackLine(state.urlFeedback)
        if (normalized.isNotEmpty()) {
            Spacer(Modifier.height(LimanSpacing.x4))
            Hairline(Modifier.fillMaxWidth())
            Spacer(Modifier.height(LimanSpacing.x3))
            MonoLabel("Kayitli adres")
            Spacer(Modifier.height(LimanSpacing.x1))
            Text(
                text = normalized,
                style = LimanType.Body,
                color = LimanColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(LimanSpacing.x3))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(LimanSpacing.x2),
                verticalArrangement = Arrangement.spacedBy(LimanSpacing.x2),
            ) {
                LimanButton(
                    text = "WebView'da ac",
                    onClick = { onOpenWeb(normalized) },
                    style = LimanButtonStyle.Inverted,
                    icon = LimanIcons.Globe,
                )
                LimanButton(
                    text = "Tarayicida ac",
                    onClick = { onOpenBrowser(normalized) },
                    icon = LimanIcons.Link,
                )
            }
        }
    }
}

@Composable
private fun ClipboardPanel(
    state: DeviceDetailUiState,
    onSend: () -> Unit,
    onPull: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LimanPanel(modifier = modifier) {
        MonoLabel("Pano")
        Spacer(Modifier.height(LimanSpacing.x2))
        Text(
            text = "Metin ve gorsel pano desteklenir.",
            style = LimanType.Body,
            color = LimanColors.TextSecondary,
        )
        Spacer(Modifier.height(LimanSpacing.x4))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(LimanSpacing.x2),
            verticalArrangement = Arrangement.spacedBy(LimanSpacing.x2),
        ) {
            LimanButton(
                text = "Panoyu gonder",
                onClick = onSend,
                enabled = !state.clipboardBusy,
                icon = LimanIcons.Send,
            )
            LimanButton(
                text = "Panoyu al",
                onClick = onPull,
                enabled = !state.clipboardBusy,
                icon = LimanIcons.Receive,
            )
        }
        if (state.clipboardBusy) {
            Spacer(Modifier.height(LimanSpacing.x3))
            StatusLine(text = "Pano aktariliyor", active = false)
        }
        FeedbackLine(state.clipboardFeedback)
    }
}

@Composable
private fun FilesPanel(
    state: DeviceDetailUiState,
    onPickFiles: () -> Unit,
    onRetryFailedFiles: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LimanPanel(modifier = modifier) {
        MonoLabel("Dosyalar")
        Spacer(Modifier.height(LimanSpacing.x2))
        Text(
            text = "Dosyalar karsi cihaza sirayla gonderilir.",
            style = LimanType.Body,
            color = LimanColors.TextSecondary,
        )
        Spacer(Modifier.height(LimanSpacing.x4))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(LimanSpacing.x2),
            verticalArrangement = Arrangement.spacedBy(LimanSpacing.x2),
        ) {
            LimanButton(
                text = if (state.filesBusy) "Gonderiliyor" else "Dosya gonder",
                onClick = onPickFiles,
                enabled = !state.filesBusy,
                icon = LimanIcons.Folder,
            )
            if (!state.filesBusy && state.fileProgress.any { it.status == FileTransferUi.FileTransferStatus.Failed }) {
                LimanButton(
                    text = "Basarisizlari tekrar dene",
                    onClick = onRetryFailedFiles,
                    style = LimanButtonStyle.Inverted,
                )
            }
        }
        if (state.filesBusy) {
            Spacer(Modifier.height(LimanSpacing.x3))
            StatusLine(text = "Dosya aktarimi suruyor", active = false)
        }
        if (state.fileProgress.isNotEmpty()) {
            Spacer(Modifier.height(LimanSpacing.x4))
            state.fileProgress.forEachIndexed { index, file ->
                if (index > 0) Spacer(Modifier.height(LimanSpacing.x4))
                FileProgressRow(file = file)
            }
        }
        FeedbackLine(state.filesFeedback)
    }
}

@Composable
private fun FileProgressRow(file: FileTransferUi) {
    val failed = file.status == FileTransferUi.FileTransferStatus.Failed
    val done = file.status == FileTransferUi.FileTransferStatus.Done
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = file.name,
                style = LimanType.Label,
                color = LimanColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(LimanSpacing.x2))
            MonoLabel(
                text = when {
                    failed -> "Hata"
                    done -> "Gonderildi"
                    file.percent != null -> "%${file.percent}"
                    else -> "Gonderiliyor"
                },
                color = if (failed) LimanColors.Signal else LimanColors.TextSecondary,
            )
        }
        Spacer(Modifier.height(LimanSpacing.x2))
        FlatProgressBar(
            fraction = when {
                done -> 1f
                else -> file.fraction ?: 0f
            },
        )
        Spacer(Modifier.height(LimanSpacing.x1))
        val sent = formatBytes(file.sentBytes)
        val total = file.totalBytes
        MonoLabel(
            text = if (total != null) "$sent / ${formatBytes(total)}" else sent,
        )
        if (failed && file.error != null) {
            Spacer(Modifier.height(LimanSpacing.x1))
            Text(
                text = file.error,
                style = LimanType.Label,
                color = LimanColors.Signal,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TransferRow(
    record: TransferRecord,
    onRetry: () -> Unit,
) {
    val failed = record.status == TransferStatus.FAILED
    val completed = record.status == TransferStatus.COMPLETED
    Column(modifier = Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(LimanSpacing.x3))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusDot(active = completed, error = failed)
            Spacer(Modifier.width(LimanSpacing.x3))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.displayName.ifBlank { transferKindLabel(record.kind) },
                    style = LimanType.Label,
                    color = LimanColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                MonoLabel(
                    text = "${transferDirectionLabel(record.direction)} / ${transferKindLabel(record.kind)} / " +
                        "${formatBytes(record.byteCount)} / ${formatTimestamp(record.createdAt)}",
                )
            }
            Spacer(Modifier.width(LimanSpacing.x2))
            MonoLabel(
                text = transferStatusLabel(record.status),
                color = if (failed) LimanColors.Signal else LimanColors.TextSecondary,
            )
        }
        if (failed) {
            Spacer(Modifier.height(LimanSpacing.x2))
            LimanButton(
                text = "Tekrar dene",
                onClick = onRetry,
                horizontalPadding = 14.dp,
            )
        }
        Spacer(Modifier.height(LimanSpacing.x3))
        Hairline(Modifier.fillMaxWidth())
    }
}

@Composable
private fun FeedbackLine(feedback: ActionFeedback?) {
    if (feedback == null) return
    Spacer(Modifier.height(LimanSpacing.x3))
    StatusLine(
        text = feedback.message,
        active = !feedback.isError,
        error = feedback.isError,
        mono = false,
    )
}
