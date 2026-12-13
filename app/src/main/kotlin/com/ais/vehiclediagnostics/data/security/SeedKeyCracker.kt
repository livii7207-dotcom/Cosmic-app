package com.ais.vehiclediagnostics.data.security

import android.content.Context
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

fun String.hexToByteArray(): ByteArray =
    chunked(2).map { it.toInt(16).toByte() }.toByteArray()

fun ByteArray.toHexString(): String = joinToString("") { "%02X".format(it) }

enum class Perm {
    IDENTITY,
    REVERSE,
    SWAP;

    fun apply(bytes: ByteArray): ByteArray = when (this) {
        IDENTITY -> bytes
        REVERSE -> bytes.reversedArray()
        SWAP -> ByteArray(bytes.size) { i ->
            when {
                i % 2 == 0 && i + 1 < bytes.size -> bytes[i + 1]
                i % 2 == 1 -> bytes[i - 1]
                else -> bytes[i]
            }
        }
    }
}

enum class Op { XOR, ADD }

data class SeedKeyPair(val seedHex: String, val keyHex: String, val source: String = "manual")

/**
 * key = rotL( (invert? NOT perm(seed)) op constant, rotBits ), width 1..8 bytes.
 */
data class SeedKeyTransform(
    val perm: Perm,
    val invert: Boolean,
    val rotBits: Int,
    val op: Op,
    val constant: ULong,
    val widthBytes: Int,
) {
    private fun mask(): ULong =
        if (widthBytes >= 8) ULong.MAX_VALUE else (1UL shl (widthBytes * 8)) - 1UL

    private fun toULong(bytes: ByteArray): ULong {
        var value = 0UL
        for (x in perm.apply(bytes).take(widthBytes)) {
            value = (value shl 8) or (x.toULong() and 0xFFUL)
        }
        value = value and mask()
        if (invert) value = value xor mask()
        return value
    }

    fun apply(seed: ByteArray): ByteArray {
        val widthBits = widthBytes * 8
        val x = toULong(seed)
        val y = (if (op == Op.XOR) x xor constant else x + constant) and mask()
        val r = rotBits % widthBits
        val z = if (r == 0) y else ((y shl r) or (y shr (widthBits - r))) and mask()
        return ByteArray(widthBytes) { i ->
            ((z shr (8 * (widthBytes - 1 - i))) and 0xFFUL).toByte()
        }
    }

    fun describe(): String =
        (if (invert) "not -> " else "") +
            perm.name.lowercase() +
            " -> rotl $rotBits -> " +
            op.name +
            " 0x" +
            constant.toString(16).uppercase()
}

/**
 * LFSR-style family:
 * repeat(rounds): s = ((s >>> 1) xor (poly if lsb==1)); s = (s + addConstant) & mask
 * key = s xor xorOut
 */
data class LfsrTransform(
    val poly: ULong,
    val addConstant: ULong,
    val xorOut: ULong,
    val rounds: Int,
    val widthBytes: Int,
) {
    private fun mask(): ULong =
        if (widthBytes >= 8) ULong.MAX_VALUE else (1UL shl (widthBytes * 8)) - 1UL

    fun apply(seed: ByteArray): ByteArray {
        var s = 0UL
        for (b in seed.take(widthBytes)) s = (s shl 8) or (b.toULong() and 0xFFUL)
        val mask = mask()
        s = s and mask
        repeat(rounds) {
            val lsb = s and 1UL
            s = s shr 1
            if (lsb == 1UL) s = s xor poly
            s = (s + addConstant) and mask
        }
        val out = (s xor xorOut) and mask
        return ByteArray(widthBytes) { i ->
            ((out shr (8 * (widthBytes - 1 - i))) and 0xFFUL).toByte()
        }
    }
}

