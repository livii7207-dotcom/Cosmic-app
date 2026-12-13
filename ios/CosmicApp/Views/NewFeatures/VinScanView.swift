import SwiftUI
import UIKit

// Scan VIN: camera barcode scan + OCR fallback + manual entry.
//
// Point at the door-jamb VIN barcode (Code 39, or a QR / Data Matrix
// code carrying the VIN) and a check-digit-valid read captures
// instantly; printed VINs are read by OCR through the same
// extraction logic as Android. Validation is shared: 17 characters
// from the VIN alphabet (I, O and Q are never used), fuzzy repair of
// lookalike characters (O→0, I→1, Q→0) offered for confirmation,
// and the check digit used as an advisory double-check signal. A
// confident capture (check digit valid) hands off to the
// pre-purchase check automatically — zero taps. Only a fuzzy read
// asks for confirmation, and that confirmation is the last tap.

/// Honest VIN check summary (Android's VinCheckResult): what the
/// VIN itself proves, and what it does not. Title, odometer,
/// recalls and value are NOT derived from a VIN and are never
/// shown as checked here — the stolen/salvage question is handed
/// to the free NICB VINCheck lookup instead.
struct VinCheckResult {
    let vin: String
    let maskedVin: String
    let checkDigitOk: Bool
    let modelYear: Int?
    let titleStatus: String

    init(vin: String, checkDigitOk: Bool) {
        self.vin = vin
        // Same mask as Android: first 3 + bullets + last 5, so the
        // header identifies the car without printing the whole VIN.
        self.maskedVin = vin.count >= 8
            ? String(vin.prefix(3)) + "••••••" + String(vin.suffix(5))
            : vin
        self.checkDigitOk = checkDigitOk
        self.modelYear = VinValidator.modelYear(vin: vin)
        self.titleStatus = "VIN profile only — title, odometer & recalls not checked"
    }
}

struct VinScanView: View {
    @EnvironmentObject private var obdManager: ActiveOBDManager

    @StateObject private var camera = VinCameraController()
    @State private var vinText = ""
    @State private var result: VinValidator.Validation? = nil
    @State private var repairedCandidate: String? = nil
    /// Zero-tap handoff: set on a confident capture (or a confirmed
    /// candidate) to open the buyer's report with the VIN filled in.
    @State private var showCapturedReport = false
    @State private var capturedReportVin = ""
    /// NHTSA vPIC decode for the current VIN, when it identified the
    /// car. Nil while looking up, offline, or unidentified — the
    /// lookup is silent and never blocks the scan flow.
    @State private var decodedVin: DecodedVin? = nil
    @State private var isDecodingVin = false
    /// Capture -> check result, set once a VIN is accepted (camera
    /// capture, confirmed candidate, or a typed VIN that validates).
    /// Drives the masked header and the honest result card.
    @State private var checkResult: VinCheckResult? = nil
    /// Manual-entry section expanded (capture screen toggle). The
    /// section also shows itself when the camera can't be used, so
    /// typing is never hidden behind a toggle with no camera.
    @State private var showManualEntry = false
    /// True after the NICB row copied the VIN, so the card can say
    /// what to do on the site that just opened.
    @State private var nicbVinCopied = false

    private var normalized: String { VinValidator.normalize(vinText) }

    private var cameraUnavailable: Bool {
        switch camera.accessState {
        case .denied, .unavailable(_): return true
        case .notDetermined, .authorized: return false
        }
    }

    private var manualEntryVisible: Bool {
        showManualEntry || cameraUnavailable
    }

    private var carVin: String {
        obdManager.session.vehicleInfo.vin
    }

