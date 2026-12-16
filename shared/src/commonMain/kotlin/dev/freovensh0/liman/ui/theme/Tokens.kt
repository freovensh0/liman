package dev.freovensh0.liman.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object LimanColors {
    val Background = Color(0xFF0A0A0A)
    val Surface = Color(0xFF111111)
    val Panel = Color(0xFF141414)
    val ButtonIdle = Color(0xFF1C1C1C)
    val ButtonIdleHover = Color(0xFF262626)
    val Hairline = Color(0xFF2E2E2E)
    val TextPrimary = Color(0xFFE8E8E5)
    val TextSecondary = Color(0xFF9A9A94)
    val InvertedFill = Color(0xFFF2F2F2)
    val InvertedContent = Color(0xFF0A0A0A)
    val Signal = Color(0xFFD81F26)
    val SignalContent = Color(0xFFFFFFFF)
}

object LimanSpacing {
    val x1 = 4.dp
    val x2 = 8.dp
    val x3 = 12.dp
    val x4 = 16.dp
    val x6 = 24.dp
    val x8 = 32.dp
}

object LimanType {
    val LargeTitle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Light,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.5).sp,
    )
    val Title = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    )
    val Body = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 17.sp,
        lineHeight = 24.sp,
    )
    val Label = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    )
    val MonoLabel = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 1.sp,
    )
    val MonoNumber = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = 4.sp,
    )
}
