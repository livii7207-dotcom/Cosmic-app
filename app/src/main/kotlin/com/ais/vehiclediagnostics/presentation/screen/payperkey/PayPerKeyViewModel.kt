package com.ais.vehiclediagnostics.presentation.screen.payperkey

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ais.vehiclediagnostics.data.billing.PayPerKeyManager
import com.ais.vehiclediagnostics.data.billing.PaymentStatus
import com.ais.vehiclediagnostics.data.diagnostics.VoltageWatchdog
import com.ais.vehiclediagnostics.data.security.SecurityProtocol
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PayPerKeyUiState(
    val paymentStatus: PaymentStatus = PaymentStatus.NOT_CONFIGURED,
    val keyCredits: Int = 0,
    val isWorking: Boolean = false,
    val resultMessage: String? = null,
    val errorMessage: String? = null
)

/**
 * PayPerKeyViewModel: $19.99 to program ONE key, no subscription.
 *
 * The flow reuses the app's existing key-programming path
 * (extract the security PIN, then add a new transponder). A credit is only
 * spent after the key programs successfully — never before, and never for
 * a failed attempt.
 */
@HiltViewModel
class PayPerKeyViewModel @Inject constructor(
    private val payPerKeyManager: PayPerKeyManager,
    private val securityProtocol: SecurityProtocol,
    private val voltageWatchdog: VoltageWatchdog
) : ViewModel() {

    private val _uiState = MutableStateFlow(PayPerKeyUiState())
    val uiState: StateFlow<PayPerKeyUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            payPerKeyManager.paymentStatus.collect { status ->
                _uiState.update { it.copy(paymentStatus = status) }
            }
        }
        viewModelScope.launch {
            payPerKeyManager.keyCredits.collect { credits ->
                _uiState.update { it.copy(keyCredits = credits) }
            }
        }
    }

    fun grantTestCredit() {
        payPerKeyManager.grantTestCredit()
        _uiState.update {
            it.copy(resultMessage = "Test credit added — no charge. Use it to try the key-programming flow.")
        }
    }

    fun programOneKey() {
        if (_uiState.value.keyCredits <= 0) {
            _uiState.update {
                it.copy(errorMessage = "No key credit. Pay \$19.99 for one key, or add a free test credit to try the flow.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, resultMessage = null, errorMessage = null) }
            try {
                if (!voltageWatchdog.isOperationSafe()) {
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            errorMessage = "Battery voltage is too low to program a key safely (needs 12.1V or more). " +
                                "Charge the battery or keep the engine running, then try again."
                        )
                    }
                    return@launch
                }
                securityProtocol.extractSecurityPIN()
                    .onSuccess { pin ->
                        securityProtocol.addNewTransponder(pin)
                            .onSuccess {
                                payPerKeyManager.consumeCredit()
                                _uiState.update {
                                    it.copy(
                                        isWorking = false,
                                        resultMessage = "Key programmed. 1 credit used — " +
                                            "${_uiState.value.keyCredits} left."
                                    )
                                }
                            }
                            .onFailure { e ->
                                _uiState.update {
                                    it.copy(
                                        isWorking = false,
                                        errorMessage = "Key programming failed: ${e.message}. " +
                                            "No credit was used — try again."
                                    )
                                }
                            }
                    }
                    .onFailure { e ->
                        _uiState.update {
                            it.copy(
                                isWorking = false,
                                errorMessage = "Couldn't read the security PIN from this vehicle: ${e.message}. " +
                                    "No credit was used."
                            )
                        }
                    }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isWorking = false, errorMessage = "Key programming failed: ${e.message}. No credit was used.")
                }
            }
        }
    }

    fun dismissMessages() {
        _uiState.update { it.copy(resultMessage = null, errorMessage = null) }
    }
}
