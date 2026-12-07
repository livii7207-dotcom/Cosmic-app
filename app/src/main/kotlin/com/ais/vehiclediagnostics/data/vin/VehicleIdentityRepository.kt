package com.ais.vehiclediagnostics.data.vin

import com.ais.vehiclediagnostics.domain.model.VehicleInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * VehicleIdentityRepository: Holds the VIN the user scanned with the camera
 * (or typed in) so every screen can use it without an OBD adapter connected.
 *
 * Before this existed, the only VIN source was OBD Mode 09 PID 02, so the
 * Security screen could not identify the vehicle (or its OEM) until an
 * adapter was connected. The scanned VIN is used as a fallback whenever the
 * OBD VIN is blank — it never overrides a VIN read from the car itself.
 *
 * The scanned VIN only identifies make/model/year via its WMI. It does NOT
 * reveal live fault codes, key codes or start codes for that specific car —
 * those still require an OBD read (or a code the user types in).
 */
@Singleton
class VehicleIdentityRepository @Inject constructor() {

    private val _scannedVin = MutableStateFlow("")
    val scannedVin: StateFlow<String> = _scannedVin.asStateFlow()

    /** Save a validated 17-character VIN from the camera scan / manual entry. */
    fun saveScannedVin(vin: String) {
        val normalized = VinValidator.normalize(vin)
        if (VinValidator.isValidStructure(normalized)) {
            _scannedVin.value = normalized
        }
    }

    fun clearScannedVin() {
        _scannedVin.value = ""
    }

    /** Minimal VehicleInfo built from the scanned VIN alone. */
    fun scannedVehicleInfo(): VehicleInfo = VehicleInfo(vin = _scannedVin.value)
}
