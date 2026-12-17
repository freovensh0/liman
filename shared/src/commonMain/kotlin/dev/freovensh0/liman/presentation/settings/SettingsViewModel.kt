package dev.freovensh0.liman.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.freovensh0.liman.data.repository.SettingKeys
import dev.freovensh0.liman.data.repository.SettingsRepository
import dev.freovensh0.liman.platform.AutostartState
import dev.freovensh0.liman.platform.currentAutostartState
import dev.freovensh0.liman.platform.hashSecret
import dev.freovensh0.liman.platform.setAutostartEnabled
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsFeedback(
    val message: String,
    val isError: Boolean,
)

data class SettingsUiState(
    val loading: Boolean = true,
    val lockEnabled: Boolean = false,
    val currentPin: String = "",
    val newPin: String = "",
    val repeatPin: String = "",
    val pinBusy: Boolean = false,
    val pinFeedback: SettingsFeedback? = null,
    val autostart: AutostartState = AutostartState(supported = false, enabled = false),
    val autostartBusy: Boolean = false,
    val autostartFeedback: SettingsFeedback? = null,
)

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepository.observe(SettingKeys.LOCK_ENABLED).collect { raw ->
                _state.update {
                    it.copy(
                        loading = false,
                        lockEnabled = raw == "true",
                    )
                }
            }
        }
        viewModelScope.launch {
            val autostart = withContext(Dispatchers.IO) {
                runCatching { currentAutostartState() }.getOrDefault(AutostartState(false, false))
            }
            _state.update { it.copy(autostart = autostart) }
        }
    }

    fun updateCurrentPin(value: String) {
        _state.update {
            it.copy(
                currentPin = value.filter { char -> char.isDigit() }.take(8),
                pinFeedback = null,
            )
        }
    }

    fun updateNewPin(value: String) {
        _state.update {
            it.copy(
                newPin = value.filter { char -> char.isDigit() }.take(8),
                pinFeedback = null,
            )
        }
    }

    fun updateRepeatPin(value: String) {
        _state.update {
            it.copy(
                repeatPin = value.filter { char -> char.isDigit() }.take(8),
                pinFeedback = null,
            )
        }
    }

    fun enableLock() {
        val current = _state.value
        if (current.pinBusy) return
        val validation = validateNewPin(current.newPin, current.repeatPin)
        if (validation != null) {
            _state.update { it.copy(pinFeedback = SettingsFeedback(validation, true)) }
            return
        }
        _state.update { it.copy(pinBusy = true, pinFeedback = null) }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    settingsRepository.put(SettingKeys.LOCK_PIN_HASH, hashSecret(current.newPin))
                    settingsRepository.put(SettingKeys.LOCK_ENABLED, "true")
                }
                _state.update {
                    it.copy(
                        pinBusy = false,
                        currentPin = "",
                        newPin = "",
                        repeatPin = "",
                        pinFeedback = SettingsFeedback("Uygulama kilidi acildi.", false),
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                _state.update {
                    it.copy(
                        pinBusy = false,
                        pinFeedback = SettingsFeedback(
                            error.message?.takeIf { message -> message.isNotBlank() }
                                ?: "Kilit kaydedilemedi.",
                            true,
                        ),
                    )
                }
            }
        }
    }

    fun changePin() {
        val current = _state.value
        if (current.pinBusy) return
        if (current.currentPin.isEmpty()) {
            _state.update { it.copy(pinFeedback = SettingsFeedback("Mevcut PIN gerekli.", true)) }
            return
        }
        val validation = validateNewPin(current.newPin, current.repeatPin)
        if (validation != null) {
            _state.update { it.copy(pinFeedback = SettingsFeedback(validation, true)) }
            return
        }
        _state.update { it.copy(pinBusy = true, pinFeedback = null) }
        viewModelScope.launch {
            try {
                val stored = withContext(Dispatchers.IO) {
                    settingsRepository.get(SettingKeys.LOCK_PIN_HASH)
                }
                if (stored == null || stored != hashSecret(current.currentPin)) {
                    _state.update {
                        it.copy(
                            pinBusy = false,
                            pinFeedback = SettingsFeedback("Mevcut PIN hatali.", true),
                        )
                    }
                    return@launch
                }
                withContext(Dispatchers.IO) {
                    settingsRepository.put(SettingKeys.LOCK_PIN_HASH, hashSecret(current.newPin))
                }
                _state.update {
                    it.copy(
                        pinBusy = false,
                        currentPin = "",
                        newPin = "",
                        repeatPin = "",
                        pinFeedback = SettingsFeedback("PIN degistirildi.", false),
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                _state.update {
                    it.copy(
                        pinBusy = false,
                        pinFeedback = SettingsFeedback(
                            error.message?.takeIf { message -> message.isNotBlank() }
                                ?: "PIN degistirilemedi.",
                            true,
                        ),
                    )
                }
            }
        }
    }

    fun disableLock() {
        val current = _state.value
        if (current.pinBusy) return
        if (current.currentPin.isEmpty()) {
            _state.update { it.copy(pinFeedback = SettingsFeedback("Mevcut PIN gerekli.", true)) }
            return
        }
        _state.update { it.copy(pinBusy = true, pinFeedback = null) }
        viewModelScope.launch {
            try {
                val stored = withContext(Dispatchers.IO) {
                    settingsRepository.get(SettingKeys.LOCK_PIN_HASH)
                }
                if (stored == null || stored != hashSecret(current.currentPin)) {
                    _state.update {
                        it.copy(
                            pinBusy = false,
                            pinFeedback = SettingsFeedback("Mevcut PIN hatali.", true),
                        )
                    }
                    return@launch
                }
                withContext(Dispatchers.IO) {
                    settingsRepository.put(SettingKeys.LOCK_ENABLED, "false")
                    settingsRepository.put(SettingKeys.LOCK_PIN_HASH, "")
                }
                _state.update {
                    it.copy(
                        pinBusy = false,
                        currentPin = "",
                        newPin = "",
                        repeatPin = "",
                        pinFeedback = SettingsFeedback("Uygulama kilidi kapatildi.", false),
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                _state.update {
                    it.copy(
                        pinBusy = false,
                        pinFeedback = SettingsFeedback(
                            error.message?.takeIf { message -> message.isNotBlank() }
                                ?: "Kilit kapatilamadi.",
                            true,
                        ),
                    )
                }
            }
        }
    }

    fun toggleAutostart(enable: Boolean) {
        if (_state.value.autostartBusy) return
        _state.update { it.copy(autostartBusy = true, autostartFeedback = null) }
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    val updated = setAutostartEnabled(enable)
                    updated to currentAutostartState()
                }
                val (ok, autostart) = result
                _state.update {
                    it.copy(
                        autostartBusy = false,
                        autostart = autostart,
                        autostartFeedback = if (ok) {
                            SettingsFeedback(
                                if (autostart.enabled) {
                                    "Masaustu otomatik baslatma acildi."
                                } else {
                                    "Masaustu otomatik baslatma kapatildi."
                                },
                                false,
                            )
                        } else {
                            SettingsFeedback("Otomatik baslatma ayarlanamadi.", true)
                        },
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                _state.update {
                    it.copy(
                        autostartBusy = false,
                        autostartFeedback = SettingsFeedback(
                            error.message?.takeIf { message -> message.isNotBlank() }
                                ?: "Otomatik baslatma ayarlanamadi.",
                            true,
                        ),
                    )
                }
            }
        }
    }

    private fun validateNewPin(newPin: String, repeatPin: String): String? = when {
        newPin.length !in 4..6 -> "PIN 4 ile 6 haneli olmali."
        newPin != repeatPin -> "PIN tekrari eslesmiyor."
        else -> null
    }
}