object SeedKeyCracker {
    fun crack(pairs: List<SeedKeyPair>): SeedKeyTransform? {
        val usable = pairs.filter { it.seedHex.isNotBlank() && it.keyHex.isNotBlank() }
        if (usable.size < 2) return null

        val widthBytes = usable.first().seedHex.length / 2
        if (widthBytes !in 1..8) return null
        if (usable.any { it.seedHex.length != widthBytes * 2 || it.keyHex.length != widthBytes * 2 }) {
            return null
        }

        val bits = widthBytes * 8
        val mask = if (widthBytes >= 8) ULong.MAX_VALUE else (1UL shl bits) - 1UL

        fun rotr(v: ULong, r: Int): ULong =
            if (r == 0) v else ((v shr r) or (v shl (bits - r))) and mask

        fun value(hex: String, perm: Perm, invert: Boolean): ULong {
            var out = 0UL
            for (b in perm.apply(hex.hexToByteArray())) {
                out = (out shl 8) or (b.toULong() and 0xFFUL)
            }
            out = out and mask
            if (invert) out = out xor mask
            return out
        }

        for (perm in Perm.values()) {
            for (invert in listOf(false, true)) {
                for (r in 0 until bits) {
                    for (op in Op.values()) {
                        val x0 = value(usable[0].seedHex, perm, invert)
                        val k0 = rotr(value(usable[0].keyHex, Perm.IDENTITY, false), r)
                        val c = when (op) {
                            Op.XOR -> (k0 xor x0) and mask
                            Op.ADD -> (k0 - x0) and mask
                        }
                        val candidate = SeedKeyTransform(perm, invert, r, op, c, widthBytes)
                        if (usable.all {
                                candidate.apply(it.seedHex.hexToByteArray())
                                    .contentEquals(it.keyHex.hexToByteArray())
                            }) {
                            return candidate
                        }
                    }
                }
            }
        }
        return null
    }

    fun crackLfsr(
        pairs: List<SeedKeyPair>,
        roundsRange: IntRange = 1..16,
        polyCandidates: List<ULong> = listOf(
            0xA001UL, 0x8408UL, 0x1021UL, 0x1D0FUL, 0xB400UL,
            0x04C11DB7UL, 0x1EDC6F41UL, 0xA3000000UL, 0x80200003UL
        ),
        addCandidates: List<ULong> = listOf(
            0UL, 1UL, 0x5237UL, 0x7D16UL, 0xA5A5UL, 0x11170UL, 0xC6EF3720UL
        ),
    ): LfsrTransform? {
        val usable = pairs.filter { it.seedHex.isNotBlank() && it.keyHex.isNotBlank() }
        if (usable.size < 2) return null
        val widthBytes = usable.first().seedHex.length / 2
        if (widthBytes !in 1..8) return null
        if (usable.any { it.seedHex.length != widthBytes * 2 || it.keyHex.length != widthBytes * 2 }) {
            return null
        }
        fun toU(hex: String): ULong {
            var out = 0UL
            for (b in hex.hexToByteArray()) out = (out shl 8) or (b.toULong() and 0xFFUL)
            return out
        }
        val mask = if (widthBytes >= 8) ULong.MAX_VALUE else (1UL shl (widthBytes * 8)) - 1UL
        for (rounds in roundsRange) {
            for (poly in polyCandidates) {
                for (add in addCandidates) {
                    val base = LfsrTransform(poly = poly and mask, addConstant = add and mask, xorOut = 0UL, rounds = rounds, widthBytes = widthBytes)
                    val xorOut = toU(usable[0].keyHex) xor toU(base.apply(usable[0].seedHex.hexToByteArray()).toHexString())
                    val candidate = base.copy(xorOut = xorOut and mask)
                    if (usable.all {
                            candidate.apply(it.seedHex.hexToByteArray())
                                .contentEquals(it.keyHex.hexToByteArray())
                        }) {
                        return candidate
                    }
                }
            }
        }
        return null
    }
}

data class SeedKeyProfile(
    val oem: String,
    val module: String,
    val secLevelHex: String,
    val transform: SeedKeyTransform?,
    val rawKeyHex: String? = null,
    val validatedPairCount: Int,
    val capturedAtEpochMs: Long,
    val source: String,
)

interface SeedKeyRegistry {
    fun save(profile: SeedKeyProfile)
    fun find(oem: String, module: String, secLevelHex: String): SeedKeyProfile?
    fun all(): List<SeedKeyProfile>
}

