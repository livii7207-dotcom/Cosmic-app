package com.ais.vehiclediagnostics.data.recalls

import com.ais.vehiclediagnostics.data.local.LocalStore
import com.ais.vehiclediagnostics.data.notifications.CosmicNotifications
import com.ais.vehiclediagnostics.data.vin.VinDecoder
import com.ais.vehiclediagnostics.data.vin.VinValidator
import com.ais.vehiclediagnostics.domain.model.VehicleInfo
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

/** One NHTSA recall campaign, exactly as the API reported it. */
data class VehicleRecall(
    val campaignNumber: String = "",
    val component: String = "",
    val summary: String = "",
    val consequence: String = "",
    val remedy: String = "",
    /** As reported by NHTSA (dd/MM/yyyy); shown as-is, never re-parsed. */
    val reportReceivedDate: String = "",
    val parkIt: Boolean = false,
    val parkOutSide: Boolean = false,
    val overTheAirUpdate: Boolean = false
)

enum class RecallStatus {
    /** NHTSA listed at least one campaign for this year/make/model. */
    FOUND,
    /** NHTSA was actually asked (or a saved answer exists) and listed none. */
    NONE_FOUND,
    /** No honest answer: not decoded yet, or offline with nothing saved. */
    UNAVAILABLE
}

data class RecallResult(
    val status: RecallStatus,
    val recalls: List<VehicleRecall> = emptyList(),
    /** "2019 Honda Civic" — the year/make/model that was checked. */
    val vehicleLabel: String = "",
    /** When NHTSA's answer was fetched (0 = never). */
    val checkedAtMs: Long = 0L,
    /** True when this is the saved answer, not a fresh fetch. */
    val fromCache: Boolean = false,
    /** Plain reason when [status] is UNAVAILABLE. */
    val message: String = ""
)

private data class CachedRecalls(
    val checkedAtMs: Long = 0L,
    val vehicleLabel: String = "",
    val recalls: List<VehicleRecall> = emptyList()
)

/**
 * Safety-recall check against NHTSA's free recalls API (no key):
 *   GET https://api.nhtsa.gov/recalls/recallsByVehicle
 *       ?make={make}&model={model}&modelYear={year}
 *
 * Honest scope: this API is keyed by year/make/model, NOT by VIN, so a
 * listed campaign means "recalls exist for this model" — it does not
 * prove this exact car is affected or still unrepaired. The UI says so
 * and keeps the nhtsa.gov VIN lookup one tap away for confirmation.
 *
 * Offline behavior: every answer (including "none listed") is cached
 * per year/make/model in LocalStore. A fresh-enough cache is served
 * without a network call; a failed fetch falls back to the saved
 * answer, labelled with its date; offline with nothing saved is
 * UNAVAILABLE — never dressed up as "no recalls".
 *
 * Notification: when campaigns are found, CosmicNotifications posts
 * once per distinct campaign set per vehicle, so re-saving the same
 * VIN or re-checking manually does not re-alert for the same list.
 */
