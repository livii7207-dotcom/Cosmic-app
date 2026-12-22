package com.ais.vehiclediagnostics.presentation.screen.vinscan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ais.vehiclediagnostics.data.recalls.RecallRepository
import com.ais.vehiclediagnostics.data.recalls.RecallResult
import com.ais.vehiclediagnostics.data.security.OemSeedKeyCalculator
import com.ais.vehiclediagnostics.data.security.VehicleOem
import com.ais.vehiclediagnostics.data.vin.VehicleIdentityRepository
import com.ais.vehiclediagnostics.data.vin.VinValidator
import com.ais.vehiclediagnostics.domain.model.VehicleInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class VinScanUiState(
    val scannedVin: String = "",
    val checkDigitOk: Boolean = true,
    val detectedOem: VehicleOem = VehicleOem.GENERIC,
    val manualVin: String = "",
    /** Manual-entry section expanded (capture screen toggle). */
    val showManualEntry: Boolean = false,
    /**
     * Capture -> check result, set once a VIN is accepted. Only facts
     * actually known from the VIN itself — never invented odometer,
     * recall, title or value numbers.
     */
    val checkResult: VinCheckResult? = null,
    val error: String? = null,
    val cameraError: Boolean = false,
    val saved: Boolean = false,
    /** True when a confident camera capture saved itself with zero taps. */
    val autoSaved: Boolean = false,
    /** Live feedback while scanning: best text seen so far, or a hint. */
    val liveHint: String = "Point at the VIN barcode or printed VIN",
    /** Best-guess VIN from fuzzy OCR matching, awaiting user confirmation. */
    val candidateVin: String = "",
    val candidateCheckDigitOk: Boolean = true,
    /** Bumped on "Scan again" so the screen rebinds CameraX and the analyzer restarts. */
    val scanNonce: Int = 0,
    /** Raw text the camera most recently read, shown live so a failing scan is never silent. */
    val lastSeenText: String = "",
    /**
     * Latest NHTSA decode from the repository. The result screen only
     * shows it when its VIN matches [scannedVin], so a previous car's
     * decode can never appear under a new scan.
     */
    val decodedInfo: VehicleInfo = VehicleInfo(),
    /** NHTSA recall check for the scanned car's year/make/model. */
    val recallChecking: Boolean = false,
    /** Null = not checked yet for this VIN (never shown as "none"). */
    val recallResult: RecallResult? = null
)

/**
 * Honest VIN check summary: what the VIN itself proves, and what it
 * does not. Odometer, recalls, title and value are NOT derived from
 * a VIN and are never shown as checked here.
 */
data class VinCheckResult(
    val maskedVin: String,
    val checkDigitOk: Boolean,
    val oemName: String,
    val titleStatus: String = "VIN profile only — title & odometer not checked"
)

/**
 * VinScanViewModel: Holds the result of a camera VIN scan (or a typed VIN).
 *
 * A scanned VIN only identifies the vehicle — it never invents fault codes,
 * key codes or start codes. The validated VIN is saved to
 * [VehicleIdentityRepository] immediately on a confident camera capture
 * (check digit valid — zero taps), or when the user confirms a fuzzy
 * candidate / typed VIN, so the Security screen can detect the OEM
 * without an OBD adapter connected.
 *
 * OCR is fuzzy by nature: when the camera sees text it cannot read cleanly,
 * the analyzer reports its best candidate ([onCandidateSeen]) and the UI
 * offers it for confirmation instead of silently discarding it.
 */
