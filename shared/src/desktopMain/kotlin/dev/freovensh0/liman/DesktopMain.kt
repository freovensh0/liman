package dev.freovensh0.liman

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import dev.freovensh0.liman.companion.CompanionController
import dev.freovensh0.liman.companion.companionModule
import dev.freovensh0.liman.di.sharedModule
import dev.freovensh0.liman.platform.desktopPlatformModule
import dev.freovensh0.liman.presentation.LimanApp
import dev.freovensh0.liman.ssh.sshModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.context.startKoin

fun main() {
    val koinApp = startKoin {
        modules(sharedModule, companionModule, sshModule, desktopPlatformModule())
    }
    val controller = koinApp.koin.get<CompanionController>()
    application {
        var windowVisible by remember { mutableStateOf(true) }
        val windowState = rememberWindowState(width = 1080.dp, height = 760.dp)
        val scope = rememberCoroutineScope()

        LaunchedEffect(Unit) {
            withContext(Dispatchers.IO) {
                runCatching { controller.start() }
            }
        }
        Tray(
            icon = LimanTrayIcon,
            tooltip = "Liman",
            menu = {
                Item("Ac", onClick = { windowVisible = true })
                Item("Cikis", onClick = {
                    scope.launch {
                        withTimeoutOrNull(2000L) {
                            withContext(Dispatchers.IO) { runCatching { controller.stop() } }
                        }
                        exitApplication()
                    }
                })
            },
        )

        Window(
            onCloseRequest = { windowVisible = false },
            title = "Liman",
            state = windowState,
            visible = windowVisible,
        ) {
            LimanApp()
        }
    }
}

private object LimanTrayIcon : Painter() {
    override val intrinsicSize: Size = Size(32f, 32f)

    override fun androidx.compose.ui.graphics.drawscope.DrawScope.onDraw() {
        val radius = size.minDimension / 2f
        drawCircle(color = Color(0xFF0A0A0A), radius = radius)
        drawCircle(color = Color.White, radius = radius * 0.66f, style = Stroke(width = radius * 0.14f))
        drawCircle(color = Color.White, radius = radius * 0.24f)
    }
}
