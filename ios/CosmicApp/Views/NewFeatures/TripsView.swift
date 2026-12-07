import SwiftUI

// Trips: logged automatically while Live Data is open and streaming.
// Gas price is typed in once — blank until you set it.

struct TripsView: View {
    @Environment(\.dismiss) private var dismiss
    @ObservedObject private var trips = TripStore.shared
    @ObservedObject private var tracker = TripTracker.shared

    @State private var gasPriceText = ""

    var body: some View {
        NavigationView {
            ZStack {
                AppTheme.backgroundDark.ignoresSafeArea()
                ScrollView {
                    VStack(alignment: .leading, spacing: 16) {
                        Text("Trips are logged on their own while Live Data is open and streaming. No need to type anything in.")
                            .font(.system(size: 14))
                            .foregroundColor(AppTheme.textSecondary)

                        currentDriveCard

                        VStack(alignment: .leading, spacing: 8) {
                            Text("Gas price")
                                .font(.system(size: 13, weight: .semibold))
                                .foregroundColor(AppTheme.textDim)
                                .textCase(.uppercase)
                            HStack {
                                TextField("Dollars per gallon (optional)", text: $gasPriceText)
                                    .keyboardType(.decimalPad)
                                    .font(.system(size: 15))
                                    .foregroundColor(AppTheme.textPrimary)
                                Button("Save") {
                                    trips.gasPrice = Double(gasPriceText)
                                    gasPriceText = trips.gasPrice.map { String($0) } ?? ""
                                }
                                .font(.system(size: 14, weight: .semibold))
                                .foregroundColor(AppTheme.neonBlue)
                            }
                            .padding()
                            .background(AppTheme.surfaceVariant)
                            .clipShape(RoundedRectangle(cornerRadius: 10))
                            Text(trips.gasPrice == nil
                                 ? "No gas price set — trip costs will show as “—”."
                                 : "Using $\(String(format: "%.2f", trips.gasPrice!)) per gallon for trip costs.")
                                .font(.system(size: 12))
                                .foregroundColor(AppTheme.textDim)
                        }

                        Text("Past trips")
                            .font(.system(size: 16, weight: .semibold))
                            .foregroundColor(AppTheme.textPrimary)

                        if trips.trips.isEmpty {
                            Text("No trips yet. Open Live Data and go for a drive — the trip will show up here when the car stops.")
                                .font(.system(size: 14))
                                .foregroundColor(AppTheme.textSecondary)
                        } else {
                            ForEach(trips.trips) { trip in
                                tripRow(trip)
                            }
                        }
                    }
                    .padding()
                }
            }
            .navigationTitle("Trips & gas")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button("Close") { dismiss() }.foregroundColor(AppTheme.neonBlue)
                }
            }
        }
        .onAppear {
            gasPriceText = trips.gasPrice.map { String($0) } ?? ""
        }
    }

    private var currentDriveCard: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text("Current drive")
                .font(.system(size: 13, weight: .semibold))
                .foregroundColor(AppTheme.textDim)
                .textCase(.uppercase)
            HStack {
                Text(String(format: "%.1f mi", tracker.currentMiles))
                    .font(.system(size: 24, weight: .bold, design: .rounded))
                    .foregroundColor(AppTheme.textPrimary)
                Spacer()
                if let mpg = tracker.currentMPG {
                    Text(String(format: "%.1f MPG", mpg))
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundColor(AppTheme.neonBlue)
                } else if !tracker.hasFuelData {
                    Text("MPG not available — this car doesn't share fuel use")
                        .font(.system(size: 12))
                        .foregroundColor(AppTheme.textDim)
                        .multilineTextAlignment(.trailing)
                }
            }
            Text(tracker.isDriving ? "Driving…" : "Not driving right now")
                .font(.system(size: 12))
                .foregroundColor(AppTheme.textDim)
        }
        .padding()
        .cosmicCard(elevated: true)
    }

    private func tripRow(_ trip: TripRecord) -> some View {
        HStack {
            VStack(alignment: .leading, spacing: 3) {
                Text(trip.date, style: .date)
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundColor(AppTheme.textPrimary)
                Text(trip.date, style: .time)
                    .font(.system(size: 12))
                    .foregroundColor(AppTheme.textDim)
            }
            Spacer()
            VStack(alignment: .trailing, spacing: 3) {
                Text(String(format: "%.1f mi", trip.miles))
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundColor(AppTheme.textPrimary)
                Text(trip.mpg.map { String(format: "%.1f MPG", $0) } ?? "MPG —")
                    .font(.system(size: 12))
                    .foregroundColor(AppTheme.textSecondary)
                Text(trip.cost.map { String(format: "$%.2f", $0) } ?? "Cost —")
                    .font(.system(size: 12))
                    .foregroundColor(AppTheme.textSecondary)
            }
            Button(role: .destructive) { trips.remove(trip) } label: {
                Image(systemName: "trash").foregroundColor(AppTheme.statusCritical).font(.system(size: 13))
            }
            .buttonStyle(.plain)
        }
        .padding()
        .cosmicCard()
    }
}
