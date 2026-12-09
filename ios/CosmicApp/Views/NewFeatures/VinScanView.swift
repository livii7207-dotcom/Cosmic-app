import SwiftUI

// Scan VIN: manual entry + validation.
//
// Android has a camera scan here (ML Kit); iPhone camera scanning is
// not ported — this screen is the manual-entry fallback Android also
// ships, with the same validation: 17 characters from the VIN alphabet
// (I, O and Q are never used), fuzzy repair of lookalike characters
// (O→0, I→1, Q→0) offered for confirmation, and the check digit used
// only as an advisory double-check signal. A valid VIN hands off to
// the pre-purchase check.

struct VinScanView: View {
    @EnvironmentObject private var obdManager: ActiveOBDManager

    @State private var vinText = ""
    @State private var result: VinValidator.Validation? = nil
    @State private var repairedCandidate: String? = nil

    private var normalized: String { VinValidator.normalize(vinText) }

    private var carVin: String {
        obdManager.session.vehicleInfo.vin
    }

    var body: some View {
            ZStack {
                AppTheme.background.ignoresSafeArea()

                ScrollView {
                    VStack(alignment: .leading, spacing: 16) {
                        Text("Type the 17-character VIN from the windshield plate or the driver's door jamb sticker.")
                            .font(.system(size: 14))
                            .foregroundColor(AppTheme.textSecondary)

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

                        Text("Camera scanning isn't on iPhone yet — type the VIN in for now. Nothing here is guessed: the VIN is only checked for the right length, the right characters, and (as a double-check) the right check digit.")
                            .font(.system(size: 12))
                            .foregroundColor(AppTheme.textDim)
                    }
                    .padding()
                }
            }
            .navigationTitle("Scan VIN")
            .navigationBarTitleDisplayMode(.inline)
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
