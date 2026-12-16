package dev.freovensh0.liman.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.freovensh0.liman.ui.theme.LimanColors
import dev.freovensh0.liman.ui.theme.LimanSpacing
import dev.freovensh0.liman.ui.theme.LimanType

@Composable
fun LimanTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = LimanSpacing.x3),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                LimanBackButton(onClick = onBack)
                Spacer(Modifier.width(LimanSpacing.x3))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = LimanType.Title,
                    color = LimanColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    MonoLabel(text = subtitle)
                }
            }
            if (trailing != null) {
                Spacer(Modifier.width(LimanSpacing.x2))
                trailing()
            }
        }
        Hairline(Modifier.fillMaxWidth())
    }
}
