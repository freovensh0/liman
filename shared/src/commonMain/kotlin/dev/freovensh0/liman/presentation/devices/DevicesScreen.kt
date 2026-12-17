package dev.freovensh0.liman.presentation.devices

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.freovensh0.liman.companion.CompanionServerStatus
import dev.freovensh0.liman.core.model.Device
import dev.freovensh0.liman.core.model.PlatformInfo
import dev.freovensh0.liman.core.model.PlatformKind
import dev.freovensh0.liman.platform.TailscaleStatus
import dev.freovensh0.liman.platform.openTailscaleApp
import dev.freovensh0.liman.presentation.common.deviceAddress
import dev.freovensh0.liman.presentation.common.deviceKindLabel
import dev.freovensh0.liman.presentation.common.platformLabel
import dev.freovensh0.liman.ui.components.Hairline
import dev.freovensh0.liman.ui.components.LimanButton
import dev.freovensh0.liman.ui.components.LimanButtonStyle
import dev.freovensh0.liman.ui.components.LimanIcons
import dev.freovensh0.liman.ui.components.LimanPanel
import dev.freovensh0.liman.ui.components.LimanScreenContainer
import dev.freovensh0.liman.ui.components.MonoLabel
import dev.freovensh0.liman.ui.components.StatusDot
import dev.freovensh0.liman.ui.components.StatusLine
import dev.freovensh0.liman.ui.theme.LimanColors
import dev.freovensh0.liman.ui.theme.LimanSpacing
import dev.freovensh0.liman.ui.theme.LimanType
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun DevicesScreen(
    modifier: Modifier = Modifier,
    onAddDevice: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onDeviceClick: (Device) -> Unit = {},
    viewModel: DevicesViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsState()
    DevicesContent(
        state = state,
        platformInfo = viewModel.platformInfo,
        modifier = modifier,
        onAddDevice = onAddDevice,
        onOpenSettings = onOpenSettings,
        onDeviceClick = onDeviceClick,
    )
}

