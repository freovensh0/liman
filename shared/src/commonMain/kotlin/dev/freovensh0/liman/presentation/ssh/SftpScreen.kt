package dev.freovensh0.liman.presentation.ssh

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.freovensh0.liman.presentation.common.deviceAddress
import dev.freovensh0.liman.presentation.common.formatBytes
import dev.freovensh0.liman.presentation.common.formatTimestamp
import dev.freovensh0.liman.platform.rememberFilePicker
import dev.freovensh0.liman.ssh.SftpEntry
import dev.freovensh0.liman.ssh.sftpDisplayPath
import dev.freovensh0.liman.ui.components.FlatProgressBar
import dev.freovensh0.liman.ui.components.Hairline
import dev.freovensh0.liman.ui.components.LimanButton
import dev.freovensh0.liman.ui.components.LimanButtonStyle
import dev.freovensh0.liman.ui.components.LimanIconButton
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
fun SftpScreen(
    deviceId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SftpViewModel = koinViewModel(
        key = "ssh-sftp-$deviceId",
        parameters = { parametersOf(deviceId) },
    ),
) {
    val state by viewModel.state.collectAsState()
    val pickFiles = rememberFilePicker { files -> viewModel.upload(files) }
    var pendingDelete by remember { mutableStateOf<SftpEntry?>(null) }
    var showMkdir by remember { mutableStateOf(false) }
    var folderName by remember { mutableStateOf("") }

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
                    state.loadingDevice -> "SFTP"
                    state.device != null -> state.device?.name.orEmpty()
                    else -> "Cihaz bulunamadi"
                },
                subtitle = state.device?.let { device ->
                    "${deviceAddress(device)} / SFTP dosyalari"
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
                    LimanPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(top = LimanSpacing.x4),
                    ) {
                        MonoLabel("Cihaz bulunamadi")
                        Spacer(Modifier.height(LimanSpacing.x2))
                        Text(
                            text = "Bu SSH hedefi kaldirilmis olabilir veya kaydi bulunamadi.",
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
                else -> {
                    SftpBody(
                        state = state,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        onRefresh = viewModel::refresh,
                        onUp = viewModel::goUp,
                        onOpen = viewModel::open,
                        onDownload = viewModel::download,
                        onDelete = { entry -> pendingDelete = entry },
                        onPickFiles = { pickFiles() },
                        onCreateFolder = { showMkdir = true },
                        onReconnect = viewModel::reconnect,
                    )
                }
            }
        }
    }

    if (showMkdir) {
        AlertDialog(
            onDismissRequest = { showMkdir = false },
            containerColor = LimanColors.Panel,
            shape = RoundedCornerShape(8.dp),
            tonalElevation = 0.dp,
            titleContentColor = LimanColors.TextPrimary,
            textContentColor = LimanColors.TextSecondary,
            title = {
                Text(
                    text = "Klasor olustur",
                    style = LimanType.Title,
                    color = LimanColors.TextPrimary,
                )
            },
            text = {
                LimanTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    label = "Klasor adi",
                    placeholder = "yeni-klasor",
                )
            },
            confirmButton = {
                LimanButton(
                    text = "Olustur",
                    onClick = {
                        viewModel.createDirectory(folderName)
                        folderName = ""
                        showMkdir = false
                    },
                    style = LimanButtonStyle.Inverted,
                    enabled = folderName.isNotBlank(),
                    icon = LimanIcons.Plus,
                )
            },
            dismissButton = {
                LimanButton(
                    text = "Vazgec",
                    onClick = {
                        folderName = ""
                        showMkdir = false
                    },
                    style = LimanButtonStyle.Idle,
                )
            },
        )
    }

    val deleteTarget = pendingDelete
    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = LimanColors.Panel,
            shape = RoundedCornerShape(8.dp),
            tonalElevation = 0.dp,
            titleContentColor = LimanColors.TextPrimary,
            textContentColor = LimanColors.TextSecondary,
            title = {
                Text(
                    text = if (deleteTarget.isDirectory) "Klasoru sil" else "Dosyayi sil",
                    style = LimanType.Title,
                    color = LimanColors.TextPrimary,
                )
            },
            text = {
                Text(
                    text = if (deleteTarget.isDirectory) {
                        "${deleteTarget.name} klasoru silinecek. Klasor yalnizca bosken silinebilir."
                    } else {
                        "${deleteTarget.name} sunucudan silinecek. Bu islem geri alinamaz."
                    },
                    style = LimanType.Body,
                    color = LimanColors.TextSecondary,
                )
            },
            confirmButton = {
                LimanButton(
                    text = "Sil",
                    onClick = {
                        pendingDelete = null
                        viewModel.delete(deleteTarget)
                    },
                    style = LimanButtonStyle.Signal,
                    icon = LimanIcons.Trash,
                )
            },
            dismissButton = {
                LimanButton(
                    text = "Vazgec",
                    onClick = { pendingDelete = null },
                    style = LimanButtonStyle.Idle,
                )
            },
        )
    }
}

