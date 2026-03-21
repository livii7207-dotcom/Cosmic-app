package com.ais.vehiclediagnostics.domain.model

data class VehicleInfo(
    val vin: String = "",
    val make: String = "",
    val model: String = "",
    val year: Int = 0,
    val engineDisplacement: String = "",
    val fuelType: String = "",
    val protocol: OBDProtocol = OBDProtocol.AUTO,
    val ecuAddress: String = ""
) {
    val displayName: String
        get() = if (year > 0 && make.isNotEmpty()) "$year $make $model" else "Unknown Vehicle"

    val hasVin: Boolean get() = vin.length == 17
}

data class VehicleSession(
    val sessionId: String,
    val startTime: Long = System.currentTimeMillis(),
    val vehicleInfo: VehicleInfo = VehicleInfo(),
    val adapterCapability: AdapterCapability = AdapterCapability(),
    val isActive: Boolean = true
)