@HiltViewModel
class VinScanViewModel @Inject constructor(
    private val vehicleIdentity: VehicleIdentityRepository,
    private val recallRepository: RecallRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(VinScanUiState())
    val uiState: StateFlow<VinScanUiState> = _uiState.asStateFlow()

    // A candidate the user just rejected: don't re-offer the identical
    // read on the very next frame, or "No — keep scanning" does nothing.
    private var dismissedCandidateVin: String = ""
    private var dismissedCandidateAtMs: Long = 0L

    init {
        viewModelScope.launch {
            vehicleIdentity.decodedInfo.collect { decoded ->
                _uiState.update { it.copy(decodedInfo = decoded) }
            }
        }
    }

    /**
     * A VIN read by the camera. With [autoSave] set, a check-digit-valid
     * capture saves itself immediately (zero tap); the screen shows the
     * result and its Continue button goes to Security. A read whose check digit fails is
     * never auto-saved here — the analyzer routes those to the candidate
     * confirmation card instead.
     */
    fun onVinDetected(raw: String, autoSave: Boolean = false) {
        acceptVin(raw, saveImmediately = autoSave, autoSaved = autoSave)
    }

    private fun acceptVin(raw: String, saveImmediately: Boolean, autoSaved: Boolean) {
        // Capture once: repeated frames after a save must not save or
        // navigate twice. "Scan again" is the only way back to scanning.
        if (_uiState.value.saved) return
        when (val result = VinValidator.validate(raw)) {
            is VinValidator.Validation.Valid -> {
                val shouldSave = saveImmediately && (result.checkDigitOk || !autoSaved)
                if (shouldSave) vehicleIdentity.saveScannedVin(result.vin)
                // Decode for the result screen even before a typed VIN
                // is confirmed/saved (saveScannedVin also decodes).
                vehicleIdentity.decodeInBackground(result.vin)
                _uiState.update {
                    it.copy(
                        scannedVin = result.vin,
                        checkDigitOk = result.checkDigitOk,
                        detectedOem = OemSeedKeyCalculator.detectFromVin(result.vin),
                        candidateVin = "",
                        liveHint = "",
                        checkResult = buildVinCheckResult(result.vin, result.checkDigitOk),
                        error = null,
                        saved = shouldSave,
                        autoSaved = shouldSave && autoSaved,
                        // A new VIN means the old car's recall answer
                        // must never show under it.
                        recallChecking = false,
                        recallResult = null
                    )
                }
                // Saved (auto-capture or confirmed candidate): check
                // recalls now so the result is on this card, not just
                // in a notification. VehicleIdentityRepository checks
                // too; RecallRepository serializes + caches, so this
                // is one fetch and at most one notification.
                if (shouldSave) checkRecalls(forceRefresh = false)
            }
            is VinValidator.Validation.Invalid -> _uiState.update { it.copy(error = result.reason) }
        }
    }

    /**
     * Live feedback from the analyzer: the best fuzzy-OCR candidate seen
     * so far, or a hint when text is visible but not readable yet.
     * Ignored once a clean VIN has been found.
     */
    fun onCandidateSeen(candidate: VinValidator.OcrCandidate?, sawText: Boolean, seenText: String) {
        val snippet = seenText.replace(Regex("\\s+"), " ").trim().take(120)
        _uiState.update { state ->
            if (state.scannedVin.isNotBlank()) return@update state
            // Candidate stickiness: frames arrive ~2x/second and most
            // yield no candidate, so overwriting unconditionally made
            // the confirmation card flicker in and out before it could
            // be tapped. Keep the shown candidate until a better one
            // (check digit matches) replaces it or the user dismisses it.
            val dismissedRecently = candidate != null &&
                candidate.vin == dismissedCandidateVin &&
                System.currentTimeMillis() - dismissedCandidateAtMs < 15_000
            val effective = when {
                candidate == null || dismissedRecently -> null
                state.candidateVin.isBlank() -> candidate
                candidate.vin == state.candidateVin -> candidate
                candidate.checkDigitOk && !state.candidateCheckDigitOk -> candidate
                else -> null
            }
            val shownVin = effective?.vin ?: state.candidateVin
            val shownCheckOk = effective?.checkDigitOk ?: state.candidateCheckDigitOk
            state.copy(
                candidateVin = shownVin,
                candidateCheckDigitOk = shownCheckOk,
                lastSeenText = snippet,
                liveHint = when {
                    shownVin.isNotBlank() -> ""
                    sawText -> "I can see text but can't read it yet — hold steady, " +
                        "move closer, and keep the VIN inside the frame."
                    else -> "Point at the VIN barcode or printed VIN"
                }
            )
        }
    }

    /**
     * The user confirmed the fuzzy-OCR candidate. That confirmation is
     * the one deliberate tap for an uncertain read, so it saves and
     * navigates immediately — no second "Use this VIN" tap.
     */
    fun confirmCandidate() {
        val candidate = _uiState.value.candidateVin
        if (candidate.isBlank()) return
        acceptVin(candidate, saveImmediately = true, autoSaved = false)
    }

    /** The user rejected the candidate — keep scanning for a cleaner read. */
    fun dismissCandidate() {
        dismissedCandidateVin = _uiState.value.candidateVin
        dismissedCandidateAtMs = System.currentTimeMillis()
        _uiState.update { it.copy(candidateVin = "", liveHint = "Point at the VIN barcode or printed VIN") }
    }

    fun toggleManualEntry() {
        _uiState.update { it.copy(showManualEntry = !it.showManualEntry) }
    }

    private fun buildVinCheckResult(vin: String, checkDigitOk: Boolean): VinCheckResult =
        VinCheckResult(
            maskedVin = if (vin.length >= 8)
                vin.take(3) + "••••••" + vin.takeLast(5) else vin,
            checkDigitOk = checkDigitOk,
            oemName = OemSeedKeyCalculator.detectFromVin(vin).displayName
        )

    fun updateManualVin(text: String) {
        _uiState.update {
            it.copy(manualVin = text.uppercase().filter { ch -> ch.isLetterOrDigit() })
        }
    }

    fun validateManualVin() {
        onVinDetected(_uiState.value.manualVin)
    }

    fun onCameraError() {
        _uiState.update { it.copy(cameraError = true) }
    }

    fun confirmVin() {
        if (_uiState.value.saved) return
        val vin = _uiState.value.scannedVin
        if (vin.isBlank()) return
        vehicleIdentity.saveScannedVin(vin)
        _uiState.update {
            it.copy(
                saved = true,
                checkResult = buildVinCheckResult(vin, it.checkDigitOk)
            )
        }
        checkRecalls(forceRefresh = false)
    }

    /**
     * Manual recall check ("Check recalls" / "Check again" in the VIN
     * card): always asks NHTSA, falls back to the saved answer
     * offline, and says so honestly when there is no answer at all.
     */
    fun checkRecalls(forceRefresh: Boolean = true) {
        val vin = _uiState.value.scannedVin
        if (vin.isBlank() || _uiState.value.recallChecking) return
        _uiState.update { it.copy(recallChecking = true) }
        viewModelScope.launch {
            val result = recallRepository.checkByVin(vin, forceRefresh)
            _uiState.update { state ->
                // Drop the answer if the user already scanned another car.
                if (state.scannedVin.equals(vin, ignoreCase = true)) {
                    state.copy(recallChecking = false, recallResult = result)
                } else {
                    state.copy(recallChecking = false)
                }
            }
        }
    }

    fun scanAgain() {
        // Clearing ViewModel state alone is not enough: the analyzer
        // stops after its first valid VIN (see VinAnalyzer.reset), so
        // bump scanNonce to make the screen rebind CameraX with a
        // reset analyzer. Without this, "Scan again" never scans again.
        dismissedCandidateVin = ""
        _uiState.update {
            it.copy(
                scannedVin = "",
                checkDigitOk = true,
                candidateVin = "",
                checkResult = null,
                showManualEntry = false,
                error = null,
                saved = false,
                autoSaved = false,
                recallChecking = false,
                recallResult = null,
                lastSeenText = "",
                liveHint = "Point at the VIN barcode or printed VIN",
                scanNonce = it.scanNonce + 1
            )
        }
    }
}
