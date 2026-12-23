package com.ais.vehiclediagnostics.domain.model

import androidx.compose.runtime.Immutable

@Immutable
data class VehicleInfo(
    val vin: String = "",
    val make: String = "",
    val model: String = "",
    val year: Int = 0,
    val engineDisplacement: String = "",
    val fuelType: String = "",
    val protocol: OBDProtocol = OBDProtocol.AUTO,
    val ecuAddress: String = "",
    // Decoded from the VIN via NHTSA vPIC (see VinDecoder). All
    // best-effort: blank means the database didn't say, never guessed.
    val trim: String = "",
    val bodyClass: String = "",
    val engineCylinders: String = "",
    val driveType: String = "",
    val transmission: String = "",
    val plantCity: String = "",
    val plantCountry: String = "",
    val gvwr: String = "",
    val vehicleType: String = "",
    val doors: String = "",
    val brakeSystem: String = ""
) {
    val displayName: String
        get() = if (year > 0 && make.isNotEmpty())
            listOf("$year", make, model, trim).filter { it.isNotBlank() }.joinToString(" ")
        else "Unknown Vehicle"

    val hasVin: Boolean get() = vin.length == 17
}

@Immutable
data class VehicleSession(
    val sessionId: String,
    val startTime: Long = System.currentTimeMillis(),
    val vehicleInfo: VehicleInfo = VehicleInfo(),
    val adapterCapability: AdapterCapability = AdapterCapability(),
    val isActive: Boolean = true
)
