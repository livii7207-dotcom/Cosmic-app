package com.ais.vehiclediagnostics.presentation.screen.chipclone

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ais.vehiclediagnostics.data.chipclone.ChipFamily
import com.ais.vehiclediagnostics.data.chipclone.ChipKitException
import com.ais.vehiclediagnostics.data.chipclone.ChipReaderService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ChipCloneViewModel @Inject constructor(
    private val chipKit: ChipReaderService
) : ViewModel() {

    enum class Phase { ENTER, CONNECTING, PLACE_OLD_KEY, READING, IDENTIFIED, PLACE_BLANK, WRITING, DONE }

    data class UiState(
        val phase: Phase = Phase.ENTER,
        val ownershipConfirmed: Boolean = false,
        val family: ChipFamily? = null,
        val message: String? = null,
        val error: String? = null,
        val success: Boolean = false
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var chipData: ByteArray? = null

    /**
     * Ownership confirmation is a load-bearing legal protection for this
     * feature — never remove the checkbox gate or let [start] proceed
     * without it.
     */
    fun onOwnershipToggled(value: Boolean) {
        _uiState.value = _uiState.value.copy(ownershipConfirmed = value)
    }

    fun start() {
        if (!_uiState.value.ownershipConfirmed) {
            _uiState.value = _uiState.value.copy(error = "Please confirm you own this key before continuing.")
            return
        }
        _uiState.value = _uiState.value.copy(phase = Phase.CONNECTING, error = null)
        viewModelScope.launch {
            withKit {
                _uiState.value = _uiState.value.copy(phase = Phase.PLACE_OLD_KEY)
            }
        }
    }

    fun onOldKeyPlaced() {
        _uiState.value = _uiState.value.copy(phase = Phase.READING, error = null)
        viewModelScope.launch {
            try {
                val report = chipKit.identify()
                chipData = null
                when {
                    report.family.cloneable -> {
                        chipData = chipKit.read()
                        _uiState.value = _uiState.value.copy(
                            phase = Phase.IDENTIFIED,
                            family = report.family,
                            message = "Good news — this key can be copied."
                        )
                    }
                    report.family.comingSoon -> {
                        chipKit.disconnect()
                        _uiState.value = _uiState.value.copy(
                            phase = Phase.ENTER,
                            family = report.family,
                            error = "This key uses a newer security chip we don't support yet — support is coming soon. " +
                                "A locksmith or dealer can make this copy for now."
                        )
                    }
                    else -> {
                        chipKit.disconnect()
                        _uiState.value = _uiState.value.copy(
                            phase = Phase.ENTER,
                            family = report.family,
                            error = "We couldn't identify this key's chip. A locksmith or dealer can make this copy for you."
                        )
                    }
                }
            } catch (e: ChipKitException) {
                fail(e.message ?: "Couldn't read the key. Try placing it flat on the reader again.")
            }
        }
    }

    fun onBlankPlaced() {
        val data = chipData
        if (data == null) {
            fail("Something went wrong reading the original key. Please start over.")
            return
        }
        _uiState.value = _uiState.value.copy(phase = Phase.WRITING, error = null)
        viewModelScope.launch {
            try {
                val ok = chipKit.writeBlank(data)
                chipKit.disconnect()
                if (ok) {
                    _uiState.value = _uiState.value.copy(phase = Phase.DONE, success = true)
                } else {
                    _uiState.value = _uiState.value.copy(
                        phase = Phase.PLACE_BLANK,
                        error = "The copy didn't take. Blanks are single-use — grab a fresh blank and try again."
                    )
                }
            } catch (e: ChipKitException) {
                fail(e.message ?: "Couldn't write to the blank. Grab a fresh blank and try again.")
            }
        }
    }

    fun retry() {
        viewModelScope.launch { chipKit.disconnect() }
        chipData = null
        _uiState.value = UiState(ownershipConfirmed = _uiState.value.ownershipConfirmed)
    }

    fun fail(message: String) {
        _uiState.value = _uiState.value.copy(phase = Phase.ENTER, error = message)
    }

    /** Connects to the kit, runs [block], and disconnects honestly on any failure. */
    private suspend fun withKit(block: suspend () -> Unit) {
        try {
            val connected = chipKit.connect()
            if (!connected) {
                fail("Couldn't find your Chip Kit. Make sure it's charged and nearby, then try again.")
                return
            }
            block()
        } catch (e: Exception) {
            fail("Couldn't connect to your Chip Kit. Make sure it's charged and nearby, then try again.")
        }
    }
}
