package dev.freovensh0.liman.presentation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.freovensh0.liman.presentation.devices.DevicesScreen
import dev.freovensh0.liman.ui.theme.LimanColors
import dev.freovensh0.liman.ui.theme.LimanTheme

@Composable
fun LimanApp() {
    LimanTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = LimanColors.Background,
        ) {
            DevicesScreen()
        }
    }
}
