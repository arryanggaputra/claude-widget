package co.swipey.claudewidget.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.swipey.claudewidget.data.AnthropicClient
import co.swipey.claudewidget.data.AuthRepository
import co.swipey.claudewidget.data.models.UsageResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class LoginViewModel(
    private val authRepository: AuthRepository,
    private val anthropicClient: AnthropicClient
) : ViewModel() {

    private val _state = MutableStateFlow<LoginState>(LoginState.Idle)
    val state: StateFlow<LoginState> = _state

    fun connect(key: String) {
        if (key.isBlank()) {
            _state.value = LoginState.Error("Enter your Anthropic API key")
            return
        }
        viewModelScope.launch {
            _state.value = LoginState.Loading
            authRepository.saveKey(key)
            when (val result = anthropicClient.validateKey()) {
                is UsageResult.Success -> _state.value = LoginState.Success
                is UsageResult.Error -> {
                    if (result.type == UsageResult.ErrorType.INVALID_KEY) {
                        authRepository.clearKey()
                        _state.value = LoginState.Error("Invalid API key")
                    } else {
                        _state.value = LoginState.Error("Could not verify: ${result.message}")
                    }
                }
                is UsageResult.Loading -> {}
            }
        }
    }
}

sealed class LoginState {
    object Idle : LoginState()
    object Loading : LoginState()
    object Success : LoginState()
    data class Error(val message: String) : LoginState()
}
