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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.freovensh0.liman.ui.theme.LimanColors
import dev.freovensh0.liman.ui.theme.LimanType

enum class LimanButtonStyle { Idle, Inverted, Signal }

private fun LimanButtonStyle.fill(): Color = when (this) {
    LimanButtonStyle.Idle -> LimanColors.ButtonIdle
    LimanButtonStyle.Inverted -> LimanColors.InvertedFill
    LimanButtonStyle.Signal -> LimanColors.Signal
}

private fun LimanButtonStyle.content(): Color = when (this) {
    LimanButtonStyle.Idle -> LimanColors.TextPrimary
    LimanButtonStyle.Inverted -> LimanColors.InvertedContent
    LimanButtonStyle.Signal -> LimanColors.SignalContent
}

@Composable
fun LimanButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: LimanButtonStyle = LimanButtonStyle.Idle,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    horizontalPadding: Dp = 20.dp,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 900f),
        label = "limanButtonScale",
    )
    val fill = style.fill()
    val content = style.content()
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
            .padding(horizontal = horizontalPadding, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = LimanType.Label,
                color = content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun LimanIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: LimanButtonStyle = LimanButtonStyle.Idle,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 900f),
        label = "limanIconButtonScale",
    )
    val content = style.content()
    val alpha = if (enabled) 1f else 0.4f
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            }
            .size(44.dp)
            .clip(CircleShape)
            .background(style.fill())
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = content,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
fun LimanBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LimanIconButton(
        icon = LimanIcons.ArrowBack,
        contentDescription = "Geri",
        onClick = onClick,
        modifier = modifier,
    )
}

@Composable
fun LimanCircleButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: LimanButtonStyle = LimanButtonStyle.Idle,
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(style.fill())
            .clickable(role = Role.Button, onClick = onClick)
            .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = label, style = LimanType.Label, color = style.content())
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
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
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
    StatusDot(
        active = active,
        error = false,
        modifier = modifier,
    )
}

@Composable
fun StatusDot(
    active: Boolean,
    error: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(6.dp)
            .clip(CircleShape)
            .background(
                when {
                    error -> LimanColors.Signal
                    active -> LimanColors.TextPrimary
                    else -> LimanColors.TextSecondary
                }
            )
    )
}

@Composable
fun StatusLine(
    text: String,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    error: Boolean = false,
    mono: Boolean = true,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusDot(active = active, error = error)
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (mono) text.uppercase() else text,
            style = if (mono) LimanType.MonoLabel else LimanType.Label,
            color = when {
                error -> LimanColors.Signal
                active -> LimanColors.TextPrimary
                else -> LimanColors.TextSecondary
            },
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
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
