package com.ais.vehiclediagnostics.data.local

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.compose.runtime.Immutable
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Local-only storage for the simple features: vehicle profiles,
 * trip history, saved keys and the gas price. Everything lives in
 * SharedPreferences on this phone — no server, no account, nothing
 * leaves the device. Gson (already a dependency) handles the lists.
 * Sensitive values (vehicle profiles/VINs, trips, reports, ORION
 * chats/facts, saved keys, adapter, caches) are encrypted at rest
 * via [VaultCrypto] (AES-256-GCM, Android Keystore); legacy
 * plaintext migrates on first read / startup sweep. Only plain
 * settings (theme, toggles, language) stay unencrypted.
 */
@Immutable
data class VehicleProfile(
    val id: String,
    val nickname: String,
    val vin: String,
    val year: String = "",
    val carDescription: String = "",
    /** -1 = never scanned. Updated after each health scan of this car. */
    val lastDtcCount: Int = -1,
    val lastBatteryVolts: Double? = null,
    /** -1 = unknown. */
    val lastIncompleteReadiness: Int = -1,
    val lastCheckedAt: Long = 0L
) {
    /** One plain line for the list: what needs attention, if anything. */
    val alertText: String
        get() = when {
            lastDtcCount < 0 -> "Not checked yet"
            lastDtcCount > 0 -> "Needs attention — $lastDtcCount fault code${if (lastDtcCount != 1) "s" else ""}"
            lastBatteryVolts != null && lastBatteryVolts < 11.8 -> "Battery low"
            lastIncompleteReadiness > 0 -> "$lastIncompleteReadiness emissions check${if (lastIncompleteReadiness != 1) "s" else ""} not finished"
            else -> "All clear"
        }
    val hasAlert: Boolean
        get() = lastDtcCount > 0 ||
            (lastBatteryVolts != null && lastBatteryVolts < 11.8) ||
            lastIncompleteReadiness > 0
}

@Immutable
data class TripRecord(
    val id: String,
    val startTime: Long,
    val endTime: Long,
    val distanceMiles: Double,
    /** Null when the car doesn't report fuel use — MPG is then unknown, not guessed. */
    val fuelGallons: Double?,
    val vin: String = ""
) {
    val mpg: Double? get() = if (fuelGallons != null && fuelGallons > 0) distanceMiles / fuelGallons else null
    val durationMinutes: Long get() = ((endTime - startTime) / 60_000L).coerceAtLeast(0L)
}

@Immutable
data class SavedKey(
    val id: String,
    val nickname: String,
    val carDescription: String,
    val vin: String,
    val keyType: String,
    /** Only ever what the user typed — never filled in by the app. */
    val cutCode: String = "",
    /** File name (in the app-private keyvault folder) of the key photo, if any. */
    val photoFileName: String? = null,
    /** User's own notes for this key/vehicle (fob type, battery, where the spare lives…). */
    val notes: String = ""
)

/** A saved scan/VIN snapshot for the garage drawer. Real data only. */
@Immutable
data class SavedReport(
    val id: String,
    val createdAt: Long,
    val vin: String = "",
    val vehicleLabel: String = "",
    /** Fault codes found; empty only when codes were actually read. */
    val codes: List<String> = emptyList(),
    val codesRead: Boolean = true,
    val summary: String = "",
    /**
     * Battery volts read at scan time; null when not read (and in
     * reports saved before this field existed — never backfilled
     * with a guessed value, so history graphs stay honest).
     */
    val batteryVolts: Double? = null
)

/** Last adapter that connected successfully, for auto-connect. */
/** One editable ORION memory fact, scoped to a VIN thread (or GENERAL). */
@Immutable
data class OrionMemoryFact(
    val id: String,
    val threadKey: String,
    val label: String,
    val value: String,
    val updatedAt: Long = 0L
)

@Immutable
data class LastAdapter(
    /** CLASSIC, BLE, WIFI or USB. */
    val type: String,
    val name: String = "",
    /** Bluetooth MAC for CLASSIC/BLE. */
    val address: String = "",
    val host: String = "",
    val port: Int = 0,
    val usbVendorId: Int = 0,
    val usbProductId: Int = 0
)

