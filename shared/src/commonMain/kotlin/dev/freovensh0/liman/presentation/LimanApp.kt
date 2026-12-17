package dev.freovensh0.liman.presentation

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.freovensh0.liman.core.model.SharedPayload
import dev.freovensh0.liman.platform.PlatformBackHandler
import dev.freovensh0.liman.presentation.adddevice.AddDeviceScreen
import dev.freovensh0.liman.presentation.detail.DeviceDetailScreen
import dev.freovensh0.liman.presentation.devices.DevicesScreen
import dev.freovensh0.liman.presentation.lock.LockScreen
import dev.freovensh0.liman.presentation.lock.LockViewModel
import dev.freovensh0.liman.presentation.settings.SettingsScreen
import dev.freovensh0.liman.presentation.share.ShareTargetScreen
import dev.freovensh0.liman.presentation.ssh.SftpScreen
import dev.freovensh0.liman.presentation.ssh.SshTerminalScreen
import dev.freovensh0.liman.presentation.web.WebViewScreen
import dev.freovensh0.liman.ui.theme.LimanColors
import dev.freovensh0.liman.ui.theme.LimanTheme
import org.koin.compose.viewmodel.koinViewModel

sealed interface LimanRoute {
    data object Devices : LimanRoute
    data object AddDevice : LimanRoute
    data object Settings : LimanRoute
    data class DeviceDetail(val deviceId: String) : LimanRoute
    data class WebView(val deviceId: String, val title: String, val url: String) : LimanRoute
    data class Terminal(val deviceId: String) : LimanRoute
    data class Sftp(val deviceId: String) : LimanRoute
}

private const val RouteSeparator = "\u001F"
private const val RouteDevices = "devices"
private const val RouteAdd = "add"
private const val RouteSettings = "settings"
private const val RouteDetail = "detail"
private const val RouteWeb = "web"
private const val RouteTerminal = "terminal"
private const val RouteSftp = "sftp"

private fun LimanRoute.encode(): String = when (this) {
    LimanRoute.Devices -> RouteDevices
    LimanRoute.AddDevice -> RouteAdd
    LimanRoute.Settings -> RouteSettings
    is LimanRoute.DeviceDetail -> listOf(RouteDetail, deviceId).joinToString(RouteSeparator)
    is LimanRoute.WebView -> listOf(RouteWeb, deviceId, title, url).joinToString(RouteSeparator)
    is LimanRoute.Terminal -> listOf(RouteTerminal, deviceId).joinToString(RouteSeparator)
    is LimanRoute.Sftp -> listOf(RouteSftp, deviceId).joinToString(RouteSeparator)
}

private fun decodeRoute(encoded: String): LimanRoute {
    val parts = encoded.split(RouteSeparator)
    return when (parts.firstOrNull()) {
        RouteAdd -> LimanRoute.AddDevice
        RouteSettings -> LimanRoute.Settings
        RouteDetail -> LimanRoute.DeviceDetail(parts.getOrElse(1) { "" })
        RouteWeb -> LimanRoute.WebView(
            deviceId = parts.getOrElse(1) { "" },
            title = parts.getOrElse(2) { "" },
            url = parts.getOrElse(3) { "" },
        )
        RouteTerminal -> LimanRoute.Terminal(parts.getOrElse(1) { "" })
        RouteSftp -> LimanRoute.Sftp(parts.getOrElse(1) { "" })
        else -> LimanRoute.Devices
    }
}

private val RouteStackSaver = Saver<List<LimanRoute>, String>(
    save = { routes -> routes.joinToString("\n") { route -> route.encode() } },
    restore = { saved ->
        saved.split("\n")
            .filter { line -> line.isNotEmpty() }
            .map { line -> decodeRoute(line) }
            .ifEmpty { listOf(LimanRoute.Devices) }
    },
)

private val RouteEasing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

@Composable
fun LimanApp(
    incomingShare: SharedPayload? = null,
    onConsumeShare: () -> Unit = {},
    lockViewModel: LockViewModel = koinViewModel(),
) {
    LimanTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = LimanColors.Background,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            ) {
                val lockState by lockViewModel.state.collectAsState()
                when {
                    lockState.loading -> Unit
                    lockState.enabled && !lockState.unlocked -> LockScreen(
                        state = lockState,
                        onPinSubmit = lockViewModel::unlockWithPin,
                        onBiometricSuccess = lockViewModel::unlockWithBiometric,
                        onBiometricFailure = lockViewModel::reportBiometricError,
                    )
                    incomingShare != null -> ShareTargetScreen(
                        payload = incomingShare,
                        onDone = onConsumeShare,
                    )
                    else -> LimanContent()
                }
            }
        }
    }
}

@Composable
private fun LimanContent() {
    var stack by rememberSaveable(stateSaver = RouteStackSaver) {
        mutableStateOf(listOf<LimanRoute>(LimanRoute.Devices))
    }
    val current = stack.lastOrNull() ?: LimanRoute.Devices
    val push: (LimanRoute) -> Unit = { route -> stack = stack + route }
    val pop: () -> Unit = { if (stack.size > 1) stack = stack.dropLast(1) }
    val replaceTop: (LimanRoute) -> Unit = { route -> stack = stack.dropLast(1) + route }

    PlatformBackHandler(enabled = stack.size > 1, onBack = pop)

    Box(modifier = Modifier.fillMaxSize()) {
        Crossfade(
            targetState = current,
            animationSpec = tween(durationMillis = 400, easing = RouteEasing),
            label = "limanRoute",
        ) { route ->
            when (route) {
                LimanRoute.Devices -> DevicesScreen(
                    onAddDevice = { push(LimanRoute.AddDevice) },
                    onOpenSettings = { push(LimanRoute.Settings) },
                    onDeviceClick = { device -> push(LimanRoute.DeviceDetail(device.id)) },
                )
                LimanRoute.AddDevice -> AddDeviceScreen(
                    onBack = pop,
                    onDeviceSaved = { deviceId -> replaceTop(LimanRoute.DeviceDetail(deviceId)) },
                )
                LimanRoute.Settings -> SettingsScreen(onBack = pop)
                is LimanRoute.DeviceDetail -> DeviceDetailScreen(
                    deviceId = route.deviceId,
                    onBack = pop,
                    onOpenWeb = { device, url ->
                        push(LimanRoute.WebView(device.id, device.name, url))
                    },
                    onOpenTerminal = { push(LimanRoute.Terminal(route.deviceId)) },
                    onOpenSftp = { push(LimanRoute.Sftp(route.deviceId)) },
                )
                is LimanRoute.WebView -> WebViewScreen(
                    title = route.title,
                    url = route.url,
                    onBack = pop,
                )
                is LimanRoute.Terminal -> SshTerminalScreen(
                    deviceId = route.deviceId,
                    onBack = pop,
                )
                is LimanRoute.Sftp -> SftpScreen(
                    deviceId = route.deviceId,
                    onBack = pop,
                )
            }
        }
    }
}
