import SwiftUI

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

    private var normalized: String { VinValidator.normalize(vinText) }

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

                        VinCameraView(controller: camera)

                        if let candidate = camera.candidate, camera.foundVin == nil {
                            candidateCard(candidate)
                        }

                        if camera.foundVin != nil {
                            CosmicButton(title: "Scan again", icon: "arrow.counterclockwise", style: .secondary) {
                                result = nil
                                camera.scanAgain()
                            }
                            .frame(maxWidth: .infinity)
                        }

                        if !carVin.isEmpty {
                            Button {
                                vinText = carVin
                                result = nil
                                repairedCandidate = nil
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

                        TextField("17-character VIN", text: $vinText)
                            .textInputAutocapitalization(.characters)
                            .autocorrectionDisabled()
                            .font(.system(size: 16, design: .monospaced))
                            .textFieldStyle(CosmicTextFieldStyle())
                            .onChange(of: vinText) { _ in
                                result = nil
                                repairedCandidate = nil
                            }

                        Text("\(normalized.count)/17 characters")
                            .font(.system(size: 12))
                            .foregroundColor(AppTheme.textDim)

                        CosmicButton(title: "Check this VIN", icon: "checkmark.shield.fill", style: .primary) {
                            validate()
                        }
                        .frame(maxWidth: .infinity)
                        .disabled(normalized.count != 17)

                        if let result {
                            resultCard(result)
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

                        Text("Scanning runs on this phone — no image leaves it. A read whose check digit matches is saved and opened in the buyer's report automatically; anything less certain is shown for you to confirm against the plate, and nothing is guessed.")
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
                repairedCandidate = nil
                capturedReportVin = foundVin
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.65) {
                    if camera.foundVin == foundVin && !showCapturedReport {
                        showCapturedReport = true
                    }
                }
            }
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
                if let year = VinValidator.modelYear(vin: vin) {
                    Text("Model year (from the VIN's year code): \(year)")
                        .font(.system(size: 13))
                        .foregroundColor(AppTheme.textSecondary)
                }
                if !checkDigitOk {
                    Text("Heads up: the check digit doesn't match, which usually means one character was mistyped. Double-check the plate before you rely on it.")
                        .font(.system(size: 13))
                        .foregroundColor(AppTheme.statusWarning)
                }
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

    // MARK: - Validation

    private func validate() {
        repairedCandidate = nil
        let validation = VinValidator.validate(vinText)
        switch validation {
        case .valid:
            result = validation
        case .invalid:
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
