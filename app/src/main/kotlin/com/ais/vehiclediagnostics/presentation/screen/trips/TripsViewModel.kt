package com.ais.vehiclediagnostics.presentation.screen.trips

import androidx.lifecycle.ViewModel
import com.ais.vehiclediagnostics.data.local.LocalStore
import com.ais.vehiclediagnostics.data.local.TripRecord
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

data class TripsUiState(
    val trips: List<TripRecord> = emptyList(),
    /** Null when the user hasn't entered a gas price — cost is then hidden, not guessed. */
    val gasPrice: Double? = null
)

@HiltViewModel
class TripsViewModel @Inject constructor(
    private val localStore: LocalStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        TripsUiState(trips = localStore.getTrips(), gasPrice = localStore.getGasPrice())
    )
    val uiState: StateFlow<TripsUiState> = _uiState.asStateFlow()

    /** Re-read when the screen opens (trips may have been recorded since). */
    fun refresh() {
        _uiState.value = TripsUiState(
            trips = localStore.getTrips(),
            gasPrice = localStore.getGasPrice()
        )
    }
}