@Singleton
class LocalStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val appContext: Context = context.applicationContext
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()

    /**
     * In-memory mirror of the JSON-blob keys read/written via
     * [readList]/[writeList]. Trips, reports, ORION facts etc. are
     * re-read many times per session (every save re-reads its own
     * list to append/replace one entry); without this, each of
     * those re-reads re-parses the whole blob with Gson. The cache
     * is populated on first read and kept in sync on every write,
     * so it can never return stale data as long as every mutation
     * of a cached key goes through [writeList] or [evictListCache] —
     * see wipeOrionThread for the one place that removes a cached
     * key directly instead of via writeList.
     */
    private val listCache = java.util.Collections.synchronizedMap(
        mutableMapOf<String, List<Any?>>()
    )

    // Type-safe pref reads: a value stored as another type by an
    // older build (or the encryption migration) must return the
    // default, never ClassCastException during startup reads
    // (theme/outdoor/auto-connect are read before first frame).
    private fun safeBoolean(key: String, def: Boolean): Boolean =
        try { prefs.getBoolean(key, def) } catch (e: ClassCastException) {
            Log.e("CosmicStartup", "Pref $key wrong type; using default", e); def
        }
    private fun safeInt(key: String, def: Int): Int =
        try { prefs.getInt(key, def) } catch (e: ClassCastException) {
            Log.e("CosmicStartup", "Pref $key wrong type; using default", e); def
        }
    private fun safeLong(key: String, def: Long): Long =
        try { prefs.getLong(key, def) } catch (e: ClassCastException) {
            Log.e("CosmicStartup", "Pref $key wrong type; using default", e); def
        }
    private fun safeString(key: String, def: String?): String? =
        try { prefs.getString(key, def) } catch (e: ClassCastException) {
            Log.e("CosmicStartup", "Pref $key wrong type; using default", e); def
        }

    init {
        // Migration must never block opening: failures are logged
        // with the full stack and the originals stay for a retry.
        runCatching { migrateSensitivePrefs() }
            .onFailure { Log.e("CosmicStartup", "Sensitive-pref migration failed", it) }
    }

    companion object {
        private const val PREFS_NAME = "cosmic_local"
        private const val KEY_PROFILES = "vehicle_profiles"
        private const val KEY_ACTIVE_PROFILE = "active_profile_id"
        private const val KEY_TRIPS = "trips"
        private const val KEY_KEYS = "saved_keys"
        private const val KEY_GAS_PRICE = "gas_price_per_gallon"
        private const val KEY_LEGAL_VERSION = "legal_accepted_version"
        private const val KEY_THEME_DARK = "theme_dark"
        private const val KEY_UI_SOUNDS = "ui_sounds_enabled"
        private const val KEY_UI_HAPTICS = "ui_haptics_enabled"
        private const val KEY_NOTIFICATIONS_ENABLED = "notifications_enabled"
        private const val KEY_BACKGROUND_CONNECTION_ENABLED = "background_connection_enabled"
        private const val KEY_VIN_DECODE_PREFIX = "vin_decode_"
        private const val KEY_AUTO_CONNECT_ENABLED = "auto_connect_enabled"
        private const val KEY_OUTDOOR_AUTO_ENABLED = "outdoor_auto_enabled"
        private const val KEY_LAST_ADAPTER = "last_adapter"
        private const val KEY_REPORTS = "saved_reports"
        private const val KEY_RECALL_PREFIX = "recall_cache_"
        private const val KEY_RECALL_NOTIFIED_PREFIX = "recall_notified_"
        private const val KEY_ORION_CHAT = "orion_chat_json"
        private const val KEY_ORION_CHAT_PREFIX = "orion_chat_thread_"
        private const val KEY_ORION_FACTS_PREFIX = "orion_facts_"
        private const val KEY_ORION_THREADS = "orion_thread_keys"
        private const val KEY_LANGUAGE = "app_language"
        const val ORION_GENERAL_THREAD = "GENERAL"
        const val MAX_REPORTS = 50
        const val MAX_TRIPS = 100
        /** Bump when the legal text changes — users must accept again. */
        const val CURRENT_LEGAL_VERSION = 2
    }

    // ── Appearance (dark / light theme) ──
    // Dark is the default. The flow lets MainActivity recompose the whole
    // app the moment the user flips the switch in Settings.

    private val themeFlowState = MutableStateFlow(isDarkTheme())

    /** True = dark theme, false = light theme. Dark by default. */
    fun isDarkTheme(): Boolean = safeBoolean(KEY_THEME_DARK, true)

    fun themeFlow(): StateFlow<Boolean> = themeFlowState.asStateFlow()

    // ── ORION engine mode (Auto / Cloud / Local) ──
    private val orionEngineModeState = MutableStateFlow(orionEngineMode())
    fun orionEngineMode(): String = safeString("orion_engine_mode", "AUTO") ?: "AUTO"
    fun orionEngineModeFlow(): StateFlow<String> = orionEngineModeState.asStateFlow()
    fun setOrionEngineMode(mode: String) {
        prefs.edit().putString("orion_engine_mode", mode).apply()
        orionEngineModeState.value = mode
    }

    fun uiSoundsEnabled(): Boolean = safeBoolean(KEY_UI_SOUNDS, true)
    fun setUiSoundsEnabled(enabled: Boolean) { prefs.edit().putBoolean(KEY_UI_SOUNDS, enabled).apply() }
    fun uiHapticsEnabled(): Boolean = safeBoolean(KEY_UI_HAPTICS, true)
    fun setUiHapticsEnabled(enabled: Boolean) { prefs.edit().putBoolean(KEY_UI_HAPTICS, enabled).apply() }

    fun setDarkTheme(dark: Boolean) {
        prefs.edit().putBoolean(KEY_THEME_DARK, dark).apply()
        themeFlowState.value = dark
    }

    // ── Notifications & background connection ──
    // Both default ON. notificationsEnabled only gates whether Cosmic
    // posts result/alert notifications; the system POST_NOTIFICATIONS
    // permission must also be granted (checked at post time).
    // backgroundConnectionEnabled gates the foreground service that
    // keeps the adapter connection alive while the app is backgrounded;
    // its persistent notification is not gated by notificationsEnabled.

    private val notificationsFlowState = MutableStateFlow(notificationsEnabled())
    private val backgroundConnectionFlowState =
        MutableStateFlow(backgroundConnectionEnabled())

    fun notificationsEnabled(): Boolean =
        safeBoolean(KEY_NOTIFICATIONS_ENABLED, true)

    fun notificationsFlow(): StateFlow<Boolean> = notificationsFlowState.asStateFlow()

    fun setNotificationsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NOTIFICATIONS_ENABLED, enabled).apply()
        notificationsFlowState.value = enabled
    }

    // Readiness nudge is opt-in only (default OFF).
    fun readinessNudgeEnabled(): Boolean =
        safeBoolean("readiness_nudge_enabled", false)
    fun setReadinessNudgeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("readiness_nudge_enabled", enabled).apply()
    }
    // Garage reminders (saved-VIN / recall / maintenance / readiness):
    // opt-in only, default OFF, never promo.
    fun garageRemindersEnabled(): Boolean =
        safeBoolean("garage_reminders_enabled", false)
    fun setGarageRemindersEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("garage_reminders_enabled", enabled).apply()
        setReadinessNudgeEnabled(enabled)
    }
    // Mask full VINs on the lock screen. Default ON.
    fun maskVinOnLockScreen(): Boolean =
        safeBoolean("mask_vin_lock_screen", true)
    fun setMaskVinOnLockScreen(enabled: Boolean) {
        prefs.edit().putBoolean("mask_vin_lock_screen", enabled).apply()
    }

    fun backgroundConnectionEnabled(): Boolean =
        safeBoolean(KEY_BACKGROUND_CONNECTION_ENABLED, true)

    fun backgroundConnectionFlow(): StateFlow<Boolean> =
        backgroundConnectionFlowState.asStateFlow()

    fun setBackgroundConnectionEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BACKGROUND_CONNECTION_ENABLED, enabled).apply()
        backgroundConnectionFlowState.value = enabled
    }

    // ── Auto-connect to last adapter (default ON) ──

    private val autoConnectFlowState = MutableStateFlow(autoConnectEnabled())

    fun autoConnectEnabled(): Boolean =
        safeBoolean(KEY_AUTO_CONNECT_ENABLED, true)

    fun autoConnectFlow(): StateFlow<Boolean> = autoConnectFlowState.asStateFlow()

    fun setAutoConnectEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_CONNECT_ENABLED, enabled).apply()
        autoConnectFlowState.value = enabled
    }

    // ── Outdoor mode auto (default ON) ──
    // Bright sunlight (light sensor) boosts window brightness and
    // switches to the high-contrast light appearance until the
    // light drops again; her chosen theme/brightness are restored
    // exactly. The flow lets MainActivity react the moment she
    // flips the Settings toggle, including turning it off while
    // outdoor mode is active.

    private val outdoorAutoFlowState = MutableStateFlow(outdoorAutoEnabled())

    fun outdoorAutoEnabled(): Boolean =
        safeBoolean(KEY_OUTDOOR_AUTO_ENABLED, true)

    fun outdoorAutoFlow(): StateFlow<Boolean> = outdoorAutoFlowState.asStateFlow()

    fun setOutdoorAutoEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_OUTDOOR_AUTO_ENABLED, enabled).apply()
        outdoorAutoFlowState.value = enabled
    }

    fun getLastAdapter(): LastAdapter? {
        val json = readSensitive(KEY_LAST_ADAPTER) ?: return null
        val parsed = try {
            gson.fromJson(json, LastAdapter::class.java)
        } catch (_: Exception) { null } ?: return null
        // Gson leaves fields added in later builds null inside
        // non-null Kotlin types; using one (name.ifBlank) NPEs.
        return parsed.copy(
            type = parsed.type ?: "",
            name = parsed.name ?: "",
            address = parsed.address ?: "",
            host = parsed.host ?: ""
        )
    }

    fun saveLastAdapter(adapter: LastAdapter) {
        writeSensitive(KEY_LAST_ADAPTER, gson.toJson(adapter))
    }

    fun clearLastAdapter() {
        prefs.edit().remove(KEY_LAST_ADAPTER).apply()
    }

    // ── Legal acceptance (first-run screen, stored on this phone) ──

    /** True once the user has agreed to the current legal text. */
    // ── VIN decode cache (NHTSA vPIC raw JSON, keyed by VIN) ──
    // A car decoded once keeps its details offline forever after.

    fun getOrionChatJson(): String? = readSensitive(KEY_ORION_CHAT)
    fun putOrionChatJson(json: String) { writeSensitive(KEY_ORION_CHAT, json) }

    // ── ORION VIN-scoped memory (local-first, on-device only) ──
    // Threads attach to the active VIN; no car = GENERAL thread.
    // Legacy single chat migrates into GENERAL on first read.

    fun orionThreadKey(vin: String?): String {
        val clean = vin?.trim()?.uppercase().orEmpty()
        return if (clean.length == 17) clean else ORION_GENERAL_THREAD
    }

    fun activeOrionThreadKey(): String =
        orionThreadKey(getActiveProfile()?.vin)

    fun getOrionThreadKeys(): List<String> {
        val stored = readList<String>(KEY_ORION_THREADS,
            object : TypeToken<List<String>>() {}.type)
            .mapNotNull { it?.trim()?.uppercase()?.takeIf { k -> k.isNotEmpty() } }
        return (listOf(ORION_GENERAL_THREAD) + stored).distinct()
    }

    private fun registerOrionThread(key: String) {
        val keys = getOrionThreadKeys()
        if (key !in keys) writeList(KEY_ORION_THREADS, keys + key)
    }

    fun getOrionChatJson(threadKey: String): String? {
        val key = orionThreadKey(threadKey)
        readHashed(KEY_ORION_CHAT_PREFIX, key)?.let { return it }
        if (key == ORION_GENERAL_THREAD) return getOrionChatJson()
        return null
    }

    fun putOrionChatJson(threadKey: String, json: String) {
        val key = orionThreadKey(threadKey)
        registerOrionThread(key)
        writeHashed(KEY_ORION_CHAT_PREFIX, key, json)
    }

    fun getOrionFacts(threadKey: String): List<OrionMemoryFact> {
        val key = orionThreadKey(threadKey)
        readHashed(KEY_ORION_FACTS_PREFIX, key) // migrate legacy key name
        return readList<OrionMemoryFact>(hashedKey(KEY_ORION_FACTS_PREFIX, key),
            object : TypeToken<List<OrionMemoryFact>>() {}.type)
            .map { fact -> fact.copy(
                id = fact.id ?: "", threadKey = key,
                label = fact.label ?: "", value = fact.value ?: ""
            ) }
            .filter { it.id.isNotBlank() && it.value.isNotBlank() }
            .sortedByDescending { it.updatedAt }
    }

    fun saveOrionFact(fact: OrionMemoryFact) {
        val key = orionThreadKey(fact.threadKey)
        registerOrionThread(key)
        val clean = fact.copy(threadKey = key,
            updatedAt = System.currentTimeMillis())
        writeList(hashedKey(KEY_ORION_FACTS_PREFIX, key),
            getOrionFacts(key).filter { it.id != clean.id } + clean)
    }

    fun deleteOrionFact(threadKey: String, factId: String) {
        val key = orionThreadKey(threadKey)
        writeList(hashedKey(KEY_ORION_FACTS_PREFIX, key),
            getOrionFacts(key).filter { it.id != factId })
    }

    /** Wipe one thread's chat + facts; other cars untouched. */
    fun wipeOrionThread(threadKey: String) {
        val key = orionThreadKey(threadKey)
        val edit = prefs.edit()
            .remove(KEY_ORION_CHAT_PREFIX + key)
            .remove(hashedKey(KEY_ORION_CHAT_PREFIX, key))
            .remove(KEY_ORION_FACTS_PREFIX + key)
            .remove(hashedKey(KEY_ORION_FACTS_PREFIX, key))
        if (key == ORION_GENERAL_THREAD) edit.remove(KEY_ORION_CHAT)
        edit.apply()
        evictListCache(hashedKey(KEY_ORION_FACTS_PREFIX, key))
        writeList(KEY_ORION_THREADS,
            getOrionThreadKeys().filter { it != key })
    }

    // ── Recall cache (NHTSA answer per year/make/model, offline) ──
    // Raw JSON written by RecallRepository; key is already sanitized
    // to [a-z0-9_] there. A saved answer keeps recall results readable
    // with no signal, labelled with the date it was fetched.

    fun getCachedRecallJson(cacheKey: String): String? =
        readHashed(KEY_RECALL_PREFIX, cacheKey)

    fun putCachedRecallJson(cacheKey: String, json: String) {
        writeHashed(KEY_RECALL_PREFIX, cacheKey, json)
    }

    /** Campaign set last notified for this vehicle, so re-checks don't re-alert. */
    fun getLastNotifiedRecallSet(cacheKey: String): String? =
        readHashed(KEY_RECALL_NOTIFIED_PREFIX, cacheKey)

    fun putLastNotifiedRecallSet(cacheKey: String, campaignSet: String) {
        writeHashed(KEY_RECALL_NOTIFIED_PREFIX, cacheKey, campaignSet)
    }

    fun getCachedVinDecode(vin: String): String? =
        readHashed(KEY_VIN_DECODE_PREFIX, vin.uppercase())

    fun putCachedVinDecode(vin: String, json: String) {
        writeHashed(KEY_VIN_DECODE_PREFIX, vin.uppercase(), json)
    }

    fun hasAcceptedLegal(): Boolean =
        safeInt(KEY_LEGAL_VERSION, 0) >= CURRENT_LEGAL_VERSION

    /** Records that the user agreed to the current legal text. */
    fun acceptLegal(userId: String = "") {
        prefs.edit().putInt(KEY_LEGAL_VERSION, CURRENT_LEGAL_VERSION)
            .putLong("legal_accepted_at_ms", System.currentTimeMillis()).apply()
        writeSensitive("legal_accepted_user_id", userId)
    }
    fun legalAcceptedAtMs(): Long = safeLong("legal_accepted_at_ms", 0L)
    fun legalVersion(): Int = safeInt(KEY_LEGAL_VERSION, 0)

    // ── Vehicle profiles (family / fleet) ──

    fun getProfiles(): List<VehicleProfile> =
        readList<VehicleProfile>(KEY_PROFILES, object : TypeToken<List<VehicleProfile>>() {}.type)
            .map { profile ->
                profile.copy(
                    id = profile.id ?: "",
                    nickname = profile.nickname ?: "",
                    vin = profile.vin ?: "",
                    year = profile.year ?: "",
                    carDescription = profile.carDescription ?: ""
                )
            }

    fun saveProfile(profile: VehicleProfile) {
        val updated = getProfiles().filter { it.id != profile.id } + profile
        writeList(KEY_PROFILES, updated)
        refreshWidget()
    }

    fun deleteProfile(id: String) {
        writeList(KEY_PROFILES, getProfiles().filter { it.id != id })
        if (getActiveProfileId() == id) setActiveProfileId(null)
    }

    fun getActiveProfileId(): String? = readSensitive(KEY_ACTIVE_PROFILE)

    fun setActiveProfileId(id: String?) { writeSensitive(KEY_ACTIVE_PROFILE, id) }

    fun getActiveProfile(): VehicleProfile? =
        getProfiles().firstOrNull { it.id == getActiveProfileId() }

    /** After a scan, remember this car's health so its profile can warn later. */
    fun updateProfileHealth(
        vin: String,
        dtcCount: Int,
        batteryVolts: Double?,
        incompleteReadiness: Int
    ) {
        val now = System.currentTimeMillis()
        val updated = getProfiles().map { profile ->
            if (profile.vin.equals(vin, ignoreCase = true) && vin.isNotBlank()) {
                profile.copy(
                    lastDtcCount = dtcCount,
                    lastBatteryVolts = batteryVolts,
                    lastIncompleteReadiness = incompleteReadiness,
                    lastCheckedAt = now
                )
            } else profile
        }
        writeList(KEY_PROFILES, updated)
        refreshWidget()
    }

    // ── Trips ──

    fun getTrips(): List<TripRecord> =
        readList<TripRecord>(KEY_TRIPS, object : TypeToken<List<TripRecord>>() {}.type)
            .map { trip ->
                trip.copy(id = trip.id ?: "", vin = trip.vin ?: "")
            }

    fun addTrip(trip: TripRecord) {
        val updated = (listOf(trip) + getTrips()).take(MAX_TRIPS)
        writeList(KEY_TRIPS, updated)
    }

    // ── Saved keys (key vault) ──
    // Encrypted at rest (AES-GCM, Android Keystore — VaultCrypto):
    // cut codes must not sit in plaintext preferences. A legacy
    // plaintext value is migrated to encrypted form on first read.

    fun getSavedKeys(): List<SavedKey> {
        val raw = prefs.getString(KEY_KEYS, null) ?: return emptyList()
        val json = if (VaultCrypto.isEncryptedText(raw)) {
            // Undecryptable (Keystore key gone) reads as empty rather
            // than crashing; the ciphertext is left untouched.
            VaultCrypto.decryptText(raw) ?: return emptyList()
        } else {
            raw // legacy plaintext, migrated below
        }
        val keys = try {
            (gson.fromJson<List<SavedKey>>(
                json, object : TypeToken<List<SavedKey>>() {}.type
            ) as List<SavedKey?>?)?.filterNotNull()?.map { key ->
                key.copy(
                    id = key.id ?: "",
                    nickname = key.nickname ?: "",
                    carDescription = key.carDescription ?: "",
                    vin = key.vin ?: "",
                    keyType = key.keyType ?: "",
                    cutCode = key.cutCode ?: "",
                    // Keys saved before notes existed read back null here.
                    notes = key.notes ?: ""
                )
            } ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
        if (!VaultCrypto.isEncryptedText(raw)) writeSavedKeys(keys)
        return keys
    }

    private fun writeSavedKeys(keys: List<SavedKey>) {
        // Guarded: a Keystore failure must not crash save/delete,
        // and cut codes are never written back as plaintext.
        runCatching {
            prefs.edit()
                .putString(KEY_KEYS, VaultCrypto.encryptText(gson.toJson(keys)))
                .apply()
        }
    }

    fun saveKey(key: SavedKey) {
        writeSavedKeys(getSavedKeys().filter { it.id != key.id } + key)
    }

    fun deleteKey(id: String) {
        writeSavedKeys(getSavedKeys().filter { it.id != id })
    }

    // ── Saved scan / VIN reports (garage drawer) ──

    fun getReports(): List<SavedReport> =
        readList<SavedReport>(KEY_REPORTS, object : TypeToken<List<SavedReport>>() {}.type)
            .map { report ->
                report.copy(
                    id = report.id ?: "",
                    vin = report.vin ?: "",
                    vehicleLabel = report.vehicleLabel ?: "",
                    codes = (report.codes as List<String?>?)
                        ?.filterNotNull() ?: emptyList(),
                    summary = report.summary ?: "",
                    batteryVolts = report.batteryVolts
                        ?.takeIf { it.isFinite() && it > 0.0 }
                )
            }

    fun addReport(report: SavedReport) {
        writeList(KEY_REPORTS, (listOf(report) + getReports()).take(MAX_REPORTS))
        refreshWidget()
    }

    /** Home widget shows the last saved volts/DTCs — refresh it on save. */
    private fun refreshWidget() {
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            com.ais.vehiclediagnostics.data.widget.CosmicWidgetUpdater.updateAll(appContext)
        }
    }

    // ── App language (multi-language) ──
    // "" = follow the phone. Otherwise a language tag: en/es/fr/de/pt.
    // MainActivity applies it in attachBaseContext; string resources
    // ship in values-es/fr/de/pt for the translated labels.

    fun appLanguage(): String = safeString(KEY_LANGUAGE, "") ?: ""

    fun setAppLanguage(tag: String) {
        prefs.edit().putString(KEY_LANGUAGE, tag).apply()
    }

    // ── Gas price (blank = not set; never invented) ──

    /** Dollars per gallon, or null when the user hasn't entered one. */
    fun getGasPrice(): Double? {
        val raw = readSensitive(KEY_GAS_PRICE)?.trim().orEmpty()
        if (raw.isEmpty()) return null
        return raw.toDoubleOrNull()
    }

    fun getGasPriceText(): String = readSensitive(KEY_GAS_PRICE) ?: ""

    fun setGasPrice(text: String) {
        writeSensitive(KEY_GAS_PRICE, text.trim())
    }


    // ── Encrypted-at-rest helpers ──
    // Preference KEY names must not leak VINs either, so VIN/thread/
    // cache keys are stored under a SHA-256 suffix ("h_…").

    private fun hashedKey(prefix: String, raw: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(raw.uppercase().toByteArray(Charsets.UTF_8))
        return prefix + "h_" + digest.joinToString("") { "%02x".format(it) }
    }

    private fun isSensitiveListKey(key: String): Boolean =
        key == KEY_PROFILES || key == KEY_TRIPS || key == KEY_REPORTS ||
            key == KEY_ORION_THREADS || key.startsWith(KEY_ORION_FACTS_PREFIX)

    private fun readSensitive(key: String): String? =
        VaultCrypto.readEncryptedPref(prefs, key)

    private fun writeSensitive(key: String, value: String?) {
        VaultCrypto.writeEncryptedPref(prefs, key, value)
    }

    /** Read hashed key; migrate legacy raw-suffix key (plaintext or not) into it. */
    private fun readHashed(prefix: String, rawSuffix: String): String? {
        val hashed = hashedKey(prefix, rawSuffix)
        readSensitive(hashed)?.let { return it }
        val legacyKey = prefix + rawSuffix
        if (legacyKey == hashed) return null
        val legacy = prefs.getString(legacyKey, null) ?: return null
        val plain = if (VaultCrypto.isEncryptedText(legacy)) {
            VaultCrypto.decryptText(legacy) ?: return null
        } else legacy
        if (VaultCrypto.writeEncryptedPref(prefs, hashed, plain)) {
            prefs.edit().remove(legacyKey).apply()
        }
        return plain
    }

    private fun writeHashed(prefix: String, rawSuffix: String, value: String) {
        if (VaultCrypto.writeEncryptedPref(prefs, hashedKey(prefix, rawSuffix), value)) {
            prefs.edit().remove(prefix + rawSuffix).apply()
        }
    }

    /**
     * One-time startup sweep: encrypt legacy plaintext sensitive
     * values and rename VIN-bearing keys to hashed form, so data
     * is protected even before its feature is opened again.
     * Failures leave the original untouched for a later retry.
     */
    private fun migrateSensitivePrefs() {
        val plainSensitive = setOf(
            KEY_PROFILES, KEY_TRIPS, KEY_REPORTS, KEY_ORION_THREADS,
            KEY_ORION_CHAT, KEY_LAST_ADAPTER, KEY_ACTIVE_PROFILE,
            KEY_GAS_PRICE, "legal_accepted_user_id"
        )
        val renamePrefixes = listOf(
            KEY_VIN_DECODE_PREFIX, KEY_ORION_CHAT_PREFIX,
            KEY_ORION_FACTS_PREFIX, KEY_RECALL_PREFIX, KEY_RECALL_NOTIFIED_PREFIX
        )
        for ((key, value) in prefs.all) {
            if (value !is String) continue
            // One bad key must not abort the sweep for the rest.
            runCatching { migrateOneSensitivePref(key, value, plainSensitive, renamePrefixes) }
                .onFailure { Log.e("CosmicStartup", "Migration failed for pref key class ${key.substringBefore('_')}", it) }
        }
    }

    private fun migrateOneSensitivePref(
        key: String,
        value: String,
        plainSensitive: Set<String>,
        renamePrefixes: List<String>
    ) {
            val prefix = renamePrefixes.firstOrNull {
                key.startsWith(it) && !key.startsWith(it + "h_")
            }
            when {
                prefix != null -> {
                    val plain = if (VaultCrypto.isEncryptedText(value)) {
                        VaultCrypto.decryptText(value) ?: return
                    } else value
                    val hashed = hashedKey(prefix, key.removePrefix(prefix))
                    if (VaultCrypto.writeEncryptedPref(prefs, hashed, plain)) {
                        prefs.edit().remove(key).apply()
                        evictListCache(key)
                    }
                }
                key in plainSensitive && !VaultCrypto.isEncryptedText(value) ->
                    VaultCrypto.encryptTextOrNull(value)?.let {
                        prefs.edit().putString(key, it).apply()
                    }
            }
    }

    // ── Helpers ──

    @Suppress("UNCHECKED_CAST")
    private fun <T> readList(key: String, type: java.lang.reflect.Type): List<T> {
        listCache[key]?.let { return it as List<T> }
        val json = if (isSensitiveListKey(key)) readSensitive(key)
            else prefs.getString(key, null)
        val result: List<T> = if (json == null) {
            emptyList()
        } else {
            try {
                // Stored JSON from older builds can contain null
                // elements; drop them instead of crashing on use.
                (gson.fromJson<List<T>>(json, type) as List<T?>?)
                    ?.filterNotNull() ?: emptyList()
            } catch (_: Exception) {
                emptyList()
            }
        }
        listCache[key] = result
        return result
    }

    private fun <T> writeList(key: String, list: List<T>) {
        listCache[key] = list
        if (isSensitiveListKey(key)) writeSensitive(key, gson.toJson(list))
        else prefs.edit().putString(key, gson.toJson(list)).apply()
    }

    /** Evicts a key a caller removed directly (not via [writeList]) so a later read re-derives it instead of serving a stale cached value. */
    private fun evictListCache(key: String) {
        listCache.remove(key)
    }
}
