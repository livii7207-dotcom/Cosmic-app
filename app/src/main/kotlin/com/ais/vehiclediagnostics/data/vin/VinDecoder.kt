package com.ais.vehiclediagnostics.data.vin

import com.ais.vehiclediagnostics.data.local.LocalStore
import com.ais.vehiclediagnostics.domain.model.VehicleInfo
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

/**
 * VinDecoder: turns a 17-character VIN into real vehicle details using
 * NHTSA's free vPIC API (no key, no account):
 *   GET https://vpic.nhtsa.dot.gov/api/vehicles/DecodeVinValues/{vin}?format=json
 *
 * vPIC is US-market data and works best for 1981+ vehicles; older cars
 * and some imports decode partially or not at all. That is fine — every
 * field here is best-effort, blanks stay blank, and nothing is invented.
 *
 * Offline / failure behavior: the raw JSON response is cached per VIN in
 * LocalStore, so a car decoded once keeps its details with no signal.
 * With no cache and no network, decode() returns a minimal VehicleInfo
 * carrying only the model year from VIN position 10 (VinValidator) —
 * the existing offline logic — and never throws, so the scan flow is
 * never blocked waiting on the network.
 */
@Singleton
class VinDecoder @Inject constructor(
    private val httpClient: OkHttpClient,
    private val localStore: LocalStore
) {

    /** Decode [vin]; never throws. See class doc for fallback behavior. */
    suspend fun decode(vin: String): VehicleInfo {
        val normalized = VinValidator.normalize(vin)
        if (!VinValidator.isValidStructure(normalized)) {
            return VehicleInfo(vin = normalized)
        }
        // Cache first: instant, offline, and kind to a free public API.
        localStore.getCachedVinDecode(normalized)?.let { cached ->
            parse(normalized, cached)?.let { return it }
        }
        val json = fetch(normalized)
        if (json != null) {
            parse(normalized, json)?.let { decoded ->
                localStore.putCachedVinDecode(normalized, json)
                return decoded
            }
        }
        // Offline fallback: model year from the VIN itself, nothing else.
        return VehicleInfo(
            vin = normalized,
            year = VinValidator.modelYear(normalized) ?: 0
        )
    }

    private suspend fun fetch(vin: String): String? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("https://vpic.nhtsa.dot.gov/api/vehicles/DecodeVinValues/$vin?format=json")
                .header("Accept", "application/json")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) null else response.body?.string()
            }
        } catch (_: Exception) {
            null
        }
    }

    /** Parse a DecodeVinValues response; null if it carries no usable identity. */
    private fun parse(vin: String, json: String): VehicleInfo? {
        return try {
            val results = JsonParser.parseString(json).asJsonObject
                .getAsJsonArray("Results") ?: return null
            if (results.size() == 0) return null
            val r = results[0].asJsonObject
            fun field(name: String): String {
                val el = r.get(name) ?: return ""
                if (el.isJsonNull) return ""
                val value = el.asString.trim()
                // vPIC uses "Not Applicable" / "0" as empty markers.
                return if (value.equals("Not Applicable", ignoreCase = true)) "" else value
            }
            val make = titleCase(field("Make"))
            val model = titleCase(field("Model"))
            val year = field("ModelYear").toIntOrNull()
                ?: VinValidator.modelYear(vin) ?: 0
            if (make.isBlank() && model.isBlank()) return null
            val displacement = field("DisplacementL")
            VehicleInfo(
                vin = vin,
                make = make,
                model = model,
                year = year,
                engineDisplacement = if (displacement.isBlank()) "" else "${displacement}L",
                fuelType = field("FuelTypePrimary"),
                trim = field("Trim"),
                bodyClass = field("BodyClass"),
                engineCylinders = field("EngineCylinders"),
                driveType = field("DriveType"),
                transmission = field("TransmissionStyle"),
                plantCity = titleCase(field("PlantCity")),
                plantCountry = titleCase(field("PlantCountry")),
                gvwr = field("GVWR"),
                vehicleType = field("VehicleType"),
                doors = field("Doors"),
                brakeSystem = field("BrakeSystemType")
            )
        } catch (_: Exception) {
            null
        }
    }

    /** vPIC shouts some values ("HONDA", "CIVIC"); present them normally. */
    private fun titleCase(raw: String): String {
        if (raw.isBlank()) return raw
        val acronyms = setOf("GMC", "BMW", "VW", "AMG", "SRT", "USA")
        return raw.split(" ").joinToString(" ") { word ->
            val upper = word.uppercase()
            when {
                upper in acronyms -> upper
                word.any { it.isDigit() } -> word // "F-150", "CR-V" stay as-is
                else -> word.lowercase().replaceFirstChar { it.uppercase() }
            }
        }
    }
}

/**
 * Fill this VehicleInfo's blank fields from a decoded one (same VIN).
 * Existing non-blank values win — data read from the car itself is
 * never overwritten by a database lookup.
 */
fun VehicleInfo.mergedWith(decoded: VehicleInfo): VehicleInfo {
    if (decoded.vin.isNotBlank() && vin.isNotBlank() &&
        !decoded.vin.equals(vin, ignoreCase = true)
    ) return this
    fun pick(current: String, fallback: String) = current.ifBlank { fallback }
    return copy(
        vin = pick(vin, decoded.vin),
        make = pick(make, decoded.make),
        model = pick(model, decoded.model),
        year = if (year > 0) year else decoded.year,
        engineDisplacement = pick(engineDisplacement, decoded.engineDisplacement),
        fuelType = pick(fuelType, decoded.fuelType),
        trim = pick(trim, decoded.trim),
        bodyClass = pick(bodyClass, decoded.bodyClass),
        engineCylinders = pick(engineCylinders, decoded.engineCylinders),
        driveType = pick(driveType, decoded.driveType),
        transmission = pick(transmission, decoded.transmission),
        plantCity = pick(plantCity, decoded.plantCity),
        plantCountry = pick(plantCountry, decoded.plantCountry),
        gvwr = pick(gvwr, decoded.gvwr),
        vehicleType = pick(vehicleType, decoded.vehicleType),
        doors = pick(doors, decoded.doors),
        brakeSystem = pick(brakeSystem, decoded.brakeSystem)
    )
}
