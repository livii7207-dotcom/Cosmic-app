package com.ais.vehiclediagnostics.data.billing

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Whether a real payment method is wired up for pay-per-key. */
enum class PaymentStatus {
    /** No billing SDK is integrated yet — the app cannot charge a card. */
    NOT_CONFIGURED,
    /** Google Play Billing (or another processor) is integrated and live. */
    CONFIGURED
}

/**
 * PayPerKeyManager: Tracks $19.99 pay-per-key credits.
 *
 * The UI and the key-programming flow are wired, but NO real payment is
 * connected in this build: [paymentStatus] stays NOT_CONFIGURED until a
 * billing integration (Google Play Billing) is added. Nothing here charges
 * a card or talks to a payment processor.
 *
 * Credits are in-memory for now — they reset when the app restarts. Once
 * real payments exist, credits must be granted by the billing backend /
 * Play Billing purchase acknowledgement, not by this class.
 */
@Singleton
class PayPerKeyManager @Inject constructor() {

    private val _paymentStatus = MutableStateFlow(PaymentStatus.NOT_CONFIGURED)
    val paymentStatus: StateFlow<PaymentStatus> = _paymentStatus.asStateFlow()

    private val _keyCredits = MutableStateFlow(0)
    val keyCredits: StateFlow<Int> = _keyCredits.asStateFlow()

    /** Called by the billing integration once Google Play Billing is wired up. */
    fun markPaymentConfigured() {
        _paymentStatus.value = PaymentStatus.CONFIGURED
    }

    /**
     * Test-only: grants one free credit so Liv can try the key-programming
     * flow end to end without a payment. Never grant credits for real
     * purchases from here — that must come from the billing backend.
     */
    fun grantTestCredit() {
        _keyCredits.value += 1
    }

    /** Spends one credit. Returns false when there is no credit to spend. */
    fun consumeCredit(): Boolean {
        if (_keyCredits.value <= 0) return false
        _keyCredits.value -= 1
        return true
    }
}