@Singleton
class RecallRepository @Inject constructor(
    private val httpClient: OkHttpClient,
    private val localStore: LocalStore,
    private val vinDecoder: VinDecoder,
    private val notifications: CosmicNotifications
) {
    private val gson = Gson()
    // Serializes checks so the on-save check and the VIN card's check
    // cannot race into two fetches / two notifications for one car.
    private val mutex = Mutex()

    companion object {
        /** Saved answers younger than this are served without fetching. */
        private const val CACHE_FRESH_MS = 7L * 24 * 60 * 60 * 1000
    }

    /** Decode [vin] (cache-first, via VinDecoder), then check its recalls. */
    suspend fun checkByVin(vin: String, forceRefresh: Boolean = false): RecallResult {
        val normalized = VinValidator.normalize(vin)
        if (!VinValidator.isValidStructure(normalized)) {
            return RecallResult(
                status = RecallStatus.UNAVAILABLE,
                message = "No VIN to check yet"
            )
        }
        return checkVehicle(vinDecoder.decode(normalized), forceRefresh)
    }

    /**
     * Check recalls for an already-decoded vehicle. Never throws.
     * [forceRefresh] is the manual "Check again" tap: it always asks
     * NHTSA, but still falls back to the saved answer if offline.
     */
    suspend fun checkVehicle(info: VehicleInfo, forceRefresh: Boolean = false): RecallResult =
        mutex.withLock {
            val label = listOf(
                if (info.year > 0) info.year.toString() else "",
                info.make, info.model
            ).filter { it.isNotBlank() }.joinToString(" ")
            if (info.year <= 0 || info.make.isBlank() || info.model.isBlank()) {
                return@withLock RecallResult(
                    status = RecallStatus.UNAVAILABLE,
                    vehicleLabel = label,
                    message = "Year, make and model aren't decoded yet — " +
                        "connect once so Cosmic can look this car up"
                )
            }
            val cacheKey = cacheKey(info.year, info.make, info.model)
            val cached = readCache(cacheKey)
            if (!forceRefresh && cached != null &&
                System.currentTimeMillis() - cached.checkedAtMs < CACHE_FRESH_MS
            ) {
                val result = cached.toResult(fromCache = true)
                notifyIfNew(cacheKey, result)
                return@withLock result
            }
            val fetched = fetch(info.year, info.make, info.model)
            if (fetched != null) {
                val fresh = CachedRecalls(
                    checkedAtMs = System.currentTimeMillis(),
                    vehicleLabel = label,
                    recalls = fetched
                )
                localStore.putCachedRecallJson(cacheKey, gson.toJson(fresh))
                val result = fresh.toResult(fromCache = false)
                notifyIfNew(cacheKey, result)
                result
            } else if (cached != null) {
                // Offline / API down, but a saved answer exists: show
                // it with its date instead of pretending it's fresh.
                val result = cached.toResult(fromCache = true)
                notifyIfNew(cacheKey, result)
                result
            } else {
                RecallResult(
                    status = RecallStatus.UNAVAILABLE,
                    vehicleLabel = label,
                    message = "Couldn't reach NHTSA and no saved result " +
                        "for this car yet — check your connection and try again"
                )
            }
        }

    private fun CachedRecalls.toResult(fromCache: Boolean): RecallResult = RecallResult(
        status = if (recalls.isEmpty()) RecallStatus.NONE_FOUND else RecallStatus.FOUND,
        recalls = recalls,
        vehicleLabel = vehicleLabel ?: "",
        checkedAtMs = checkedAtMs,
        fromCache = fromCache
    )

    /** Post once per distinct campaign set; identical re-checks stay silent. */
    private fun notifyIfNew(cacheKey: String, result: RecallResult) {
        if (result.status != RecallStatus.FOUND) return
        val campaignSet = result.recalls
            .map { it.campaignNumber }.filter { it.isNotBlank() }
            .sorted().joinToString(",")
        if (campaignSet.isBlank()) return
        if (localStore.getLastNotifiedRecallSet(cacheKey) == campaignSet) return
        localStore.putLastNotifiedRecallSet(cacheKey, campaignSet)
        notifications.recallAlert(
            vehicleLabel = result.vehicleLabel,
            count = result.recalls.size,
            firstComponent = result.recalls.firstOrNull()?.component
        )
    }

    private fun cacheKey(year: Int, make: String, model: String): String =
        listOf(year.toString(), make, model)
            .joinToString("_") { it.trim().lowercase() }
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')

    private fun readCache(cacheKey: String): CachedRecalls? {
        val json = localStore.getCachedRecallJson(cacheKey) ?: return null
        return try {
            val parsed = gson.fromJson(json, CachedRecalls::class.java) ?: return null
            // Gson can leave nulls inside non-null Kotlin types.
            parsed.copy(
                vehicleLabel = parsed.vehicleLabel ?: "",
                recalls = (parsed.recalls as List<VehicleRecall?>?)
                    ?.filterNotNull()
                    ?.map { recall ->
                        recall.copy(
                            campaignNumber = recall.campaignNumber ?: "",
                            component = recall.component ?: "",
                            summary = recall.summary ?: "",
                            consequence = recall.consequence ?: "",
                            remedy = recall.remedy ?: "",
                            reportReceivedDate = recall.reportReceivedDate ?: ""
                        )
                    } ?: emptyList()
            )
        } catch (_: Exception) {
            null
        }
    }

    /** Null = could not get an answer (offline, HTTP error, bad JSON). */
    private suspend fun fetch(year: Int, make: String, model: String): List<VehicleRecall>? =
        withContext(Dispatchers.IO) {
            try {
                val url = "https://api.nhtsa.gov/recalls/recallsByVehicle".toHttpUrl()
                    .newBuilder()
                    .addQueryParameter("make", make)
                    .addQueryParameter("model", model)
                    .addQueryParameter("modelYear", year.toString())
                    .build()
                val request = Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) null
                    else response.body?.string()?.let { parse(it) }
                }
            } catch (_: Exception) {
                null
            }
        }

    /**
     * Parse a recallsByVehicle envelope: {Count, Message, results:[…]}.
     * Field casing varies across NHTSA endpoints, so read defensively.
     * An empty results array is a real answer ("none listed"), kept
     * distinct from a parse failure (null).
     */
    private fun parse(json: String): List<VehicleRecall>? {
        return try {
            val root = JsonParser.parseString(json).asJsonObject
            val results = root.getAsJsonArray("results")
                ?: root.getAsJsonArray("Results")
                ?: return null
            results.mapNotNull { element ->
                val r = element.takeIf { it.isJsonObject }?.asJsonObject
                    ?: return@mapNotNull null
                VehicleRecall(
                    campaignNumber = r.stringField("NHTSACampaignNumber"),
                    component = r.stringField("Component"),
                    summary = r.stringField("Summary"),
                    // NHTSA's own spelling has varied ("Conequence" in
                    // the flat file); accept either, invent neither.
                    consequence = r.stringField("Consequence")
                        .ifBlank { r.stringField("Conequence") },
                    remedy = r.stringField("Remedy"),
                    reportReceivedDate = r.stringField("ReportReceivedDate"),
                    parkIt = r.booleanField("ParkIt", "parkIt"),
                    parkOutSide = r.booleanField("ParkOutSide", "parkOutSide"),
                    overTheAirUpdate = r.booleanField("overTheAirUpdate", "OverTheAirUpdate")
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun JsonObject.stringField(name: String): String {
        val element = get(name) ?: return ""
        if (element.isJsonNull) return ""
        return try {
            element.asString.trim()
        } catch (_: Exception) {
            ""
        }
    }

    private fun JsonObject.booleanField(vararg names: String): Boolean {
        for (name in names) {
            val element = get(name) ?: continue
            if (element.isJsonNull) continue
            try {
                return element.asBoolean
            } catch (_: Exception) {
                // Try the next casing.
            }
        }
        return false
    }
}
