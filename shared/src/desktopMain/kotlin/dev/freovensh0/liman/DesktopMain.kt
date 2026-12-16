package dev.freovensh0.liman

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import dev.freovensh0.liman.di.sharedModule
import dev.freovensh0.liman.platform.desktopPlatformModule
import dev.freovensh0.liman.presentation.LimanApp
import org.koin.core.context.startKoin

fun main() {
    startKoin {
        modules(sharedModule, desktopPlatformModule())
    }
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "Liman",
            state = rememberWindowState(width = 1080.dp, height = 760.dp),
        ) {
            LimanApp()
        }
    }
}
