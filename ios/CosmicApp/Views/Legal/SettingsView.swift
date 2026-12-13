import SwiftUI
import UIKit
import UserNotifications

// MARK: - Settings.
//
// One screen: appearance (dark / light), notifications and
// auto-connect toggles, last-crash record, the Legal page and
// basic app info. Reached from the avatar on the home feed and
// from the gear button on the Security screen.
//
// Notification permission is requested ONLY here, when the user
// turns the toggle on — never at launch. Both toggles default ON
// and persist in UserDefaults (see CosmicPreferences).

struct SettingsView: View {
    @Environment(\.dismiss) private var dismiss
    @EnvironmentObject private var theme: ThemeManager
    @ObservedObject private var notifications = NotificationManager.shared

    @AppStorage(CosmicPreferences.notificationsEnabledKey)
    private var notificationsEnabled = true
    @AppStorage(CosmicPreferences.autoConnectEnabledKey)
    private var autoConnectEnabled = true

    @State private var lastCrash: String? = nil
    @State private var crashCopied = false
    @State private var lastAdapterName: String? = nil

    var body: some View {
            ZStack {
                AppTheme.background.ignoresSafeArea()

                ScrollView {
                    LazyVStack(spacing: 16) {
                        appearanceCard
                        notificationsCard
                        autoConnectCard
                        lastCrashCard
                        legalCard
                        aboutCard
                    }
                    .padding(.vertical)
                }
            }
            .navigationTitle("Settings")
            .navigationBarTitleDisplayMode(.large)
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button("Done") { dismiss() }
                        .foregroundColor(AppTheme.neonBlue)
                }
            }
            .onAppear {
                lastCrash = CrashCapture.lastCrash()
                lastAdapterName = CosmicPreferences.lastAdapterName
                Task { await notifications.refreshAuthorizationStatus() }
            }
    }

    // MARK: - Appearance

    private var appearanceCard: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Appearance")
                .font(.system(size: 15, weight: .semibold))
                .foregroundColor(AppTheme.textPrimary)
            Picker("Appearance", selection: $theme.appearance) {
                Text("Dark").tag(CosmicAppearance.dark)
                Text("Light").tag(CosmicAppearance.light)
            }
            .pickerStyle(.segmented)
            Text("Dark is the default. Light is a soft off-white, made to read like an Apple settings page.")
                .font(.system(size: 12))
                .foregroundColor(AppTheme.textSecondary)
        }
        .padding()
        .cosmicCard()
        .padding(.horizontal)
    }

    // MARK: - Notifications

    private var notificationsCard: some View {
        VStack(alignment: .leading, spacing: 8) {
            Toggle(isOn: notificationsToggle) {
                Text("Notifications")
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundColor(AppTheme.textPrimary)
            }
            .tint(AppTheme.neonBlue)

            Text("Local alerts on this phone when a scan finishes, a key result comes in, or the connection to your car is lost. No push, no server — nothing leaves the phone.")
                .font(.system(size: 12))
                .foregroundColor(AppTheme.textSecondary)

            Text(notificationStatusText)
                .font(.system(size: 12))
                .foregroundColor(AppTheme.textDim)

            if notificationsEnabled && notifications.authorizationStatus == .denied {
                Button("Open iOS Settings") {
                    if let url = URL(string: UIApplication.openSettingsURLString) {
                        UIApplication.shared.open(url)
                    }
                }
                .font(.system(size: 13, weight: .semibold))
                .foregroundColor(AppTheme.neonBlue)
            }

            // Honest iOS limits, stated where the toggle lives.
            Text("iPhone limit: iOS has no persistent \"connected\" notification like Android, so Cosmic can't show a permanent background-connection alert. Background Bluetooth works only while iOS lets the app run — if iOS suspends Cosmic, the connection can drop and you'll get the \"connection lost\" alert instead.")
                .font(.system(size: 12))
                .foregroundColor(AppTheme.textDim)
        }
        .padding()
        .cosmicCard()
        .padding(.horizontal)
    }

    /// Turning the toggle ON is the one place permission is asked.
    /// Turning it off just stops Cosmic posting; iOS permission is
    /// left as-is for the user to manage in iOS Settings.
    private var notificationsToggle: Binding<Bool> {
        Binding(
            get: { notificationsEnabled },
            set: { newValue in
                notificationsEnabled = newValue
                if newValue {
                    Task { await notifications.requestPermissionFromSettings() }
                }
            }
        )
    }

    private var notificationStatusText: String {
        if !notificationsEnabled {
            return "Off in Cosmic. No alerts will be posted."
        }
        switch notifications.authorizationStatus {
        case .authorized, .provisional:
            return "On. Alerts appear when you're not looking at Cosmic."
        case .denied:
            return "On in Cosmic, but iOS permission is denied — alerts can't appear until you allow them in iOS Settings."
        case .notDetermined:
            return "iOS hasn't been asked yet. Turn this off and back on to allow alerts."
        case .ephemeral:
            return "On for this session only (App Clip)."
        @unknown default:
            return "Permission state unknown."
        }
    }

    // MARK: - Auto-connect

    private var autoConnectCard: some View {
        VStack(alignment: .leading, spacing: 8) {
            Toggle(isOn: $autoConnectEnabled) {
                Text("Auto-connect to last adapter")
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundColor(AppTheme.textPrimary)
            }
            .tint(AppTheme.neonBlue)

            Text("When Cosmic opens, it tries to reconnect to the last adapter that worked — Bluetooth LE, or WiFi if your iPhone is already on the adapter's WiFi network. Demo mode is never auto-connected, and tapping Disconnect stops auto-connect until you connect again yourself.")
                .font(.system(size: 12))
                .foregroundColor(AppTheme.textSecondary)

            if let lastAdapterName {
                HStack {
                    Text("Last adapter: \(lastAdapterName)")
                        .font(.system(size: 12))
                        .foregroundColor(AppTheme.textDim)
                    Spacer()
                    Button("Forget") {
                        CosmicPreferences.clearLastAdapter()
                        self.lastAdapterName = nil
                    }
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundColor(AppTheme.neonBlue)
                }
            } else {
                Text("No adapter saved yet — connect to one and it will be remembered here.")
                    .font(.system(size: 12))
                    .foregroundColor(AppTheme.textDim)
            }
        }
        .padding()
        .cosmicCard()
        .padding(.horizontal)
    }

    // MARK: - Last crash

    private var lastCrashCard: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Last crash")
                .font(.system(size: 15, weight: .semibold))
                .foregroundColor(AppTheme.textPrimary)

            if let lastCrash {
                Text(lastCrash)
                    .font(.system(size: 11, design: .monospaced))
                    .foregroundColor(AppTheme.textSecondary)
                    .textSelection(.enabled)
                    .lineLimit(12)
                HStack(spacing: 16) {
                    Button(crashCopied ? "Copied" : "Copy") {
                        UIPasteboard.general.string = lastCrash
                        crashCopied = true
                    }
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundColor(AppTheme.neonBlue)
                    Button("Clear") {
                        CrashCapture.clear()
                        self.lastCrash = nil
                        crashCopied = false
                    }
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundColor(AppTheme.statusCritical)
                }
            } else {
                Text("No crash recorded. Cosmic records the last uncaught error on this phone only — no VIN or personal data, and nothing is sent anywhere. Some crashes (iOS killing the app) can't be recorded.")
                    .font(.system(size: 12))
                    .foregroundColor(AppTheme.textSecondary)
            }
        }
        .padding()
        .cosmicCard()
        .padding(.horizontal)
    }

    // MARK: - Legal & about

    private var legalCard: some View {
        NavigationLink(destination: LegalView()) {
            HStack(spacing: 12) {
                Image(systemName: "doc.text.fill")
                    .foregroundColor(AppTheme.neonBlue)
                    .font(.system(size: 18))
                    .frame(width: 28)
                VStack(alignment: .leading, spacing: 2) {
                    Text("Legal")
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundColor(AppTheme.textPrimary)
                    Text("Terms of Use, Privacy Policy and Liability Disclaimer")
                        .font(.system(size: 12))
                        .foregroundColor(AppTheme.textSecondary)
                }
                Spacer()
                Image(systemName: "chevron.right")
                    .foregroundColor(AppTheme.textDim)
                    .font(.system(size: 13, weight: .semibold))
            }
            .padding()
            .cosmicCard()
        }
        .buttonStyle(.plain)
        .padding(.horizontal)
    }

    private var aboutCard: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text("Cosmic — car diagnostics & key help")
                .font(.system(size: 13, weight: .semibold))
                .foregroundColor(AppTheme.textPrimary)
            Text("Version 1.0.0. Your VIN, scans, key photos and trips stay on this phone unless you share a report.")
                .font(.system(size: 12))
                .foregroundColor(AppTheme.textSecondary)
        }
        .padding()
        .cosmicCard()
        .padding(.horizontal)
    }
}
