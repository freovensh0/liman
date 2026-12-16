package dev.freovensh0.liman.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.freovensh0.liman.ui.theme.LimanColors
import dev.freovensh0.liman.ui.theme.LimanType

enum class LimanButtonStyle { Idle, Inverted, Signal }

@Composable
fun LimanButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: LimanButtonStyle = LimanButtonStyle.Idle,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 900f),
        label = "limanButtonScale",
    )
    val fill = when (style) {
        LimanButtonStyle.Idle -> LimanColors.ButtonIdle
        LimanButtonStyle.Inverted -> LimanColors.InvertedFill
        LimanButtonStyle.Signal -> LimanColors.Signal
    }
    val content = when (style) {
        LimanButtonStyle.Idle -> LimanColors.TextPrimary
        LimanButtonStyle.Inverted -> LimanColors.InvertedContent
        LimanButtonStyle.Signal -> LimanColors.SignalContent
    }
    val alpha = if (enabled) 1f else 0.4f

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            }
            .clip(RoundedCornerShape(percent = 50))
            .background(fill)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .defaultMinSize(minHeight = 44.dp)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = LimanType.Label,
            color = content,
        )
    }
}

@Composable
fun LimanCircleButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: LimanButtonStyle = LimanButtonStyle.Idle,
) {
    val fill = when (style) {
        LimanButtonStyle.Idle -> LimanColors.ButtonIdle
        LimanButtonStyle.Inverted -> LimanColors.InvertedFill
        LimanButtonStyle.Signal -> LimanColors.Signal
    }
    val content = when (style) {
        LimanButtonStyle.Idle -> LimanColors.TextPrimary
        LimanButtonStyle.Inverted -> LimanColors.InvertedContent
        LimanButtonStyle.Signal -> LimanColors.SignalContent
    }
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(fill)
            .clickable(role = Role.Button, onClick = onClick)
            .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = label, style = LimanType.Label, color = content)
    }
}

@Composable
fun MonoLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = LimanColors.TextSecondary,
) {
    Text(
        text = text.uppercase(),
        modifier = modifier,
        style = LimanType.MonoLabel,
        color = color,
    )
}

@Composable
fun Hairline(modifier: Modifier = Modifier, color: Color = LimanColors.Hairline) {
    Box(
        modifier = modifier
            .background(color)
            .defaultMinSize(minHeight = 1.dp)
    )
}

@Composable
fun StatusDot(active: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(if (active) LimanColors.TextPrimary else LimanColors.Hairline)
            .defaultMinSize(minWidth = 6.dp, minHeight = 6.dp)
    )
}

@Composable
fun LimanRow(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        content()
    }
}
