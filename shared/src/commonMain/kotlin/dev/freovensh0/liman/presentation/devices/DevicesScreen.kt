package dev.freovensh0.liman.presentation.devices

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.freovensh0.liman.core.model.Device
import dev.freovensh0.liman.core.model.PlatformInfo
import dev.freovensh0.liman.ui.components.Hairline
import dev.freovensh0.liman.ui.components.LimanButton
import dev.freovensh0.liman.ui.components.LimanButtonStyle
import dev.freovensh0.liman.ui.components.MonoLabel
import dev.freovensh0.liman.ui.components.StatusDot
import dev.freovensh0.liman.ui.theme.LimanColors
import dev.freovensh0.liman.ui.theme.LimanSpacing
import dev.freovensh0.liman.ui.theme.LimanType
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun DevicesScreen(
    modifier: Modifier = Modifier,
    viewModel: DevicesViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsState()
    DevicesContent(
        state = state,
        platformInfo = viewModel.platformInfo,
        modifier = modifier,
    )
}

@Composable
fun DevicesContent(
    state: DevicesUiState,
    platformInfo: PlatformInfo,
    modifier: Modifier = Modifier,
    onAddDevice: () -> Unit = {},
    onDeviceClick: (Device) -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LimanColors.Background)
            .padding(horizontal = LimanSpacing.x6, vertical = LimanSpacing.x4),
    ) {
        MonoLabel("Cihazlar")
        Spacer(Modifier.height(LimanSpacing.x2))
        Text(
            text = platformInfo.deviceName,
            style = LimanType.LargeTitle,
            color = LimanColors.TextPrimary,
        )
        Spacer(Modifier.height(LimanSpacing.x1))
        Text(
            text = "Bu cihaz  ${platformInfo.kind.name.lowercase()}  ${platformInfo.localAddresses.firstOrNull() ?: "ag yok"}:${platformInfo.serverPort}",
            style = LimanType.Body,
            color = LimanColors.TextSecondary,
        )
        Spacer(Modifier.height(LimanSpacing.x4))
        Hairline(Modifier.fillMaxWidth())
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = LimanSpacing.x4),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MonoLabel("Kayitli cihazlar")
            LimanButton(
                text = "Cihaz ekle",
                onClick = onAddDevice,
                style = LimanButtonStyle.Inverted,
            )
        }
        if (state.devices.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    MonoLabel("HENUZ CIHAZ YOK")
                    Spacer(Modifier.height(LimanSpacing.x2))
                    Text(
                        text = "QR kod veya 6 haneli kod ile eslestir.",
                        style = LimanType.Body,
                        color = LimanColors.TextSecondary,
                    )
                }
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
                items(
                    items = state.devices,
                    key = { it.id },
                    contentType = { "device" },
                ) { device ->
                    DeviceRow(device = device, onClick = { onDeviceClick(device) })
                    Hairline(Modifier.fillMaxWidth())
                }
            }
        }
        Spacer(Modifier.height(LimanSpacing.x4))
        Text(
            text = "Metin ve gorsel pano, dosya aktarimi ve OpenCode icin cihazlari eslestir.",
            style = LimanType.Body,
            color = LimanColors.TextSecondary,
        )
    }
}

@Composable
private fun DeviceRow(device: Device, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = LimanSpacing.x4),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusDot(active = true)
                Spacer(Modifier.height(LimanSpacing.x2))
                Text(
                    text = device.name,
                    style = LimanType.Title,
                    color = LimanColors.TextPrimary,
                    modifier = Modifier.padding(start = LimanSpacing.x2),
                )
            }
            Spacer(Modifier.height(LimanSpacing.x1))
            MonoLabel("${device.platform.name}  ${device.host}:${device.port}")
        }
        LimanButton(text = "Ac", onClick = onClick)
    }
}
