package com.ais.vehiclediagnostics.data.vin

import com.ais.vehiclediagnostics.data.recalls.RecallRepository
import com.ais.vehiclediagnostics.domain.model.VehicleInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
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
 * Saving a VIN also kicks off a background NHTSA vPIC decode (VinDecoder,
 * cached per VIN, offline-safe). The result lands on [decodedInfo] so
 * home / Security / PrePurchase can show the actual car — year, make,
 * model, trim, body class, engine — the moment it is known. Decoding
 * never blocks the scan flow and never invents data: offline with no
 * cache, decodedInfo carries only the model year from the VIN itself.
 *
 * Saving a VIN also checks NHTSA safety recalls for the decoded
 * year/make/model (RecallRepository, cached offline); if campaigns
 * are listed, CosmicNotifications alerts once per campaign set.
 *
 * The VIN still does NOT reveal live fault codes, key codes or start
 * codes for that specific car — those require an OBD read (or a code
 * the user types in).
 */
@Singleton
class VehicleIdentityRepository @Inject constructor(
    private val vinDecoder: VinDecoder,
    private val recallRepository: RecallRepository
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _scannedVin = MutableStateFlow("")
    val scannedVin: StateFlow<String> = _scannedVin.asStateFlow()

    /** Latest vPIC decode (scanned, typed, or OBD-read VIN). */
    private val _decodedInfo = MutableStateFlow(VehicleInfo())
    val decodedInfo: StateFlow<VehicleInfo> = _decodedInfo.asStateFlow()

    /**
     * Save a validated 17-character VIN from the camera scan / manual
     * entry. Decodes in the background, then checks NHTSA recalls for
     * the decoded year/make/model (notification if listed; cached
     * offline). Neither step blocks the scan flow.
     */
    fun saveScannedVin(vin: String) {
        val normalized = VinValidator.normalize(vin)
        if (!VinValidator.isValidStructure(normalized)) return
        _scannedVin.value = normalized
        scope.launch {
            val decoded = vinDecoder.decode(normalized)
            if (_scannedVin.value.equals(normalized, ignoreCase = true)) {
                _decodedInfo.value = decoded
                // Only alert for the car still saved — a slow check
                // must not notify about a VIN already replaced.
                recallRepository.checkVehicle(decoded)
            }
        }
    }

    fun clearScannedVin() {
        _scannedVin.value = ""
        _decodedInfo.value = VehicleInfo()
    }

    /** Minimal VehicleInfo built from the scanned VIN alone. */
    fun scannedVehicleInfo(): VehicleInfo =
        VehicleInfo(vin = _scannedVin.value).mergedWith(_decodedInfo.value)

    /**
     * Decode any VIN (typed in PrePurchase, or read from the car over
     * OBD) and publish it on [decodedInfo]. Fire-and-forget: callers
     * collect the flow instead of waiting on the network.
     */
    fun decodeInBackground(vin: String) {
        val normalized = VinValidator.normalize(vin)
        if (!VinValidator.isValidStructure(normalized)) return
        if (_decodedInfo.value.vin.equals(normalized, ignoreCase = true) &&
            _decodedInfo.value.make.isNotBlank()
        ) return // already decoded this car
        scope.launch {
            val decoded = vinDecoder.decode(normalized)
            // Only publish if this is still the VIN being asked about,
            // so a slow decode cannot overwrite a newer car details.
            if (_scannedVin.value.isBlank() ||
                _scannedVin.value.equals(normalized, ignoreCase = true) ||
                _decodedInfo.value.vin.isBlank()
            ) {
                _decodedInfo.value = decoded
            }
        }
    }
}
