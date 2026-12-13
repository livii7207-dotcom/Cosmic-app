package com.ais.vehiclediagnostics.presentation.screen.vehicles

import androidx.lifecycle.ViewModel
import com.ais.vehiclediagnostics.data.local.LocalStore
import com.ais.vehiclediagnostics.data.local.VehicleProfile
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID
import javax.inject.Inject

data class VehiclesUiState(
    val profiles: List<VehicleProfile> = emptyList(),
    val activeProfileId: String? = null,
    val showAddForm: Boolean = false,
    val nickname: String = "",
    val vin: String = "",
    val year: String = "",
    val carDescription: String = ""
)

/**
 * My cars: one profile per vehicle (nickname + VIN). Tap a car to
 * switch to it. Each profile shows a plain warning when its last
 * scan found fault codes, a low battery, or unfinished checks.
 * Profiles live on this phone only — no server, no sharing.
 */
@HiltViewModel
class VehiclesViewModel @Inject constructor(
    private val localStore: LocalStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(loadState())
    val uiState: StateFlow<VehiclesUiState> = _uiState.asStateFlow()

    private fun loadState() = VehiclesUiState(
        profiles = localStore.getProfiles(),
        activeProfileId = localStore.getActiveProfileId()
    )

    fun refresh() {
        _uiState.update { it.copy(profiles = localStore.getProfiles(), activeProfileId = localStore.getActiveProfileId()) }
    }

    fun showAddForm() {
        _uiState.update { it.copy(showAddForm = true, nickname = "", vin = "", year = "", carDescription = "") }
    }

    fun hideAddForm() {
        _uiState.update { it.copy(showAddForm = false) }
    }

    fun updateNickname(text: String) = _uiState.update { it.copy(nickname = text) }
    fun updateVin(text: String) = _uiState.update {
        it.copy(vin = text.uppercase().filter { ch -> ch.isLetterOrDigit() })
    }
    fun updateYear(text: String) = _uiState.update {
        it.copy(year = text.filter { ch -> ch.isDigit() }.take(4))
    }
    fun updateCarDescription(text: String) = _uiState.update { it.copy(carDescription = text) }

    fun saveProfile() {
        val state = _uiState.value
        val vin = state.vin.trim()
        if (vin.isBlank()) return
        val profile = VehicleProfile(
            id = UUID.randomUUID().toString(),
            nickname = state.nickname.trim().ifBlank { vin.takeLast(6) },
            vin = vin,
            year = state.year.trim(),
            carDescription = state.carDescription.trim()
        )
        localStore.saveProfile(profile)
        // The first car added becomes the active one.
        if (localStore.getActiveProfileId() == null) {
            localStore.setActiveProfileId(profile.id)
        }
        _uiState.update { loadState().copy(showAddForm = false) }
    }

    fun switchTo(profile: VehicleProfile) {
        localStore.setActiveProfileId(profile.id)
        _uiState.update { it.copy(activeProfileId = profile.id) }
    }

    fun deleteProfile(profile: VehicleProfile) {
        localStore.deleteProfile(profile.id)
        _uiState.update { loadState().copy(showAddForm = it.showAddForm) }
    }
}
