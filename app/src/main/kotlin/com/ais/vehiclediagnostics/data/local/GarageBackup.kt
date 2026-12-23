package com.ais.vehiclediagnostics.data.local

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken

/**
 * Garage backup / restore: one JSON file the user saves anywhere
 * (Files, Drive, email) and can restore on this or a new phone.
 * Covers vehicle profiles, saved scan reports, trips, the active
 * vehicle and gas price. Saved keys / cut codes are deliberately
 * NOT in the backup — they stay encrypted on the phone (VaultCrypto)
 * and never leave in a plain file. Restore merges by id and never
 * deletes anything already on the phone.
 */
object GarageBackup {
    private const val SCHEMA = "cosmic-garage-backup"
    private const val VERSION = 1
    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()

    data class RestoreResult(
        val vehicles: Int,
        val reports: Int,
        val trips: Int
    )

    fun exportJson(store: LocalStore): String {
        val root = JsonObject()
        root.addProperty("schema", SCHEMA)
        root.addProperty("version", VERSION)
        root.addProperty("exportedAt", System.currentTimeMillis())
        root.add("profiles", gson.toJsonTree(store.getProfiles()))
        root.add("reports", gson.toJsonTree(store.getReports()))
        root.add("trips", gson.toJsonTree(store.getTrips()))
        store.getActiveProfileId()?.let { root.addProperty("activeProfileId", it) }
        store.getGasPriceText().takeIf { it.isNotBlank() }
            ?.let { root.addProperty("gasPrice", it) }
        return gson.toJson(root)
    }

    /** Returns null when the file is not a Cosmic garage backup. */
    fun restoreJson(store: LocalStore, text: String): RestoreResult? {
        val root = try {
            JsonParser.parseString(text).asJsonObject
        } catch (_: Exception) {
            return null
        }
        if (root.get("schema")?.asString != SCHEMA) return null
        if ((root.get("version")?.asInt ?: 0) > VERSION) return null

        fun <T> list(name: String, type: java.lang.reflect.Type): List<T> =
            try {
                (gson.fromJson<List<T>>(root.get(name), type) as List<T?>?)
                    ?.filterNotNull() ?: emptyList()
            } catch (_: Exception) {
                emptyList()
            }

        val profiles = list<VehicleProfile>(
            "profiles", object : TypeToken<List<VehicleProfile>>() {}.type
        ).filter { !it.id.isNullOrBlank() }
        val existingProfiles = store.getProfiles().map { it.id }.toSet()
        var vehicles = 0
        profiles.forEach { profile ->
            store.saveProfile(
                profile.copy(
                    nickname = profile.nickname ?: "",
                    vin = profile.vin ?: "",
                    year = profile.year ?: "",
                    carDescription = profile.carDescription ?: ""
                )
            )
            if (profile.id !in existingProfiles) vehicles++
        }

        val reports = list<SavedReport>(
            "reports", object : TypeToken<List<SavedReport>>() {}.type
        ).filter { !it.id.isNullOrBlank() }
        val existingReports = store.getReports().map { it.id }.toSet()
        var reportCount = 0
        // Oldest first so addReport's newest-first order is preserved.
        reports.sortedBy { it.createdAt }.forEach { report ->
            if (report.id !in existingReports) {
                store.addReport(
                    report.copy(
                        vin = report.vin ?: "",
                        vehicleLabel = report.vehicleLabel ?: "",
                        codes = (report.codes as List<String?>?)
                            ?.filterNotNull() ?: emptyList(),
                        summary = report.summary ?: ""
                    )
                )
                reportCount++
            }
        }

        val trips = list<TripRecord>(
            "trips", object : TypeToken<List<TripRecord>>() {}.type
        ).filter { !it.id.isNullOrBlank() }
        val existingTrips = store.getTrips().map { it.id }.toSet()
        var tripCount = 0
        trips.sortedBy { it.startTime }.forEach { trip ->
            if (trip.id !in existingTrips) {
                store.addTrip(trip.copy(vin = trip.vin ?: ""))
                tripCount++
            }
        }

        root.get("activeProfileId")?.asString?.let { id ->
            if (store.getProfiles().any { it.id == id }) {
                store.setActiveProfileId(id)
            }
        }
        root.get("gasPrice")?.asString?.takeIf { it.isNotBlank() }
            ?.let { store.setGasPrice(it) }

        return RestoreResult(vehicles, reportCount, tripCount)
    }
}
