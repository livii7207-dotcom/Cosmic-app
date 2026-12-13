import SwiftUI
import MapKit

// Talk to a mechanic: one shareable summary, plus real nearby shops.
// Nothing is sent to any shop — you choose who to call.

struct MechanicView: View {
    @EnvironmentObject private var obdManager: ActiveOBDManager
    @Environment(\.dismiss) private var dismiss
    @StateObject private var shops = ShopFinder()

    @State private var isLoading = false
    @State private var scan = ScanResult()
    @State private var summaryText = ""
    @State private var showShare = false
    @State private var loaded = false
    @State private var incompleteMonitors: Int?

    private var score: HealthScore {
        HealthScore.compute(scan: scan, batteryVoltage: obdManager.batteryVoltage, coolantTempC: nil, incompleteMonitors: incompleteMonitors)
    }

    var body: some View {
            ZStack {
                AppTheme.backgroundDark.ignoresSafeArea()
                ScrollView {
                    VStack(alignment: .leading, spacing: 16) {
                        Text("Share a short summary with a mechanic and ask for a quote. Nothing is sent — you choose who to contact.")
                            .font(.system(size: 14))
                            .foregroundColor(AppTheme.textSecondary)

                        if isLoading {
                            HStack { CosmicSpinner(); Text("Reading the latest scan…").font(.system(size: 14)).foregroundColor(AppTheme.textSecondary) }
                        } else if loaded {
                            VStack(alignment: .leading, spacing: 8) {
                                Text(score.scoreValue.map { "\($0)/100 — \(score.verdict)" } ?? score.verdict)
                                    .font(.system(size: 17, weight: .semibold))
                                    .foregroundColor(AppTheme.textPrimary)
                                Text(scan.dtcReadFailed
                                     ? "The fault codes couldn't be read — try the check again."
                                     : (scan.totalDTCs == 0
                                     ? "No fault codes in the latest scan."
                                     : "\(scan.totalDTCs) fault code\(scan.totalDTCs == 1 ? "" : "s"): \(scan.allDTCs.map(\.code).joined(separator: ", "))"))
                                    .font(.system(size: 14))
                                    .foregroundColor(AppTheme.textSecondary)
                            }
                            .padding()
                            .cosmicCard()
                            .frame(maxWidth: .infinity, alignment: .leading)

                            CosmicButton(title: "Share summary with a mechanic", icon: "square.and.arrow.up", style: .primary) {
                                summaryText = VehicleReport.mechanicText(
                                    vehicleName: obdManager.session.vehicleInfo.displayName,
                                    vin: obdManager.session.vehicleInfo.vin,
                                    scan: scan,
                                    batteryVoltage: obdManager.batteryVoltage,
                                    score: score
                                )
                                showShare = true
                            }
                            .frame(maxWidth: .infinity)
                        }

                        Divider().background(AppTheme.divider)

                        Text("Shops near you")
                            .font(.system(size: 16, weight: .semibold))
                            .foregroundColor(AppTheme.textPrimary)

                        CosmicButton(title: "Find shops near me", icon: "mappin.and.ellipse", style: .secondary, isLoading: shops.isSearching) {
                            shops.search()
                        }
                        .frame(maxWidth: .infinity)

                        if let message = shops.message {
                            Text(message)
                                .font(.system(size: 13))
                                .foregroundColor(AppTheme.textSecondary)
                        }

                        ForEach(shops.shops) { shop in
                            shopRow(shop)
                        }

                        Button {
                            UIApplication.shared.open(ShopFinder.appleMapsSearchURL)
                        } label: {
                            HStack {
                                Image(systemName: "map.fill")
                                Text("Search in Apple Maps")
                                    .font(.system(size: 14, weight: .semibold))
                            }
                            .foregroundColor(AppTheme.neonBlue)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 12)
                            .background(AppTheme.neonBlue.opacity(0.1))
                            .clipShape(RoundedRectangle(cornerRadius: 10))
                        }

                        Text("Shop names, distances, and phone numbers come from Apple Maps. If a shop isn't listed here, it doesn't mean it doesn't exist — check Apple Maps.")
                            .font(.system(size: 12))
                            .foregroundColor(AppTheme.textDim)
                    }
                    .padding()
                }
            }
            .navigationTitle("Talk to a mechanic")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button("Close") { dismiss() }
                        .foregroundColor(AppTheme.neonBlue)
                }
            }
            .sheet(isPresented: $showShare) {
                ActivityView(activityItems: [summaryText])
            }
        .task { await loadScan() }
    }

    private func shopRow(_ shop: MechanicShop) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text(shop.name)
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundColor(AppTheme.textPrimary)
                    if let distance = shop.distanceText {
                        Text(distance)
                            .font(.system(size: 12))
                            .foregroundColor(AppTheme.textDim)
                    }
                }
                Spacer()
            }
            HStack(spacing: 10) {
                if let phone = shop.phone,
                   let telURL = URL(string: "tel:\(phone.filter { $0.isNumber || $0 == "+" })") {
                    Button {
                        UIApplication.shared.open(telURL)
                    } label: {
                        Label("Call", systemImage: "phone.fill")
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundColor(AppTheme.statusGood)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 8)
                            .background(AppTheme.statusGood.opacity(0.12))
                            .clipShape(RoundedRectangle(cornerRadius: 8))
                    }
                }
                Button {
                    shop.mapItem.openInMaps(launchOptions: [MKLaunchOptionsDirectionsModeKey: MKLaunchOptionsDirectionsModeDriving])
                } label: {
                    Label("Directions", systemImage: "arrow.triangle.turn.up.right.diamond.fill")
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundColor(AppTheme.neonBlue)
                        .padding(.horizontal, 12)
                        .padding(.vertical, 8)
                        .background(AppTheme.neonBlue.opacity(0.12))
                        .clipShape(RoundedRectangle(cornerRadius: 8))
                }
            }
        }
        .padding()
        .cosmicCard()
    }

    private func loadScan() async {
        isLoading = true
        if let result = try? await obdManager.fullScan() {
            scan = result
        }
        // Emissions readiness is required before any health score;
        // if it can't be read the score stays "not read yet".
        if let emissions = try? await obdManager.readEmissionsStatus() {
            incompleteMonitors = emissions.incompleteMonitors.count
        }
        await obdManager.refreshBatteryVoltage()
        loaded = true
        isLoading = false
    }
}
