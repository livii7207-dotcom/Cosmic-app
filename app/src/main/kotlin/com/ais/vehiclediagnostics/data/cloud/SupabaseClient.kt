package com.ais.vehiclediagnostics.data.cloud

import android.content.Context
import com.ais.vehiclediagnostics.BuildConfig
import com.ais.vehiclediagnostics.data.local.LocalStore
import com.ais.vehiclediagnostics.data.local.VaultCrypto
import com.ais.vehiclediagnostics.data.local.SavedReport
import com.ais.vehiclediagnostics.data.local.VehicleProfile
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Cosmic account server = Liv's Supabase project.
 *
 * Only the project URL and the PUBLISHABLE key live in the app.
 * A publishable key is designed to ship in client apps; row-level
 * security in supabase/schema.sql is what protects each account's
 * rows. The service-role / secret key must NEVER be in the app,
 * in chat, or in the repo — it bypasses RLS.
 *
 * Auth paths (all real, no fake accounts):
 *  - Google: Credential Manager gives a Google ID token, exchanged
 *    here for a Supabase session (needs the Google provider enabled
 *    in the Supabase dashboard — docs/supabase-setup.md).
 *  - Email + password: Supabase Auth signup / password grant.
 *  - Passkey: still needs a verified relying-party domain +
 *    assetlinks + server challenge endpoints; the Profile row says
 *    so plainly instead of pretending.
 *
 * Sync: profile row + garage vehicles + scan reports upsert to
 * Postgres under RLS, and server rows missing on this phone are
 * pulled back into LocalStore. Local data is never deleted by sync.
 */