@Singleton
class PrefsSeedKeyRegistry @Inject constructor(
    @ApplicationContext private val context: Context,
) : SeedKeyRegistry {
    private val prefs by lazy {
        context.getSharedPreferences("seed_key_profiles", Context.MODE_PRIVATE)
    }

    override fun save(profile: SeedKeyProfile) {
        val arr = loadArr()
        val key = "${profile.oem.uppercase()}|${profile.module.uppercase()}|${profile.secLevelHex.uppercase()}"
        for (i in (arr.length() - 1) downTo 0) {
            val o = arr.getJSONObject(i)
            if (keyOf(o) == key) arr.remove(i)
        }
        arr.put(
            JSONObject().apply {
                put("oem", profile.oem.uppercase())
                put("module", profile.module.uppercase())
                put("secLevel", profile.secLevelHex.uppercase())
                profile.transform?.let {
                    put("perm", it.perm.name)
                    put("invert", it.invert)
                    put("rot", it.rotBits)
                    put("op", it.op.name)
                    put("c", it.constant.toString())
                    put("w", it.widthBytes)
                }
                profile.rawKeyHex?.let { put("rawKey", it.uppercase()) }
                put("pairs", profile.validatedPairCount)
                put("at", profile.capturedAtEpochMs)
                put("src", profile.source)
            }
        )
        prefs.edit().putString("profiles", arr.toString()).apply()
    }

    override fun find(oem: String, module: String, secLevelHex: String): SeedKeyProfile? {
        val normalizedOem = oem.uppercase().trim()
        val normalizedModule = module.uppercase().trim()
        val normalizedSec = secLevelHex.uppercase().trim()
        return all().firstOrNull {
            it.oem == normalizedOem &&
                it.module == normalizedModule &&
                it.secLevelHex == normalizedSec
        }
    }

    override fun all(): List<SeedKeyProfile> {
        val arr = loadArr()
        return (0 until arr.length()).mapNotNull { i ->
            runCatching {
                val o = arr.getJSONObject(i)
                val hasTransform = o.has("perm") && o.has("op") && o.has("c") && o.has("w")
                SeedKeyProfile(
                    oem = o.getString("oem"),
                    module = o.getString("module"),
                    secLevelHex = o.getString("secLevel"),
                    transform = if (hasTransform) {
                        SeedKeyTransform(
                            perm = Perm.valueOf(o.getString("perm")),
                            invert = o.optBoolean("invert", false),
                            rotBits = o.getInt("rot"),
                            op = Op.valueOf(o.getString("op")),
                            constant = o.getString("c").toULong(),
                            widthBytes = o.getInt("w"),
                        )
                    } else {
                        null
                    },
                    rawKeyHex = o.optString("rawKey", "").ifBlank { null },
                    validatedPairCount = o.getInt("pairs"),
                    capturedAtEpochMs = o.getLong("at"),
                    source = o.getString("src"),
                )
            }.getOrNull()
        }
    }

    private fun keyOf(o: JSONObject): String =
        "${o.getString("oem").uppercase()}|${o.getString("module").uppercase()}|${o.getString("secLevel").uppercase()}"

    private fun loadArr(): JSONArray =
        runCatching { JSONArray(prefs.getString("profiles", "[]")) }
            .getOrDefault(JSONArray())
}

@Module
@InstallIn(SingletonComponent::class)
abstract class SeedKeyModule {
    @Binds
    @Singleton
    abstract fun bindRegistry(impl: PrefsSeedKeyRegistry): SeedKeyRegistry
}

sealed class CrackOutcome {
    data class Found(val transform: SeedKeyTransform? = null, val rawKeyHex: String? = null) : CrackOutcome()
    object AlreadyUnlocked : CrackOutcome()
    object NotFound : CrackOutcome()
}

object BuiltInKnowns {
    private data class BuiltInPairSet(
        val oem: String,
        val module: String,
        val secLevelHex: String,
        val pairs: List<SeedKeyPair>,
    )

    private val documentedPairSets = listOf(
        BuiltInPairSet(
            oem = "OPEL",
            module = "7E0",
            secLevelHex = "01",
            pairs = listOf(
                SeedKeyPair("4F3C", "2DDA", "builtin"),
                SeedKeyPair("1234", "6AE2", "builtin"),
                SeedKeyPair("0000", "7D16", "builtin"),
            ),
        ),
        BuiltInPairSet(
            oem = "GM",
            module = "24B",
            secLevelHex = "03",
            pairs = listOf(
                SeedKeyPair("32E0", "7204", "builtin"),
                SeedKeyPair("0102", "5035", "builtin"),
                SeedKeyPair("FFFF", "5237", "builtin"),
            ),
        ),
    )

