package com.ais.vehiclediagnostics.data.vehicle

import android.content.Context
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.ais.vehiclediagnostics.domain.model.VehicleInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class VinDecodeRepository @Inject constructor(
    private val okHttpClient: OkHttpClient,
    @ApplicationContext private val context: Context
) {
    private val gson = Gson()

    private fun prefs() = context.getSharedPreferences("vin_cache", Context.MODE_PRIVATE)

    private fun readCache(vin: String): VehicleInfo? {
        val p = prefs()
        val make = p.getString("${vin}_make", null) ?: return null
        return VehicleInfo(
            vin   = vin,
            make  = make,
            model = p.getString("${vin}_model", "") ?: "",
            year  = p.getInt("${vin}_year", 0),
            engineDisplacement = p.getString("${vin}_engine", "") ?: "",
            fuelType = p.getString("${vin}_fuel", "") ?: ""
        )
    }

    private fun writeCache(vin: String, info: VehicleInfo) {
        prefs().edit()
            .putString("${vin}_make",   info.make)
            .putString("${vin}_model",  info.model)
            .putInt("${vin}_year",      info.year)
            .putString("${vin}_engine", info.engineDisplacement)
            .putString("${vin}_fuel",   info.fuelType)
            .apply()
    }

    suspend fun decode(vin: String): Result<VehicleInfo> = withContext(Dispatchers.IO) {
        readCache(vin)?.let { return@withContext Result.success(it) }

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
                vin   = vin,
                make  = make,
                model = field("Model") ?: "",
                year  = field("Model Year")?.toIntOrNull() ?: 0,
                engineDisplacement = field("Engine Displacement (L)") ?: "",
                fuelType = field("Fuel Type - Primary") ?: ""
            ).also { writeCache(vin, it) }
        }
    }
}

private data class NhtsaResponse(@SerializedName("Results") val results: List<NhtsaResult>?)
private data class NhtsaResult(
    @SerializedName("Variable") val variable: String,
    @SerializedName("Value") val value: String
)
