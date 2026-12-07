import SwiftUI

// One code, in plain English. Advanced detail stays behind this one sheet.

struct DTCDetailView: View {
    let dtc: DTC
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationView {
            ZStack {
                AppTheme.backgroundDark.ignoresSafeArea()
                ScrollView {
                    VStack(alignment: .leading, spacing: 16) {
                        Text(dtc.code)
                            .font(.system(size: 32, weight: .bold, design: .monospaced))
                            .foregroundColor(AppTheme.textPrimary)

                        Text(DTCInfo.info(for: dtc).plainEnglish)
                            .font(.system(size: 17))
                            .foregroundColor(AppTheme.textSecondary)

                        VStack(alignment: .leading, spacing: 8) {
                            Text("What to do")
                                .font(.system(size: 13, weight: .semibold))
                                .foregroundColor(AppTheme.textDim)
                                .textCase(.uppercase)
                            Text(DTCInfo.info(for: dtc).urgency)
                                .font(.system(size: 15, weight: .semibold))
                                .foregroundColor(AppTheme.textPrimary)
                        }
                        .padding()
                        .cosmicCard()
                        .frame(maxWidth: .infinity, alignment: .leading)

                        VStack(alignment: .leading, spacing: 8) {
                            Text("Rough cost")
                                .font(.system(size: 13, weight: .semibold))
                                .foregroundColor(AppTheme.textDim)
                                .textCase(.uppercase)
                            Text(DTCInfo.info(for: dtc).costRange)
                                .font(.system(size: 20, weight: .bold))
                                .foregroundColor(AppTheme.neonBlue)
                            Text(DTCInfo.estimateNote)
                                .font(.system(size: 12))
                                .foregroundColor(AppTheme.textDim)
                        }
                        .padding()
                        .cosmicCard()
                        .frame(maxWidth: .infinity, alignment: .leading)

                        HStack {
                            Text(dtc.system.description)
                            Text("·")
                            Text(dtc.type.rawValue)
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
}