    fun buildProfiles(nowEpochMs: Long = System.currentTimeMillis()): List<SeedKeyProfile> {
        val mathProfiles = documentedPairSets.mapNotNull { set ->
            val transform = SeedKeyCracker.crack(set.pairs) ?: return@mapNotNull null
            if (!set.pairs.all {
                    transform.apply(it.seedHex.hexToByteArray())
                        .contentEquals(it.keyHex.hexToByteArray())
                }) {
                return@mapNotNull null
            }
            SeedKeyProfile(
                oem = set.oem,
                module = set.module,
                secLevelHex = set.secLevelHex,
                transform = transform,
                rawKeyHex = null,
                validatedPairCount = set.pairs.size,
                capturedAtEpochMs = nowEpochMs,
                source = "built-in",
            )
        }
        val backdoorProfiles = BrandCatalog.entries
            .filter { !it.backdoorKeyHex.isNullOrBlank() && it.defaultModule.isNotBlank() && it.defaultSecLevelHex.isNotBlank() }
            .map {
                SeedKeyProfile(
                    oem = it.oem,
                    module = it.defaultModule,
                    secLevelHex = it.defaultSecLevelHex,
                    transform = null,
                    rawKeyHex = it.backdoorKeyHex,
                    validatedPairCount = 1,
                    capturedAtEpochMs = nowEpochMs,
                    source = "built-in-backdoor",
                )
            }
        return mathProfiles + backdoorProfiles
    }

    fun selfCheck(): Boolean = buildProfiles(nowEpochMs = 0L).isNotEmpty()
}

fun seedBuiltInsIfAbsent(registry: SeedKeyRegistry) {
    BuiltInKnowns.buildProfiles().forEach { profile ->
        if (registry.find(profile.oem, profile.module, profile.secLevelHex) == null) {
            registry.save(profile)
        }
    }
}

class SeedKeyLearningTool(
    private val send: suspend (String) -> String,
    private val registry: SeedKeyRegistry,
    private val failDelayMs: Long = 10_000,
    private val startSession: (suspend () -> Unit)? = null,
    private val endSession: (suspend () -> Unit)? = null,
) {
    private fun clean(resp: String): String =
        resp.replace(" ", "")
            .replace("\r", "")
            .replace("\n", "")
            .replace(">", "")
            .uppercase()

    suspend fun captureSeed(secLevel: Int): String? {
        val c = clean(send("27 %02X".format(secLevel)))
        val prefix = "67%02X".format(secLevel)
        val index = c.indexOf(prefix)
        if (index < 0) return null
        return c.substring(index + prefix.length)
            .takeWhile { it.isDigit() || it in 'A'..'F' }
            .ifEmpty { null }
    }

    suspend fun tryKey(secLevel: Int, keyHex: String): Boolean {
        val response = clean(send("27 %02X %s".format(secLevel + 1, keyHex)))
        val ok = response.startsWith("67%02X".format(secLevel + 1))
        if (!ok) delay(failDelayMs)
        return ok
    }

    private suspend fun requestSeedWithRetry(secLevel: Int): String? {
        repeat(3) {
            captureSeed(secLevel)?.let { return it }
            delay(failDelayMs)
        }
        return null
    }

    private val folklore = listOf(
        0x7D17UL,
        0x5237UL, 0x5238UL,
        0x00011170UL,
        0x5A3C7E11UL,
        0UL,
    )

    fun candidates(widthBytes: Int): List<SeedKeyTransform> =
        Perm.values().flatMap { perm ->
            listOf(false, true).flatMap { invert ->
                Op.values().flatMap { op ->
                    (0 until (widthBytes * 8)).flatMap { r ->
                        folklore.map { SeedKeyTransform(perm, invert, r, op, it, widthBytes) }
                    }
                }
            }
        }

    suspend fun discoverOnCar(
        oem: String,
        module: String,
        secLevel: Int,
        backdoorKeyHex: String? = null,
        maxAttempts: Int = 120,
        onAttempt: suspend (attempt: String, accepted: Boolean) -> Unit = { _, _ -> },
        onEvent: suspend (String) -> Unit = {},
    ): CrackOutcome {
        try {
            startSession?.invoke()
            var tries = 0
            while (true) {
                val seed = requestSeedWithRetry(secLevel) ?: return CrackOutcome.NotFound
                if (seed.hexToByteArray().all { it == 0.toByte() }) {
                    onEvent("seed all zeros — module already unlocked at level $secLevel")
                    return CrackOutcome.AlreadyUnlocked
                }

                backdoorKeyHex
                    ?.uppercase()
                    ?.replace(" ", "")
                    ?.takeIf { it.isNotBlank() && it.length % 2 == 0 }
                    ?.let { raw ->
                        val accepted = tryKey(secLevel, raw)
                        onAttempt("raw key $raw", accepted)
                        if (accepted) {
                            registry.save(
                                SeedKeyProfile(
                                    oem = oem.uppercase(),
                                    module = module.uppercase(),
                                    secLevelHex = "%02X".format(secLevel),
                                    transform = null,
                                    rawKeyHex = raw,
                                    validatedPairCount = 1,
                                    capturedAtEpochMs = System.currentTimeMillis(),
                                    source = "on-car-backdoor",
                                )
                            )
                            return CrackOutcome.Found(transform = null, rawKeyHex = raw)
                        }
                    }

                val widthBytes = seed.length / 2
                if (widthBytes !in 1..8) return CrackOutcome.NotFound
                for (candidate in candidates(widthBytes)) {
                    if (tries++ >= maxAttempts) return CrackOutcome.NotFound
                    val freshSeed = requestSeedWithRetry(secLevel) ?: return CrackOutcome.NotFound
                    if (freshSeed.hexToByteArray().all { it == 0.toByte() }) {
                        return CrackOutcome.AlreadyUnlocked
                    }
                    val key = candidate.apply(freshSeed.hexToByteArray()).toHexString()
                    val accepted = tryKey(secLevel, key)
                    onAttempt(candidate.describe(), accepted)
                    if (accepted) {
                        registry.save(
                            SeedKeyProfile(
                                oem = oem.uppercase(),
                                module = module.uppercase(),
                                secLevelHex = "%02X".format(secLevel),
                                transform = candidate,
                                rawKeyHex = null,
                                validatedPairCount = 1,
                                capturedAtEpochMs = System.currentTimeMillis(),
                                source = "on-car",
                            )
                        )
                        return CrackOutcome.Found(transform = candidate, rawKeyHex = null)
                    }
                }
                return CrackOutcome.NotFound
            }
        } finally {
            endSession?.invoke()
        }
    }
}

