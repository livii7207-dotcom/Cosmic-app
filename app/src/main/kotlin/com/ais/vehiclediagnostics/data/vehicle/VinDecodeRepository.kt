package com.ais.vehiclediagnostics.data.vehicle

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.ais.vehiclediagnostics.domain.model.VehicleInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class VinDecodeRepository @Inject constructor(private val okHttpClient: OkHttpClient) {

    private val gson = Gson()

    suspend fun decode(vin: String): Result<VehicleInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://vpic.nhtsa.dot.gov/api/vehicles/decodevin/$vin?format=json")
                .build()
            val body = okHttpClient.newCall(req).execute().use { it.body?.string() }
                ?: error("Empty response from NHTSA")

            val results = gson.fromJson(body, NhtsaResponse::class.java).results
                ?: error("No results in NHTSA response")

            fun field(name: String) = results
                .firstOrNull { it.variable.equals(name, ignoreCase = true) }
                ?.value?.takeIf { it.isNotBlank() && it != "Not Applicable" }

            val make = field("Make") ?: error("VIN not recognised — check the 17 characters and try again")
            VehicleInfo(
                vin = vin,
                make = make,
                model = field("Model") ?: "",
                year = field("Model Year")?.toIntOrNull() ?: 0,
                engineDisplacement = field("Engine Displacement (L)") ?: "",
                fuelType = field("Fuel Type - Primary") ?: ""
            )
        }
    }
}

private data class NhtsaResponse(@SerializedName("Results") val results: List<NhtsaResult>?)
private data class NhtsaResult(
    @SerializedName("Variable") val variable: String,
    @SerializedName("Value") val value: String
)
