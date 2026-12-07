import SwiftUI

// My cars: one simple list. Tap a car to switch to it. Saved on this phone only.

struct VehiclesView: View {
    @Environment(\.dismiss) private var dismiss
    @ObservedObject private var store = VehicleStore.shared

    @State private var nickname = ""
    @State private var vin = ""

    var body: some View {
        NavigationView {
            ZStack {
                AppTheme.backgroundDark.ignoresSafeArea()
                ScrollView {
                    VStack(alignment: .leading, spacing: 16) {
                        Text("Add each car in the family. Tap one to switch to it — its health alerts show right here.")
                            .font(.system(size: 14))
                            .foregroundColor(AppTheme.textSecondary)

                        if store.profiles.isEmpty {
                            Text("No cars added yet.")
                                .font(.system(size: 14))
                                .foregroundColor(AppTheme.textSecondary)
                        } else {
                            ForEach(store.profiles) { profile in
                                Button { store.setActive(profile) } label: {
                                    profileRow(profile)
                                }
                                .buttonStyle(.plain)
                            }
                        }

                        Divider().background(AppTheme.divider)

                        Text("Add a car")
                            .font(.system(size: 16, weight: .semibold))
                            .foregroundColor(AppTheme.textPrimary)
                        TextField("Name — e.g. Liv's Civic", text: $nickname)
                            .textFieldStyle(CosmicTextFieldStyle())
                        TextField("VIN (17 characters)", text: $vin)
                            .textInputAutocapitalization(.characters)
                            .autocorrectionDisabled()
                            .textFieldStyle(CosmicTextFieldStyle())
                        CosmicButton(title: "Add car", icon: "plus", style: .primary) {
                            store.add(nickname: nickname, vin: vin)
                            nickname = ""
                            vin = ""
                        }
                        .frame(maxWidth: .infinity)
                        .disabled(vin.trimmingCharacters(in: .whitespaces).isEmpty
                                  && nickname.trimmingCharacters(in: .whitespaces).isEmpty)
                    }
                    .padding()
                }
            }
            .navigationTitle("My cars")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button("Close") { dismiss() }.foregroundColor(AppTheme.neonBlue)
                }
            }
        }
    }

    private func profileRow(_ profile: VehicleProfile) -> some View {
        HStack(spacing: 12) {
            Image(systemName: store.activeID == profile.id ? "checkmark.circle.fill" : "car.fill")
                .foregroundColor(store.activeID == profile.id ? AppTheme.statusGood : AppTheme.neonBlue)
                .font(.system(size: 20))
            VStack(alignment: .leading, spacing: 3) {
                Text(profile.nickname)
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundColor(AppTheme.textPrimary)
                Text(profile.vin.isEmpty ? "No VIN" : profile.vin)
                    .font(.system(size: 12, design: .monospaced))
                    .foregroundColor(AppTheme.textDim)
                if let alert = profile.alertText {
                    Text(alert)
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundColor(AppTheme.statusWarning)
                } else if let score = profile.lastScore {
                    Text("Health \(score)/100 — looks OK")
                        .font(.system(size: 13))
                        .foregroundColor(AppTheme.statusGood)
                } else {
                    Text("Not checked yet — connect and scan to see its health.")
                        .font(.system(size: 13))
                        .foregroundColor(AppTheme.textDim)
                }
            }
            Spacer()
            Button(role: .destructive) { store.remove(profile) } label: {
                Image(systemName: "trash").foregroundColor(AppTheme.statusCritical).font(.system(size: 14))
            }
            .buttonStyle(.plain)
        }
        .padding()
        .cosmicCard()
    }
}
