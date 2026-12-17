package dev.freovensh0.liman.presentation.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import dev.freovensh0.liman.ui.components.LimanButton
import dev.freovensh0.liman.ui.components.LimanButtonStyle
import dev.freovensh0.liman.ui.components.LimanPanel
import dev.freovensh0.liman.ui.components.LimanScreenContainer
import dev.freovensh0.liman.ui.components.LimanTextField
import dev.freovensh0.liman.ui.components.LimanTopBar
import dev.freovensh0.liman.ui.components.MonoLabel
import dev.freovensh0.liman.ui.components.StatusLine
import dev.freovensh0.liman.ui.theme.LimanColors
import dev.freovensh0.liman.ui.theme.LimanSpacing
import dev.freovensh0.liman.ui.theme.LimanType
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsState()
    LimanScreenContainer(modifier = modifier) {
        val wide = maxWidth >= 760.dp
        val horizontalPadding = if (wide) LimanSpacing.x8 else LimanSpacing.x4
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .fillMaxHeight()
                .align(Alignment.TopCenter)
                .padding(horizontal = horizontalPadding),
        ) {
            LimanTopBar(title = "Ayarlar", onBack = onBack)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(top = LimanSpacing.x4, bottom = LimanSpacing.x8),
                verticalArrangement = Arrangement.spacedBy(LimanSpacing.x4),
            ) {
                LockPanel(
                    state = state,
                    onCurrentPinChange = viewModel::updateCurrentPin,
                    onNewPinChange = viewModel::updateNewPin,
                    onRepeatPinChange = viewModel::updateRepeatPin,
                    onEnable = viewModel::enableLock,
                    onChange = viewModel::changePin,
                    onDisable = viewModel::disableLock,
                )
                if (state.autostart.supported) {
                    AutostartPanel(
                        state = state,
                        onToggle = viewModel::toggleAutostart,
                    )
                }
            }
        }
    }
}

@Composable
private fun LockPanel(
    state: SettingsUiState,
    onCurrentPinChange: (String) -> Unit,
    onNewPinChange: (String) -> Unit,
    onRepeatPinChange: (String) -> Unit,
    onEnable: () -> Unit,
    onChange: () -> Unit,
    onDisable: () -> Unit,
) {
    LimanPanel(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MonoLabel("Uygulama kilidi")
            MonoLabel(
                text = if (state.lockEnabled) "ACIK" else "KAPALI",
                color = if (state.lockEnabled) LimanColors.TextPrimary else LimanColors.TextSecondary,
            )
        }
        Spacer(Modifier.height(LimanSpacing.x2))
        Text(
            text = if (state.lockEnabled) {
                "Uygulama acilirken 4-6 haneli PIN istenir. Android'de biyometrik dogrulama da sunulur."
            } else {
                "Istege bagli 4-6 haneli PIN kilidi. Android'de biyometrik dogrulama desteklenirse kullanilabilir."
            },
            style = LimanType.Body,
            color = LimanColors.TextSecondary,
        )
        Spacer(Modifier.height(LimanSpacing.x4))
        if (state.lockEnabled) {
            LimanTextField(
                value = state.currentPin,
                onValueChange = onCurrentPinChange,
                label = "Mevcut PIN",
                enabled = !state.pinBusy,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                visualTransformation = PasswordVisualTransformation(),
            )
            Spacer(Modifier.height(LimanSpacing.x3))
        }
        LimanTextField(
            value = state.newPin,
            onValueChange = onNewPinChange,
            label = if (state.lockEnabled) "Yeni PIN" else "PIN",
            placeholder = "4-6 hane",
            enabled = !state.pinBusy,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            visualTransformation = PasswordVisualTransformation(),
        )
        Spacer(Modifier.height(LimanSpacing.x3))
        LimanTextField(
            value = state.repeatPin,
            onValueChange = onRepeatPinChange,
            label = if (state.lockEnabled) "Yeni PIN tekrar" else "PIN tekrar",
            enabled = !state.pinBusy,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            visualTransformation = PasswordVisualTransformation(),
        )
        Spacer(Modifier.height(LimanSpacing.x4))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(LimanSpacing.x2),
            verticalArrangement = Arrangement.spacedBy(LimanSpacing.x2),
        ) {
            if (state.lockEnabled) {
                LimanButton(
                    text = if (state.pinBusy) "Kaydediliyor" else "PIN degistir",
                    onClick = onChange,
                    enabled = !state.pinBusy,
                    style = LimanButtonStyle.Inverted,
                )
                LimanButton(
                    text = "Kilidi kapat",
                    onClick = onDisable,
                    enabled = !state.pinBusy,
                    style = LimanButtonStyle.Signal,
                )
            } else {
                LimanButton(
                    text = if (state.pinBusy) "Kaydediliyor" else "Kilidi ac",
                    onClick = onEnable,
                    enabled = !state.pinBusy,
                    style = LimanButtonStyle.Inverted,
                )
            }
        }
        SettingsFeedbackLine(state.pinFeedback)
    }
}

@Composable
private fun AutostartPanel(
    state: SettingsUiState,
    onToggle: (Boolean) -> Unit,
) {
    LimanPanel(modifier = Modifier.fillMaxWidth()) {
        MonoLabel("Masaustu")
        Spacer(Modifier.height(LimanSpacing.x2))
        Text(
            text = "Oturum acildiginda Liman arka planda otomatik baslasin.",
            style = LimanType.Body,
            color = LimanColors.TextSecondary,
        )
        Spacer(Modifier.height(LimanSpacing.x3))
        StatusLine(
            text = if (state.autostart.enabled) "Otomatik baslatma acik" else "Otomatik baslatma kapali",
            active = state.autostart.enabled,
        )
        Spacer(Modifier.height(LimanSpacing.x4))
        LimanButton(
            text = if (state.autostart.enabled) "Kapat" else "Ac",
            onClick = { onToggle(!state.autostart.enabled) },
            enabled = !state.autostartBusy,
            style = if (state.autostart.enabled) LimanButtonStyle.Idle else LimanButtonStyle.Inverted,
        )
        SettingsFeedbackLine(state.autostartFeedback)
    }
}

@Composable
private fun SettingsFeedbackLine(feedback: SettingsFeedback?) {
    if (feedback == null) return
    Spacer(Modifier.height(LimanSpacing.x3))
    StatusLine(
        text = feedback.message,
        active = !feedback.isError,
        error = feedback.isError,
        mono = false,
    )
}