    var body: some View {
            ZStack {
                AppTheme.background.ignoresSafeArea()

                ScrollView {
                    VStack(alignment: .leading, spacing: 16) {
                        Text("Point the camera at the VIN barcode on the driver's door jamb — it captures like a barcode scanner. No barcode? It reads the printed VIN, and you can always type it in.")
                            .font(.system(size: 14))
                            .foregroundColor(AppTheme.textSecondary)

                        // Capture -> check: once a VIN is accepted the
                        // header names it masked, like Android's
                        // "1HG••••••12345 · Vehicle Check" subtitle.
                        if let checkResult {
                            maskedHeader(checkResult)
                        }

                        VinCameraView(controller: camera)

                        if let candidate = camera.candidate, camera.foundVin == nil {
                            candidateCard(candidate)
                        }

                        if camera.foundVin != nil || checkResult != nil {
                            CosmicButton(title: "Scan another VIN", icon: "arrow.counterclockwise", style: .secondary) {
                                scanAnother()
                            }
                            .frame(maxWidth: .infinity)
                        }

                        if !carVin.isEmpty {
                            Button {
                                vinText = carVin
                                result = nil
                                checkResult = nil
                                nicbVinCopied = false
                                repairedCandidate = nil
                                showManualEntry = true
                                decodeVin(carVin)
                            } label: {
                                HStack {
                                    Image(systemName: "car.fill")
                                        .foregroundColor(AppTheme.accent)
                                    Text("Use the car's VIN")
                                        .font(.system(size: 14, weight: .semibold))
                                        .foregroundColor(AppTheme.accent)
                                    Spacer()
                                    Text(carVin)
                                        .font(.system(size: 11, design: .monospaced))
                                        .foregroundColor(AppTheme.textSecondary)
                                }
                                .padding()
                                .cosmicCard()
                            }
                            .buttonStyle(.plain)
                        }

                        // Manual entry toggle (Android's "Enter
                        // Manually" pill). When the camera is denied
                        // or unavailable the section is simply shown
                        // — typing is the only way in then.
                        if !cameraUnavailable {
                            Button {
                                withAnimation(.easeInOut(duration: 0.2)) {
                                    showManualEntry.toggle()
                                }
                            } label: {
                                HStack(spacing: 8) {
                                    Image(systemName: "keyboard")
                                        .foregroundColor(AppTheme.accent)
                                    Text(manualEntryVisible ? "Hide manual entry" : "Enter manually")
                                        .font(.system(size: 14, weight: .semibold))
                                        .foregroundColor(AppTheme.accent)
                                    Spacer()
                                    Image(systemName: manualEntryVisible ? "chevron.up" : "chevron.down")
                                        .font(.system(size: 12, weight: .semibold))
                                        .foregroundColor(AppTheme.textDim)
                                }
                                .padding()
                                .cosmicCard()
                            }
                            .buttonStyle(.plain)
                            .accessibilityLabel(manualEntryVisible ? "Hide manual VIN entry" : "Enter VIN manually")
                        }

                        if manualEntryVisible {
                            TextField("17-character VIN", text: $vinText)
                                .textInputAutocapitalization(.characters)
                                .autocorrectionDisabled()
                                .font(.system(size: 16, design: .monospaced))
                                .textFieldStyle(CosmicTextFieldStyle())
                                .onChange(of: vinText) { _ in
                                    // Clear a result for a different VIN;
                                    // keep one that matches the field
                                    // (the repair/capture paths set the
                                    // field and the result together).
                                    switch result {
                                    case .valid(let resultVin, _) where resultVin == normalized:
                                        break
                                    case .none:
                                        break
                                    default:
                                        result = nil
                                    }
                                    repairedCandidate = nil
                                    nicbVinCopied = false
                                    // A check result belongs to one VIN
                                    // only — editing the field retires it
                                    // (and its masked header) instead of
                                    // leaving a stale result on screen.
                                    if checkResult?.vin != normalized {
                                        checkResult = nil
                                    }
                                    // A decode belongs to one VIN only.
                                    if decodedVin?.vin != normalized {
                                        decodedVin = nil
                                    }
                                }

                            Text("\(normalized.count)/17 characters")
                                .font(.system(size: 12))
                                .foregroundColor(AppTheme.textDim)

                            CosmicButton(title: "Check this VIN", icon: "checkmark.shield.fill", style: .primary) {
                                validate()
                            }
                            .frame(maxWidth: .infinity)
                            .disabled(normalized.count != 17)
                        }

                        if let result {
                            resultCard(result)
                        }

                        if isDecodingVin {
                            HStack(spacing: 8) {
                                ProgressView()
                                Text("Looking up this VIN…")
                                    .font(.system(size: 13))
                                    .foregroundColor(AppTheme.textSecondary)
                            }
                        }

                        if let decodedVin {
                            decodedCard(decodedVin)
                        }

                        if let repaired = repairedCandidate {
                            VStack(alignment: .leading, spacing: 8) {
                                Text("Did you mean this?")
                                    .font(.system(size: 14, weight: .semibold))
                                    .foregroundColor(AppTheme.textPrimary)
                                Text("I, O and Q never appear in a VIN — your entry had a lookalike character. This fixes it:")
                                    .font(.system(size: 13))
                                    .foregroundColor(AppTheme.textSecondary)
                                Text(repaired)
                                    .font(.system(size: 16, design: .monospaced))
                                    .foregroundColor(AppTheme.textPrimary)
                                CosmicButton(title: "Use this VIN", style: .secondary) {
                                    vinText = repaired
                                    repairedCandidate = nil
                                    validate()
                                }
                                .frame(maxWidth: .infinity)
                            }
                            .padding()
                            .cosmicCard()
                        }

                        Text("Scanning runs on this phone — no image leaves it. The VIN itself is sent to NHTSA's free vPIC lookup to identify the car, and the result is cached on this phone. A read whose check digit matches is saved and opened in the buyer's report automatically; anything less certain is shown for you to confirm against the plate, and nothing is guessed.")
                            .font(.system(size: 12))
                            .foregroundColor(AppTheme.textDim)
                    }
                    .padding()
                }
            }
            .navigationTitle("Scan VIN")
            .navigationBarTitleDisplayMode(.inline)
            .navigationDestination(isPresented: $showCapturedReport) {
                PrePurchaseView(initialVIN: capturedReportVin)
                    .id(capturedReportVin)
            }
            .onAppear { camera.start() }
            .onDisappear { camera.stop() }
            .onChange(of: camera.foundVin) { foundVin in
                guard let foundVin else { return }
                // Zero tap: a confident capture (check digit valid), or
                // a fuzzy candidate the user just confirmed, saves into
                // the buyer's report and opens it. The VIN stays visible
                // on the preview during the brief success moment and in
                // the report's editable VIN field afterwards, so a wrong
                // character is easy to correct or rescan. Guarded by
                // the foundVin identity check so repeated frames and
                // returning from the report never navigate twice.
                vinText = foundVin
                result = VinValidator.validate(foundVin)
                if case .valid(let vin, let checkDigitOk) = result {
                    checkResult = VinCheckResult(vin: vin, checkDigitOk: checkDigitOk)
                }
                nicbVinCopied = false
                repairedCandidate = nil
                decodeVin(foundVin)
                capturedReportVin = foundVin
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.65) {
                    if camera.foundVin == foundVin && !showCapturedReport {
                        showCapturedReport = true
                    }
                }
            }
    }

    // MARK: - Capture -> check header / NICB / scan another

    @ViewBuilder
    private func maskedHeader(_ check: VinCheckResult) -> some View {
        HStack(spacing: 8) {
            Image(systemName: check.checkDigitOk ? "checkmark.shield.fill" : "exclamationmark.shield.fill")
                .foregroundColor(check.checkDigitOk ? AppTheme.statusGood : AppTheme.statusWarning)
            VStack(alignment: .leading, spacing: 2) {
                Text("\(check.maskedVin) · Vehicle Check")
                    .font(.system(size: 14, weight: .semibold, design: .monospaced))
                    .foregroundColor(AppTheme.textPrimary)
                Text(check.titleStatus)
                    .font(.system(size: 12))
                    .foregroundColor(AppTheme.textSecondary)
            }
            Spacer(minLength: 0)
        }
        .padding()
        .cosmicCard()
        .accessibilityElement(children: .combine)
        .accessibilityLabel("Vehicle check for VIN ending \(String(check.vin.suffix(5))). \(check.titleStatus)")
    }

    /// NICB VINCheck handoff row: Cosmic does not verify stolen /
    /// salvage status itself. Tapping copies the VIN (the site has
    /// a captcha and can't be prefilled reliably) and opens the
    /// free public lookup. Manual tap only — never automatic.
    @ViewBuilder
    private func nicbRow(vin: String) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Button {
                openNicbVinCheck(vin: vin)
            } label: {
                HStack(spacing: 8) {
                    Image(systemName: "magnifyingglass.circle.fill")
                        .foregroundColor(AppTheme.accent)
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Stolen / salvage check")
                            .font(.system(size: 14, weight: .semibold))
                            .foregroundColor(AppTheme.textPrimary)
                        Text("Free at NICB VINCheck — VIN copied for you. Cosmic itself can't verify stolen status.")
                            .font(.system(size: 12))
                            .foregroundColor(AppTheme.textSecondary)
                            .multilineTextAlignment(.leading)
                    }
                    Spacer(minLength: 0)
                    Image(systemName: "arrow.up.right.square")
                        .foregroundColor(AppTheme.textDim)
                }
                .padding(12)
                .background(AppTheme.accent.opacity(0.08))
                .clipShape(RoundedRectangle(cornerRadius: 12))
            }
            .buttonStyle(.plain)
            if nicbVinCopied {
                Text("VIN copied — paste it into VINCheck.")
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundColor(AppTheme.statusGood)
            }
        }
    }

    private func openNicbVinCheck(vin: String) {
        guard !vin.isEmpty else { return }
        UIPasteboard.general.string = vin
        nicbVinCopied = true
        if let url = URL(string: "https://www.nicb.org/vincheck") {
            UIApplication.shared.open(url)
        }
    }

    /// Back to a clean capture state: previous VIN, result, decode
    /// and manual entry all cleared so nothing stale carries over
    /// to the next car.
    private func scanAnother() {
        result = nil
        checkResult = nil
        vinText = ""
        repairedCandidate = nil
        decodedVin = nil
        isDecodingVin = false
        nicbVinCopied = false
        showManualEntry = false
        capturedReportVin = ""
        camera.scanAgain()
    }

    // MARK: - Fuzzy candidate

    @ViewBuilder
    private func candidateCard(_ candidate: VinValidator.Candidate) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Is this your VIN?")
                .font(.system(size: 14, weight: .semibold))
                .foregroundColor(AppTheme.textPrimary)
            Text(candidate.vin)
                .font(.system(size: 16, weight: .semibold, design: .monospaced))
                .foregroundColor(AppTheme.textPrimary)
            Text(candidate.checkDigitOk
                 ? "The check digit matches, which usually means this read is exact. Compare it against the plate anyway."
                 : "The check digit doesn't match, so a character may be misread. Compare it against the plate character by character.")
                .font(.system(size: 13))
                .foregroundColor(AppTheme.textSecondary)
            HStack(spacing: 10) {
                CosmicButton(title: "Yes, use this VIN", style: .primary) {
                    camera.confirmCandidate()
                }
                .frame(maxWidth: .infinity)
                CosmicButton(title: "No — keep scanning", style: .secondary) {
                    camera.dismissCandidate()
                }
                .frame(maxWidth: .infinity)
            }
        }
        .padding()
        .cosmicCard()
    }

    // MARK: - Result

    @ViewBuilder
    private func resultCard(_ result: VinValidator.Validation) -> some View {
        switch result {
        case .valid(let vin, let checkDigitOk):
            VStack(alignment: .leading, spacing: 8) {
                HStack(spacing: 8) {
                    Image(systemName: "checkmark.circle.fill")
                        .foregroundColor(AppTheme.statusGood)
                    Text("That's a valid VIN structure")
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundColor(AppTheme.textPrimary)
                }
                Text(vin)
                    .font(.system(size: 15, design: .monospaced))
                    .foregroundColor(AppTheme.textPrimary)
                // The explicit check result: only what the VIN
                // itself proves. Title, odometer, recalls & value
                // are not checked here and no numbers are invented
                // for them.
                let check = (checkResult?.vin == vin)
                    ? checkResult!
                    : VinCheckResult(vin: vin, checkDigitOk: checkDigitOk)
                if let year = check.modelYear {
                    Text("Model year (from the VIN's year code): \(year)")
                        .font(.system(size: 13))
                        .foregroundColor(AppTheme.textSecondary)
                }
                if checkDigitOk {
                    Text("Check digit matches — the read is consistent with the VIN.")
                        .font(.system(size: 13))
                        .foregroundColor(AppTheme.textSecondary)
                } else {
                    Text("Heads up: the check digit doesn't match, which usually means one character was mistyped. Double-check the plate before you rely on it.")
                        .font(.system(size: 13))
                        .foregroundColor(AppTheme.statusWarning)
                }
                Text(check.titleStatus + ". Title, odometer, recalls & value aren't checked here — a VIN alone can't prove them.")
                    .font(.system(size: 12))
                    .foregroundColor(AppTheme.textDim)

                // Stolen/salvage is NOT checked in Cosmic — there is
                // no free stolen-vehicle API. This row hands off to
                // NICB VINCheck (manual tap only, VIN copied).
                nicbRow(vin: vin)

                NavigationLink(destination: PrePurchaseView(initialVIN: vin)) {
                    Text("Run a buyer's check on this car")
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundColor(.white)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 12)
                        .background(AppTheme.accent)
                        .clipShape(RoundedRectangle(cornerRadius: 12))
                }
                .buttonStyle(.plain)
                CosmicButton(title: "Scan another VIN", icon: "arrow.counterclockwise", style: .secondary) {
                    scanAnother()
                }
                .frame(maxWidth: .infinity)
            }
            .padding()
            .cosmicCard()

        case .invalid(let reason):
            VStack(alignment: .leading, spacing: 8) {
                HStack(spacing: 8) {
                    Image(systemName: "exclamationmark.triangle.fill")
                        .foregroundColor(AppTheme.statusWarning)
                    Text("Not a valid VIN yet")
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundColor(AppTheme.textPrimary)
                }
                Text(reason)
                    .font(.system(size: 13))
                    .foregroundColor(AppTheme.textSecondary)
            }
            .padding()
            .cosmicCard()
        }
    }

    // MARK: - VIN decode (NHTSA vPIC)

    @ViewBuilder
    private func decodedCard(_ decoded: DecodedVin) -> some View {
        // If this is the connected car's VIN, car-read data wins:
        // the decode only fills blanks (mergedWithDecoded).
        let carInfo = obdManager.session.vehicleInfo
        let mergedTitle = carInfo.mergedWithDecoded(decoded).displayName
        let title = carInfo.vin.uppercased() == decoded.vin
            && mergedTitle != "Unknown Vehicle"
            ? mergedTitle
            : decoded.displayName
        VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 8) {
                Image(systemName: "car.fill")
                    .foregroundColor(AppTheme.accent)
                Text(title.isEmpty ? "What this VIN says" : title)
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundColor(AppTheme.textPrimary)
            }
            ForEach(decoded.summaryRows.indices, id: \.self) { index in
                HStack(alignment: .top, spacing: 8) {
                    Text(decoded.summaryRows[index].label)
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundColor(AppTheme.textSecondary)
                        .frame(width: 110, alignment: .leading)
                    Text(decoded.summaryRows[index].value)
                        .font(.system(size: 13))
                        .foregroundColor(AppTheme.textPrimary)
                    Spacer(minLength: 0)
                }
            }
            Text("From NHTSA's VIN database for this VIN. If it doesn't match the car in front of you, trust the car — and check the VIN plate carefully.")
                .font(.system(size: 12))
                .foregroundColor(AppTheme.textDim)
        }
        .padding()
        .cosmicCard()
    }

    /// Look the VIN up (cache first, then vPIC). Silent on failure:
    /// no card, no error, scan flow untouched.
    private func decodeVin(_ vin: String) {
        let normalizedVin = VinValidator.normalize(vin)
        guard VinValidator.isValidStructure(normalizedVin) else { return }
        if let cached = VinDecoderService.cachedDecode(vin: normalizedVin) {
            decodedVin = cached
            isDecodingVin = false
            return
        }
        decodedVin = nil
        isDecodingVin = true
        Task {
            let decoded = await VinDecoderService.decode(vin: normalizedVin)
            // Only show it if the field still holds this VIN.
            if normalized == normalizedVin {
                decodedVin = decoded
            }
            isDecodingVin = false
        }
    }

    // MARK: - Validation

    private func validate() {
        repairedCandidate = nil
        let validation = VinValidator.validate(vinText)
        switch validation {
        case .valid(let vin, let checkDigitOk):
            result = validation
            checkResult = VinCheckResult(vin: vin, checkDigitOk: checkDigitOk)
            nicbVinCopied = false
            decodeVin(vin)
        case .invalid:
            checkResult = nil
            // Offer the fuzzy repair before showing the error: a typed
            // O, I or Q is almost always a lookalike for 0 or 1.
            if let repaired = VinValidator.correctConfusions(normalized), repaired != normalized {
                repairedCandidate = repaired
                result = nil
            } else {
                result = validation
            }
        }
    }
}
