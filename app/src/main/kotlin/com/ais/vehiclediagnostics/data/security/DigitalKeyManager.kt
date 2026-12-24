package com.ais.vehiclediagnostics.data.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.spec.ECGenParameterSpec

/**
 * Phone digital key — honest capability model (Liv paste, adapted).
 *
 * Cosmic can create a hardware-backed EC credential on this phone and
 * hold a provisioning profile for a vehicle. It CANNOT make that
 * credential unlock or start a car by itself: the vehicle maker (or
 * the phone wallet acting for the maker) must enroll/provision the
 * credential into the vehicle first. Until that enrollment exists,
 * status is PROVISIONING only — never ACTIVE, never an unlock claim.
 * No fob secret is copied or decrypted; this is a new credential
 * waiting for maker enrollment.
 */
enum class DigitalKeyStatus { NOT_CREATED, PROVISIONING }

data class DigitalKeyProfile(
    val vinLast6: String,
    val oem: VehicleOem,
    val status: DigitalKeyStatus,
    val publicKeyFingerprint: String?,
    val enrollmentNote: String =
        "Maker or wallet enrollment required — Cosmic cannot activate " +
            "a phone key or unlock the vehicle until the maker provisions " +
            "this credential."
)

object DigitalKeyManager {

    private fun aliasFor(vin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(vin.trim().uppercase().toByteArray(Charsets.UTF_8))
        return "cosmic_digital_key_" + digest.joinToString("") { "%02x".format(it) }.take(24)
    }

    /** Capability prefill from the existing proven VIN path: the caller
     *  passes the scanned VIN + OEM already detected in the app; WMI is
     *  only a prefill, never a substitute for the VIN decode. */
    fun profileFor(vin: String, oem: VehicleOem): DigitalKeyProfile {
        val clean = vin.trim().uppercase()
        if (clean.length < 6) {
            return DigitalKeyProfile("", oem, DigitalKeyStatus.NOT_CREATED, null)
        }
        val fingerprint = runCatching { fingerprint(clean) }.getOrNull()
        return DigitalKeyProfile(
            vinLast6 = clean.takeLast(6),
            oem = oem,
            status = if (fingerprint != null) DigitalKeyStatus.PROVISIONING
                     else DigitalKeyStatus.NOT_CREATED,
            publicKeyFingerprint = fingerprint
        )
    }

    /**
     * Create (or load) the hardware-backed EC P-256 credential for this
     * vehicle in Android Keystore. Private key never leaves Keystore.
     * Result is a PROVISIONING profile only.
     */
    fun createProvisioningCredential(vin: String, oem: VehicleOem): DigitalKeyProfile {
        val clean = vin.trim().uppercase()
        require(clean.length >= 6) { "Scan the vehicle VIN first" }
        val alias = aliasFor(clean)
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (!keyStore.containsAlias(alias)) {
            val generator = KeyPairGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore"
            )
            generator.initialize(
                KeyGenParameterSpec.Builder(
                    alias,
                    KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
                )
                    .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                    .setDigests(KeyProperties.DIGEST_SHA256)
                    .setUserAuthenticationRequired(false)
                    .build()
            )
            generator.generateKeyPair()
        }
        return profileFor(clean, oem)
    }

    private fun fingerprint(vin: String): String? {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val cert = keyStore.getCertificate(aliasFor(vin)) ?: return null
        val digest = MessageDigest.getInstance("SHA-256").digest(cert.publicKey.encoded)
        return digest.joinToString(":") { "%02X".format(it) }.take(23)
    }
}
