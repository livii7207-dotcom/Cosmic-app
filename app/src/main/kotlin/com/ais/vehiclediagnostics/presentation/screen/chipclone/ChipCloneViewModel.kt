package com.ais.vehiclediagnostics.presentation.screen.chipclone

import androidx.lifecycle.ViewModel
import com.ais.vehiclediagnostics.data.chipclone.ChipKitAvailability
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/**
 * Chip Kit screen state. There is no chip service behind this —
 * cloning is unavailable (see [ChipKitAvailability]) and this
 * ViewModel never reports a read, write or copy. The ownership
 * confirmation is kept so the gate is already in place if real
 * cloner hardware is ever validated.
 */
@HiltViewModel
class ChipCloneViewModel @Inject constructor() : ViewModel() {

    data class UiState(
        val ownershipConfirmed: Boolean = false,
        val available: Boolean = ChipKitAvailability.AVAILABLE,
        val message: String = ChipKitAvailability.REASON
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    fun onOwnershipToggled(value: Boolean) {
        _uiState.update { it.copy(ownershipConfirmed = value) }
    }
}
