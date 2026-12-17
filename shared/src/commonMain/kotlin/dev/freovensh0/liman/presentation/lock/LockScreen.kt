package dev.freovensh0.liman.presentation.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import dev.freovensh0.liman.platform.rememberBiometricUnlock
import dev.freovensh0.liman.ui.components.LimanButton
import dev.freovensh0.liman.ui.components.LimanButtonStyle
import dev.freovensh0.liman.ui.components.LimanPanel
import dev.freovensh0.liman.ui.components.LimanScreenContainer
import dev.freovensh0.liman.ui.components.LimanTextField
import dev.freovensh0.liman.ui.components.MonoLabel
import dev.freovensh0.liman.ui.components.StatusLine
import dev.freovensh0.liman.ui.theme.LimanColors
import dev.freovensh0.liman.ui.theme.LimanSpacing
import dev.freovensh0.liman.ui.theme.LimanType

@Composable
fun LockScreen(
    state: LockUiState,
    onPinSubmit: (String) -> Unit,
    onBiometricSuccess: () -> Unit,
    onBiometricFailure: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pin by rememberSaveable { mutableStateOf("") }
    val biometric = rememberBiometricUnlock(
        onSuccess = onBiometricSuccess,
        onFailure = onBiometricFailure,
    )
    LimanScreenContainer(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = LimanSpacing.x4),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(LimanSpacing.x4),
            ) {
                MonoLabel("Liman")
                Text(
                    text = "Uygulama kilitli",
                    style = LimanType.LargeTitle,
                    color = LimanColors.TextPrimary,
                )
                LimanPanel(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Devam etmek icin PIN girin.",
                        style = LimanType.Body,
                        color = LimanColors.TextSecondary,
                    )
                    Spacer(Modifier.height(LimanSpacing.x4))
                    LimanTextField(
                        value = pin,
                        onValueChange = { value ->
                            pin = value.filter { it.isDigit() }.take(8)
                        },
                        label = "PIN",
                        placeholder = "4-6 haneli PIN",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        error = state.error != null,
                    )
                    if (state.error != null) {
                        Spacer(Modifier.height(LimanSpacing.x3))
                        StatusLine(text = state.error, error = true, mono = false)
                    }
                    Spacer(Modifier.height(LimanSpacing.x4))
                    LimanButton(
                        text = if (state.checking) "Kontrol ediliyor" else "Kilidi ac",
                        onClick = { onPinSubmit(pin) },
                        enabled = pin.isNotEmpty() && !state.checking,
                        style = LimanButtonStyle.Inverted,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (biometric.available) {
                        Spacer(Modifier.height(LimanSpacing.x3))
                        LimanButton(
                            text = "Biyometrik ile ac",
                            onClick = biometric.request,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}