@Singleton
class SupabaseClient @Inject constructor(
    @ApplicationContext context: Context,
    private val localStore: LocalStore
) {
    private val prefs = context.getSharedPreferences("cosmic_supabase", Context.MODE_PRIVATE)

    // Session tokens / user id / email encrypted at rest
    // (AES-256-GCM, Android Keystore); legacy plaintext migrates
    // on first read. Expiry timestamp is not sensitive.
    init {
        // Protect login tokens immediately, including a refresh token
        // that might not be read until the access token expires.
        VaultCrypto.migrateEncryptedPrefs(
            prefs,
            listOf(KEY_ACCESS, KEY_REFRESH, KEY_USER_ID, KEY_EMAIL)
        )
    }

    private fun readSecret(key: String): String? =
        VaultCrypto.readEncryptedPref(prefs, key)
    private fun writeSecret(key: String, value: String): Boolean =
        VaultCrypto.writeEncryptedPref(prefs, key, value)
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
    private val jsonType = "application/json".toMediaType()

    val configured: Boolean
        get() = BuildConfig.SUPABASE_URL.isNotBlank() &&
            BuildConfig.SUPABASE_PUBLISHABLE_KEY.isNotBlank()

    data class Session(val userId: String, val email: String)

    fun currentSession(): Session? {
        val userId = readSecret(KEY_USER_ID)?.takeIf { it.isNotBlank() } ?: return null
        if (readSecret(KEY_ACCESS).isNullOrBlank()) return null
        return Session(userId, readSecret(KEY_EMAIL) ?: "")
    }

    /** Exchange a Google ID token for a Supabase session. */
    suspend fun signInWithGoogleIdToken(idToken: String, nonce: String): Session {
        val body = JSONObject()
            .put("provider", "google")
            .put("id_token", idToken)
            .put("nonce", nonce)
        return storeSession(postAuth("/auth/v1/token?grant_type=id_token", body))
    }

    /** Email sign-up. Returns null when Supabase requires email confirmation first. */
    suspend fun signUpWithEmail(email: String, password: String): Session? {
        val body = JSONObject().put("email", email).put("password", password)
        val json = postAuth("/auth/v1/signup", body)
        return if (json.has("access_token")) storeSession(json) else null
    }

    suspend fun signInWithEmail(email: String, password: String): Session {
        val body = JSONObject().put("email", email).put("password", password)
        return storeSession(postAuth("/auth/v1/token?grant_type=password", body))
    }

    suspend fun signOut() {
        val access = readSecret(KEY_ACCESS)
        if (!access.isNullOrBlank()) {
            runCatching {
                withContext(Dispatchers.IO) {
                    val req = Request.Builder()
                        .url(BuildConfig.SUPABASE_URL + "/auth/v1/logout")
                        .header("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
                        .header("Authorization", "Bearer $access")
                        .post("{}".toRequestBody(jsonType))
                        .build()
                    http.newCall(req).execute().close()
                }
            }
        }
        prefs.edit().clear().apply()
    }

    /**
     * Push profile + garage + reports, then pull server rows this
     * phone doesn't have. Returns a plain summary for the UI.
     */
    suspend fun syncNow(displayName: String, email: String): String {
        val session = currentSession() ?: error("Not signed in to Cosmic cloud")
        val access = validAccessToken()

        val profileRow = JSONArray().put(
            JSONObject()
                .put("id", session.userId)
                .put("display_name", displayName)
                .put("email", email.ifBlank { session.email })
                .put("terms_version", localStore.legalVersion())
                .put("terms_accepted_at_ms", localStore.legalAcceptedAtMs())
        )
        upsert(access, "profiles", "id", profileRow)

        val vehicles = localStore.getProfiles()
        if (vehicles.isNotEmpty()) {
            val rows = JSONArray()
            vehicles.forEach { p ->
                rows.put(
                    JSONObject()
                        .put("user_id", session.userId)
                        .put("local_id", p.id)
                        .put("nickname", p.nickname)
                        .put("vin", p.vin)
                        .put("year", p.year)
                        .put("car_description", p.carDescription)
                        .put("last_dtc_count", p.lastDtcCount)
                        .put("last_battery_volts", p.lastBatteryVolts ?: JSONObject.NULL)
                        .put("last_incomplete_readiness", p.lastIncompleteReadiness)
                        .put("last_checked_at", p.lastCheckedAt)
                )
            }
            upsert(access, "garage_vehicles", "user_id,local_id", rows)
        }

        val reports = localStore.getReports()
        if (reports.isNotEmpty()) {
            val rows = JSONArray()
            reports.forEach { r ->
                rows.put(
                    JSONObject()
                        .put("user_id", session.userId)
                        .put("local_id", r.id)
                        .put("created_at_ms", r.createdAt)
                        .put("vin", r.vin)
                        .put("vehicle_label", r.vehicleLabel)
                        .put("codes", JSONArray(r.codes))
                        .put("codes_read", r.codesRead)
                        .put("summary", r.summary)
                )
            }
            upsert(access, "scan_reports", "user_id,local_id", rows)
        }

        // Pull anything saved from another phone.
        var pulledVehicles = 0
        val localIds = vehicles.map { it.id }.toSet()
        val remoteVehicles = getRows(access, "garage_vehicles")
        for (i in 0 until remoteVehicles.length()) {
            val row = remoteVehicles.getJSONObject(i)
            val localId = row.optString("local_id")
            if (localId.isBlank() || localId in localIds) continue
            localStore.saveProfile(
                VehicleProfile(
                    id = localId,
                    nickname = row.optString("nickname"),
                    vin = row.optString("vin"),
                    year = row.optString("year"),
                    carDescription = row.optString("car_description"),
                    lastDtcCount = row.optInt("last_dtc_count", -1),
                    lastBatteryVolts = if (row.isNull("last_battery_volts")) null
                        else row.optDouble("last_battery_volts"),
                    lastIncompleteReadiness = row.optInt("last_incomplete_readiness", -1),
                    lastCheckedAt = row.optLong("last_checked_at", 0L)
                )
            )
            pulledVehicles++
        }
        var pulledReports = 0
        val localReportIds = reports.map { it.id }.toSet()
        val remoteReports = getRows(access, "scan_reports")
        for (i in 0 until remoteReports.length()) {
            val row = remoteReports.getJSONObject(i)
            val localId = row.optString("local_id")
            if (localId.isBlank() || localId in localReportIds) continue
            val codesJson = row.optJSONArray("codes") ?: JSONArray()
            localStore.addReport(
                SavedReport(
                    id = localId,
                    createdAt = row.optLong("created_at_ms", 0L),
                    vin = row.optString("vin"),
                    vehicleLabel = row.optString("vehicle_label"),
                    codes = List(codesJson.length()) { codesJson.optString(it) },
                    codesRead = row.optBoolean("codes_read", true),
                    summary = row.optString("summary")
                )
            )
            pulledReports++
        }

        return "Synced: ${vehicles.size} vehicle(s), ${reports.size} report(s) up" +
            if (pulledVehicles + pulledReports > 0)
                "; $pulledVehicles vehicle(s), $pulledReports report(s) pulled down."
            else "."
    }

    /**
     * Bearer token for the ORION proxy: the Cosmic session when
     * signed in (higher rate limit), otherwise the publishable key
     * so guest ORION keeps working. Never throws.
     */
    suspend fun proxyBearerToken(): String {
        if (currentSession() == null) return BuildConfig.SUPABASE_PUBLISHABLE_KEY
        return runCatching { validAccessToken() }
            .getOrDefault(BuildConfig.SUPABASE_PUBLISHABLE_KEY)
    }

    // ── internals ──

    private suspend fun validAccessToken(): String {
        val expiresAt = prefs.getLong(KEY_EXPIRES_AT, 0L)
        val access = readSecret(KEY_ACCESS)
        if (!access.isNullOrBlank() && System.currentTimeMillis() / 1000 < expiresAt - 60) {
            return access
        }
        val refresh = readSecret(KEY_REFRESH)
            ?: error("Cosmic cloud session expired — sign in again")
        val body = JSONObject().put("refresh_token", refresh)
        storeSession(postAuth("/auth/v1/token?grant_type=refresh_token", body))
        return readSecret(KEY_ACCESS)
            ?: error("Cosmic cloud session expired — sign in again")
    }

    private fun storeSession(json: JSONObject): Session {
        val user = json.optJSONObject("user") ?: JSONObject()
        val userId = user.optString("id")
        check(userId.isNotBlank() && json.has("access_token")) {
            "Supabase did not return a session"
        }
        val expiresAt = json.optLong("expires_at", 0L).takeIf { it > 0 }
            ?: (System.currentTimeMillis() / 1000 + json.optLong("expires_in", 3600L))
        val stored = listOf(
            writeSecret(KEY_ACCESS, json.optString("access_token")),
            writeSecret(KEY_REFRESH, json.optString("refresh_token")),
            writeSecret(KEY_USER_ID, userId),
            writeSecret(KEY_EMAIL, user.optString("email"))
        ).all { it }
        check(stored) {
            // Never retain a partial or plaintext login session.
            prefs.edit().clear().commit()
            "Could not securely store the Cosmic session"
        }
        prefs.edit().putLong(KEY_EXPIRES_AT, expiresAt).commit()
        return Session(userId, user.optString("email"))
    }

    private suspend fun postAuth(path: String, body: JSONObject): JSONObject =
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url(BuildConfig.SUPABASE_URL + path)
                .header("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
                .post(body.toString().toRequestBody(jsonType))
                .build()
            http.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                val json = runCatching { JSONObject(text) }.getOrElse { JSONObject() }
                if (!resp.isSuccessful) {
                    val msg = json.optString("msg")
                        .ifBlank { json.optString("error_description") }
                        .ifBlank { json.optString("message") }
                        .ifBlank { "Supabase error ${resp.code}" }
                    error(msg)
                }
                json
            }
        }

    private suspend fun upsert(access: String, table: String, onConflict: String, rows: JSONArray) {
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url("${BuildConfig.SUPABASE_URL}/rest/v1/$table?on_conflict=$onConflict")
                .header("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
                .header("Authorization", "Bearer $access")
                .header("Prefer", "resolution=merge-duplicates,return=minimal")
                .post(rows.toString().toRequestBody(jsonType))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val text = resp.body?.string().orEmpty()
                    error(
                        if (resp.code == 404 || text.contains("does not exist"))
                            "Cloud tables aren't set up yet — paste supabase/schema.sql into the Supabase SQL editor (docs/supabase-setup.md)."
                        else "Sync to $table failed (${resp.code})."
                    )
                }
            }
        }
    }

    private suspend fun getRows(access: String, table: String): JSONArray =
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url("${BuildConfig.SUPABASE_URL}/rest/v1/$table?select=*")
                .header("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
                .header("Authorization", "Bearer $access")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("Reading $table failed (${resp.code}).")
                runCatching { JSONArray(text) }.getOrElse { JSONArray() }
            }
        }

    private companion object {
        const val KEY_ACCESS = "access_token"
        const val KEY_REFRESH = "refresh_token"
        const val KEY_EXPIRES_AT = "expires_at"
        const val KEY_USER_ID = "user_id"
        const val KEY_EMAIL = "email"
    }
}