@Composable
private fun SftpBody(
    state: SftpUiState,
    onRefresh: () -> Unit,
    onUp: () -> Unit,
    onOpen: (SftpEntry) -> Unit,
    onDownload: (SftpEntry) -> Unit,
    onDelete: (SftpEntry) -> Unit,
    onPickFiles: () -> Unit,
    onCreateFolder: () -> Unit,
    onReconnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val connected = state.status == SftpStatus.Connected
    val canRetry = state.status == SftpStatus.Error || state.status == SftpStatus.Closed
    Column(modifier = modifier.padding(top = LimanSpacing.x3)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusLine(
                text = statusText(state),
                modifier = Modifier.weight(1f),
                active = connected,
                error = state.status == SftpStatus.Error,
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = sftpDisplayPath(state.currentPath),
                modifier = Modifier.weight(1f),
                style = LimanType.MonoLabel.copy(letterSpacing = 0.sp),
                color = LimanColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(LimanSpacing.x2))
            LimanButton(
                text = "Ust dizin",
                onClick = onUp,
                enabled = connected && state.currentPath != ".",
                horizontalPadding = 14.dp,
            )
            Spacer(Modifier.width(LimanSpacing.x2))
            LimanIconButton(
                icon = LimanIcons.Refresh,
                contentDescription = "Yenile",
                onClick = onRefresh,
                enabled = connected && !state.listing,
            )
        }
        Spacer(Modifier.height(LimanSpacing.x3))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(LimanSpacing.x2),
            verticalArrangement = Arrangement.spacedBy(LimanSpacing.x2),
        ) {
            LimanButton(
                text = if (state.busy) "Gonderiliyor" else "Dosya gonder",
                onClick = onPickFiles,
                enabled = connected && !state.busy,
                style = LimanButtonStyle.Inverted,
                icon = LimanIcons.Send,
            )
            LimanButton(
                text = "Klasor olustur",
                onClick = onCreateFolder,
                enabled = connected && !state.busy,
                icon = LimanIcons.Plus,
            )
        }
        state.transfer?.let { transfer ->
            Spacer(Modifier.height(LimanSpacing.x3))
            TransferPanel(transfer = transfer)
        }
        if (state.error != null && state.status != SftpStatus.Error) {
            Spacer(Modifier.height(LimanSpacing.x2))
            StatusLine(text = state.error, error = true)
        }
        state.feedback?.let { feedback ->
            Spacer(Modifier.height(LimanSpacing.x2))
            StatusLine(
                text = feedback.message,
                active = !feedback.isError,
                error = feedback.isError,
                mono = false,
            )
        }
        Spacer(Modifier.height(LimanSpacing.x3))
        Hairline(Modifier.fillMaxWidth())
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = LimanSpacing.x2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MonoLabel(
                text = "Klasor icerigi  ${state.entries.size}",
                modifier = Modifier.weight(1f),
            )
            if (state.listing) {
                StatusLine(text = "Yukleniyor", active = false)
            }
        }
        Hairline(Modifier.fillMaxWidth())
        when {
            state.listing && state.entries.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(top = LimanSpacing.x4),
                ) {
                    StatusLine(text = "Klasor yukleniyor", active = false)
                }
            }
            state.entries.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(top = LimanSpacing.x4),
                ) {
                    Text(
                        text = "Klasor bos.",
                        style = LimanType.Body,
                        color = LimanColors.TextSecondary,
                    )
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    items(
                        items = state.entries,
                        key = { entry -> entry.path },
                        contentType = { entry -> if (entry.isDirectory) "directory" else "file" },
                    ) { entry ->
                        EntryRow(
                            entry = entry,
                            enabled = !state.busy,
                            onOpen = { onOpen(entry) },
                            onDownload = { onDownload(entry) },
                            onDelete = { onDelete(entry) },
                        )
                        Hairline(Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

@Composable
private fun EntryRow(
    entry: SftpEntry,
    enabled: Boolean,
    onOpen: () -> Unit,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                role = Role.Button,
                enabled = enabled,
                onClick = { if (entry.isDirectory) onOpen() else onDownload() },
            )
            .padding(vertical = LimanSpacing.x3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (entry.isDirectory) LimanIcons.Folder else LimanIcons.Receive,
            contentDescription = null,
            tint = if (entry.isDirectory) LimanColors.TextPrimary else LimanColors.TextSecondary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(LimanSpacing.x3))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.name,
                style = LimanType.Label,
                color = LimanColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            MonoLabel(text = entryMeta(entry))
        }
        if (entry.isDirectory) {
            Icon(
                imageVector = LimanIcons.ChevronRight,
                contentDescription = null,
                tint = LimanColors.TextSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(LimanSpacing.x1))
        LimanIconButton(
            icon = LimanIcons.Trash,
            contentDescription = "Sil",
            onClick = onDelete,
            enabled = enabled,
        )
    }
}

@Composable
private fun TransferPanel(transfer: SftpTransferUi) {
    val failed = transfer.status == SftpTransferStatus.Failed
    val done = transfer.status == SftpTransferStatus.Done
    LimanPanel(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = transfer.name,
                style = LimanType.Label,
                color = LimanColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(LimanSpacing.x2))
            MonoLabel(
                text = transferLabel(transfer),
                color = if (failed) LimanColors.Signal else LimanColors.TextSecondary,
            )
        }
        Spacer(Modifier.height(LimanSpacing.x2))
        FlatProgressBar(
            fraction = when {
                done -> 1f
                else -> transfer.fraction ?: 0f
            },
        )
        Spacer(Modifier.height(LimanSpacing.x1))
        val sent = formatBytes(transfer.sentBytes)
        val total = transfer.totalBytes
        val percent = transfer.percent
        MonoLabel(
            text = when {
                total != null && percent != null -> "$sent / ${formatBytes(total)}  %$percent"
                total != null -> "$sent / ${formatBytes(total)}"
                else -> sent
            },
        )
    }
}

private fun entryMeta(entry: SftpEntry): String {
    if (entry.isDirectory) return "Klasor"
    val size = formatBytes(entry.size)
    val modified = entry.modifiedAt?.let { formatTimestamp(it) }
    return if (modified != null) "$size / $modified" else size
}

private fun transferLabel(transfer: SftpTransferUi): String = when (transfer.status) {
    SftpTransferStatus.Failed -> "Hata"
    SftpTransferStatus.Done -> if (transfer.direction == SftpTransferDirection.Upload) "Gonderildi" else "Indirildi"
    SftpTransferStatus.Active -> if (transfer.direction == SftpTransferDirection.Upload) "Gonderiliyor" else "Indiriliyor"
}

private fun statusText(state: SftpUiState): String = when (state.status) {
    SftpStatus.Loading -> "Hazirlaniyor"
    SftpStatus.Connecting -> "Baglaniyor"
    SftpStatus.Connected -> "Bagli"
    SftpStatus.Closed -> "Oturum kapandi"
    SftpStatus.Error -> state.error ?: "Baglanti hatasi"
}
