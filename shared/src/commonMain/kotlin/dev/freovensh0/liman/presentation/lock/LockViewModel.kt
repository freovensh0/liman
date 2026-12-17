package dev.freovensh0.liman.presentation.lock

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.freovensh0.liman.data.repository.SettingKeys
import dev.freovensh0.liman.data.repository.SettingsRepository
import dev.freovensh0.liman.platform.hashSecret
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class LockUiState(
    val loading: Boolean = true,
    val enabled: Boolean = false,
    val unlocked: Boolean = false,
    val error: String? = null,
    val checking: Boolean = false,
)

class LockViewModel(
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(LockUiState())
    val state: StateFlow<LockUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepository.observe(SettingKeys.LOCK_ENABLED).collect { raw ->
                val enabled = raw == "true"
                _state.update { current ->
                    current.copy(
                        loading = false,
                        enabled = enabled,
                        unlocked = !enabled || current.unlocked,
                        error = if (enabled) current.error else null,
                    )
                }
            }
        }
    }

    fun unlockWithPin(pin: String) {
        if (_state.value.checking) return
        _state.update { it.copy(checking = true, error = null) }
        viewModelScope.launch {
            val stored = withContext(Dispatchers.IO) {
                settingsRepository.get(SettingKeys.LOCK_PIN_HASH)
            }
            val valid = stored != null && stored == hashSecret(pin)
            _state.update {
                if (valid) {
                    it.copy(checking = false, unlocked = true, error = null)
                } else {
                    it.copy(checking = false, error = "PIN hatali.")
                }
            }
        }
    }

    fun unlockWithBiometric() {
        _state.update { it.copy(unlocked = true, error = null) }
    }

    fun reportBiometricError(message: String) {
        _state.update {
            it.copy(error = message.ifBlank { "Biyometrik dogrulama basarisiz." })
        }
    }
}
