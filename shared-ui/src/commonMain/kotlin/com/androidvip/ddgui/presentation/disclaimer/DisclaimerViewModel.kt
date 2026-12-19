package com.androidvip.ddgui.presentation.disclaimer

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.androidvip.ddgui.domain.settings.DisclaimerRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class DisclaimerUiState(val accepted: Boolean = false)

@Immutable
sealed interface DisclaimerUiEffect {
    data object ContinueToApp : DisclaimerUiEffect
}

@Immutable
sealed interface DisclaimerUiEvent {
    data class AcceptanceChanged(val accepted: Boolean) : DisclaimerUiEvent
    data object Continue : DisclaimerUiEvent
    data object Reset : DisclaimerUiEvent
}

class DisclaimerViewModel(
    private val disclaimerRepository: DisclaimerRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(DisclaimerUiState())
    val uiState = _uiState.asStateFlow()

    private val effectChannel = Channel<DisclaimerUiEffect>(Channel.BUFFERED)
    val effects = effectChannel.receiveAsFlow()

    fun onEvent(event: DisclaimerUiEvent) {
        when (event) {
            is DisclaimerUiEvent.AcceptanceChanged ->
                _uiState.update { it.copy(accepted = event.accepted) }

            DisclaimerUiEvent.Continue -> continueToApp()
            DisclaimerUiEvent.Reset -> _uiState.update { it.copy(accepted = false) }
        }
    }

    private fun continueToApp() {
        if (!_uiState.value.accepted) return
        viewModelScope.launch {
            try {
                disclaimerRepository.setDisclaimerAccepted(true)
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                // Allow continuing even if persistence temporarily fails;
                // disclaimer will be presented again on next launch.
            }
            effectChannel.send(DisclaimerUiEffect.ContinueToApp)
        }
    }
}
