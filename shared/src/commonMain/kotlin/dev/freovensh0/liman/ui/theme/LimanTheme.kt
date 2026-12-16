package dev.freovensh0.liman.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val LimanDarkScheme = darkColorScheme(
    primary = LimanColors.InvertedFill,
    onPrimary = LimanColors.InvertedContent,
    background = LimanColors.Background,
    onBackground = LimanColors.TextPrimary,
    surface = LimanColors.Surface,
    onSurface = LimanColors.TextPrimary,
    surfaceVariant = LimanColors.Panel,
    onSurfaceVariant = LimanColors.TextSecondary,
    outline = LimanColors.Hairline,
    error = LimanColors.Signal,
    onError = LimanColors.SignalContent,
)

@Composable
fun LimanTheme(
    @Suppress("UNUSED_PARAMETER") darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = LimanDarkScheme,
        typography = MaterialTheme.typography,
        content = content,
    )
}
