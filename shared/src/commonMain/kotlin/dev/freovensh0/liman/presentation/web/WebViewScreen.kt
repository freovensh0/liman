package dev.freovensh0.liman.presentation.web

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.freovensh0.liman.platform.PlatformWebView
import dev.freovensh0.liman.platform.openInBrowser
import dev.freovensh0.liman.presentation.common.normalizeHttpUrl
import dev.freovensh0.liman.ui.components.Hairline
import dev.freovensh0.liman.ui.components.LimanBackButton
import dev.freovensh0.liman.ui.components.LimanButton
import dev.freovensh0.liman.ui.components.LimanIcons
import dev.freovensh0.liman.ui.components.LimanScreenContainer
import dev.freovensh0.liman.ui.components.MonoLabel
import dev.freovensh0.liman.ui.theme.LimanColors
import dev.freovensh0.liman.ui.theme.LimanSpacing
import dev.freovensh0.liman.ui.theme.LimanType

@Composable
fun WebViewScreen(
    title: String,
    url: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val normalizedUrl = remember(url) { normalizeHttpUrl(url) }
    LimanScreenContainer(modifier = modifier) {
        val wide = maxWidth >= 760.dp
        val horizontalPadding = if (wide) LimanSpacing.x8 else LimanSpacing.x4
        Column(
            modifier = Modifier
                .widthIn(max = 1100.dp)
                .fillMaxWidth()
                .fillMaxHeight()
                .align(Alignment.TopCenter)
                .padding(horizontal = horizontalPadding),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = LimanSpacing.x3),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LimanBackButton(onClick = onBack)
                Spacer(Modifier.width(LimanSpacing.x3))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = LimanType.Title,
                        color = LimanColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    MonoLabel(normalizedUrl)
                }
                Spacer(Modifier.width(LimanSpacing.x2))
                LimanButton(
                    text = "Tarayicida ac",
                    onClick = { openInBrowser(normalizedUrl) },
                    icon = LimanIcons.Link,
                )
            }
            Hairline(Modifier.fillMaxWidth())
            Spacer(Modifier.height(LimanSpacing.x4))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, LimanColors.Hairline, RoundedCornerShape(8.dp)),
            ) {
                PlatformWebView(
                    url = normalizedUrl,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Spacer(Modifier.height(LimanSpacing.x4))
        }
    }
}