@Singleton
class SeedKeyOracle @Inject constructor(
    private val registry: SeedKeyRegistry,
) {
    @Volatile
    private var builtInsSeeded = false

    private fun seedBuiltInsOnce() {
        if (builtInsSeeded) return
        synchronized(this) {
            if (builtInsSeeded) return
            seedBuiltInsIfAbsent(registry)
            builtInsSeeded = true
        }
    }

    suspend fun keyFor(
        oem: String,
        module: String,
        secLevel: Int,
        seedHex: String?,
        send: suspend (String) -> String,
        backdoorKeyHex: String? = null,
        startSession: (suspend () -> Unit)? = null,
        endSession: (suspend () -> Unit)? = null,
        onAttempt: suspend (attempt: String, accepted: Boolean) -> Unit = { _, _ -> },
        onEvent: suspend (String) -> Unit = {},
    ): String? {
        seedBuiltInsOnce()
        registry.find(oem, module, "%02X".format(secLevel))?.let { profile ->
            profile.rawKeyHex?.let { return it.uppercase() }
            profile.transform?.let { transform ->
                if (seedHex != null && seedHex.length == transform.widthBytes * 2) {
                    return transform.apply(seedHex.hexToByteArray()).toHexString()
                }
            }
        }

        val tool = SeedKeyLearningTool(send, registry, 10_000, startSession, endSession)
        return when (
            val outcome = tool.discoverOnCar(
                oem = oem,
                module = module,
                secLevel = secLevel,
                backdoorKeyHex = backdoorKeyHex ?: BrandCatalog.byOem(oem)?.backdoorKeyHex,
                onAttempt = onAttempt,
                onEvent = onEvent,
            )
        ) {
            is CrackOutcome.Found -> outcome.rawKeyHex
                ?: seedHex?.let { s -> outcome.transform?.apply(s.hexToByteArray())?.toHexString() }
            CrackOutcome.AlreadyUnlocked -> "0".repeat(seedHex?.length ?: 16)
            CrackOutcome.NotFound -> null
        }
    }
}

