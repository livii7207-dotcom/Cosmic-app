import SwiftUI

// One code, in plain English. Advanced detail stays behind this one sheet.
// Definitions come from DtcDatabase (997 generic codes, Android parity);
// manufacturer-specific and unknown codes are labelled, never guessed,
// and there is no invented repair-cost range.

struct DTCDetailView: View {
    let dtc: DTC
    @Environment(\.dismiss) private var dismiss

    private var info: DTCInfo { DTCInfo.info(for: dtc) }

    var body: some View {
            ZStack {
                AppTheme.backgroundDark.ignoresSafeArea()
                ScrollView {
                    VStack(alignment: .leading, spacing: 16) {
                        Text(dtc.code)
                            .font(.system(size: 32, weight: .bold, design: .monospaced))
                            .foregroundColor(AppTheme.textPrimary)

                        if !info.title.isEmpty {
                            Text(info.title)
                                .font(.system(size: 17, weight: .semibold))
                                .foregroundColor(AppTheme.textPrimary)
                        }

                        Text(info.plainEnglish)
                            .font(.system(size: 17))
                            .foregroundColor(AppTheme.textSecondary)

                        if !info.possibleCauses.isEmpty {
                            VStack(alignment: .leading, spacing: 8) {
                                Text("Possible causes")
                                    .font(.system(size: 13, weight: .semibold))
                                    .foregroundColor(AppTheme.textDim)
                                    .textCase(.uppercase)
                                ForEach(info.possibleCauses, id: \.self) { cause in
                                    HStack(alignment: .top, spacing: 8) {
                                        Text("•")
                                            .foregroundColor(AppTheme.neonBlue)
                                        Text(cause)
                                            .font(.system(size: 15))
                                            .foregroundColor(AppTheme.textPrimary)
                                    }
                                }
                                Text("Generic possibilities for this code — not a diagnosis of your car.")
                                    .font(.system(size: 12))
                                    .foregroundColor(AppTheme.textDim)
                            }
                            .padding()
                            .cosmicCard()
                            .frame(maxWidth: .infinity, alignment: .leading)
                        }

                        VStack(alignment: .leading, spacing: 8) {
                            Text("What to do")
                                .font(.system(size: 13, weight: .semibold))
                                .foregroundColor(AppTheme.textDim)
                                .textCase(.uppercase)
                            Text(info.urgency)
                                .font(.system(size: 15, weight: .semibold))
                                .foregroundColor(AppTheme.textPrimary)
                        }
                        .padding()
                        .cosmicCard()
                        .frame(maxWidth: .infinity, alignment: .leading)

                        VStack(alignment: .leading, spacing: 8) {
                            Text("Repair cost")
                                .font(.system(size: 13, weight: .semibold))
                                .foregroundColor(AppTheme.textDim)
                                .textCase(.uppercase)
                            Text(info.costRange)
                                .font(.system(size: 15))
                                .foregroundColor(AppTheme.textPrimary)
                        }
                        .padding()
                        .cosmicCard()
                        .frame(maxWidth: .infinity, alignment: .leading)

                        HStack {
                            Text(dtc.system.description)
                            Text("·")
                            Text(dtc.type.rawValue)
                            Text("·")
                            Text(dtc.severity.rawValue)
                            if dtc.isManufacturerSpecific {
                                Text("·")
                                Text("Manufacturer-specific")
                            }
                        }
                        .font(.system(size: 13))
                        .foregroundColor(AppTheme.textDim)

                        CosmicButton(title: "Done", style: .primary) { dismiss() }
                            .frame(maxWidth: .infinity)
                    }
                    .padding()
                }
            }
            .navigationTitle("Fault code")
            .navigationBarTitleDisplayMode(.inline)
    }
}