@Composable
fun DevicesContent(
    state: DevicesUiState,
    platformInfo: PlatformInfo,
    modifier: Modifier = Modifier,
    onAddDevice: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onDeviceClick: (Device) -> Unit = {},
) {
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
            Spacer(Modifier.height(LimanSpacing.x6))
            TailscaleStatusStrip(
                status = state.tailscaleStatus,
                canOpenTailscale = platformInfo.kind == PlatformKind.ANDROID,
            )
            Spacer(Modifier.height(LimanSpacing.x3))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MonoLabel("Liman / Cihazlar")
                LimanButton(
                    text = "Ayarlar",
                    onClick = onOpenSettings,
                    style = LimanButtonStyle.Idle,
                )
            }
            Spacer(Modifier.height(LimanSpacing.x2))
            if (wide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(LimanSpacing.x8),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        DeviceTitleBlock(platformInfo = platformInfo)
                    }
                    ThisDevicePanel(
                        platformInfo = platformInfo,
                        serverStatus = state.serverStatus,
                        modifier = Modifier.width(360.dp),
                    )
                }
            } else {
                DeviceTitleBlock(platformInfo = platformInfo)
                Spacer(Modifier.height(LimanSpacing.x4))
                ThisDevicePanel(
                    platformInfo = platformInfo,
                    serverStatus = state.serverStatus,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(LimanSpacing.x6))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = LimanSpacing.x4),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MonoLabel(
                    text = "Kayitli cihazlar  ${state.devices.size}",
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(LimanSpacing.x3))
                LimanButton(
                    text = "Cihaz ekle",
                    onClick = onAddDevice,
                    style = LimanButtonStyle.Inverted,
                    icon = LimanIcons.Plus,
                )
            }
            Hairline(Modifier.fillMaxWidth())
            when {
                !state.loaded -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(vertical = LimanSpacing.x6),
                        contentAlignment = Alignment.TopStart,
                    ) {
                        StatusLine(text = "Cihazlar yukleniyor", active = false)
                    }
                }
                state.devices.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(top = LimanSpacing.x4),
                    ) {
                        LimanPanel(modifier = Modifier.fillMaxWidth()) {
                            MonoLabel("Henuz cihaz yok")
                            Spacer(Modifier.height(LimanSpacing.x2))
                            Text(
                                text = "Es cihaz eklemek icin QR kodu gosterin veya 6 haneli kodu girin. SSH hedefi icin adres ve kullanici yeterlidir.",
                                style = LimanType.Body,
                                color = LimanColors.TextSecondary,
                            )
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    ) {
                        items(
                            items = state.devices,
                            key = { device -> device.id },
                            contentType = { "device" },
                        ) { device ->
                            DeviceRow(device = device, onClick = { onDeviceClick(device) })
                            Hairline(Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TailscaleStatusStrip(
    status: TailscaleStatus,
    canOpenTailscale: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(LimanSpacing.x3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusLine(
            text = when (status) {
                TailscaleStatus.Checking -> "Tailscale kontrol ediliyor"
                TailscaleStatus.Connected -> "Tailscale bagli"
                TailscaleStatus.Disconnected -> "Tailscale bagli degil"
            },
            modifier = Modifier.weight(1f),
            active = status == TailscaleStatus.Connected,
        )
        if (canOpenTailscale) {
            LimanButton(
                text = "Tailscale ac",
                onClick = { openTailscaleApp() },
                style = if (status == TailscaleStatus.Disconnected) {
                    LimanButtonStyle.Inverted
                } else {
                    LimanButtonStyle.Idle
                },
            )
        }
    }
}

@Composable
private fun DeviceTitleBlock(platformInfo: PlatformInfo) {
    Text(
        text = platformInfo.deviceName,
        style = LimanType.LargeTitle,
        color = LimanColors.TextPrimary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
    Spacer(Modifier.height(LimanSpacing.x2))
    val addresses = platformInfo.localAddresses
    Text(
        text = if (addresses.isEmpty()) {
            "Yerel ag adresi bulunamadi"
        } else {
            addresses.joinToString("  ") { address -> "$address:${platformInfo.serverPort}" }
        },
        style = LimanType.Body,
        color = LimanColors.TextSecondary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun ThisDevicePanel(
    platformInfo: PlatformInfo,
    serverStatus: CompanionServerStatus,
    modifier: Modifier = Modifier,
) {
    LimanPanel(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MonoLabel("Bu cihaz")
            MonoLabel(platformLabel(platformInfo.kind), color = LimanColors.TextPrimary)
        }
        Spacer(Modifier.height(LimanSpacing.x3))
        when (serverStatus) {
            CompanionServerStatus.Stopped -> StatusLine(
                text = "Kapali",
                active = false,
            )
            CompanionServerStatus.Starting -> StatusLine(
                text = "Baslatiliyor",
                active = false,
            )
            is CompanionServerStatus.Running -> StatusLine(
                text = "Baglanti acik",
                active = true,
            )
            is CompanionServerStatus.Failed -> StatusLine(
                text = "Hata: ${serverStatus.reason}",
                error = true,
            )
        }
        Spacer(Modifier.height(LimanSpacing.x3))
        Hairline(Modifier.fillMaxWidth())
        Spacer(Modifier.height(LimanSpacing.x3))
        MonoLabel("Adres")
        Spacer(Modifier.height(LimanSpacing.x1))
        if (platformInfo.localAddresses.isEmpty()) {
            Text(
                text = "Ag adresi bulunamadi",
                style = LimanType.Label,
                color = LimanColors.TextSecondary,
            )
        } else {
            platformInfo.localAddresses.forEach { address ->
                Text(
                    text = "$address:${platformInfo.serverPort}",
                    style = LimanType.Label,
                    color = LimanColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(LimanSpacing.x2))
        MonoLabel("Sunucu portu  ${platformInfo.serverPort}")
    }
}

@Composable
private fun DeviceRow(device: Device, onClick: () -> Unit) {
    val hasOpencode = !device.opencodeUrl.isNullOrBlank()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = LimanSpacing.x4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusDot(active = device.lastSeenAt != null)
        Spacer(Modifier.width(LimanSpacing.x3))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = device.name,
                style = LimanType.Title,
                color = LimanColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(LimanSpacing.x1))
            MonoLabel(
                text = "${platformLabel(device.platform)} / ${deviceKindLabel(device.kind)} / ${deviceAddress(device)}",
            )
        }
        if (hasOpencode) {
            Spacer(Modifier.width(LimanSpacing.x2))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = LimanIcons.Globe,
                    contentDescription = null,
                    tint = LimanColors.TextSecondary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(LimanSpacing.x1))
                MonoLabel("OpenCode")
            }
        }
        Spacer(Modifier.width(LimanSpacing.x2))
        Icon(
            imageVector = LimanIcons.ChevronRight,
            contentDescription = null,
            tint = LimanColors.TextSecondary,
            modifier = Modifier.size(20.dp),
        )
    }
}
