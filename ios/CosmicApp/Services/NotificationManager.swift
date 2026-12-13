import Foundation
import UserNotifications

// MARK: - Shared settings (UserDefaults)
//
// One home for the preference keys Settings toggles and the services
// read, so the strings can never drift apart. Both toggles default
// ON, matching Android: notifications post only if the toggle is on
// AND iOS permission was granted; auto-connect only ever reconnects
// to the last adapter (BLE or WiFi) that actually connected and
// answered as an ELM327 — never to one that merely appeared in a
// scan or was typed in.

/// The last adapter that connected successfully, for auto-connect
/// (Android's LastAdapter, iOS transports only: BLE and WiFi —
/// classic Bluetooth and USB don't exist for Cosmic on iPhone).
struct LastAdapter {
    enum Kind: String {
        case ble
        case wifi
    }

    let kind: Kind
    let name: String
    /// BLE peripheral identifier (kind == .ble).
    let bleUUID: UUID?
    /// WiFi endpoint (kind == .wifi).
    let wifiHost: String?
    let wifiPort: UInt16?
}

enum CosmicPreferences {
    static let notificationsEnabledKey = "notifications_enabled"
    static let autoConnectEnabledKey = "auto_connect_enabled"
    static let lastAdapterKindKey = "last_adapter_kind"
    static let lastBLEAdapterUUIDKey = "last_ble_adapter_uuid"
    static let lastBLEAdapterNameKey = "last_ble_adapter_name"
    static let lastWiFiAdapterHostKey = "last_wifi_adapter_host"
    static let lastWiFiAdapterPortKey = "last_wifi_adapter_port"
    static let lastWiFiAdapterNameKey = "last_wifi_adapter_name"

    private static func boolDefaultingTrue(_ key: String) -> Bool {
        // bool(forKey:) returns false for a missing key, which would
        // flip the default to OFF on first launch — check presence.
        guard UserDefaults.standard.object(forKey: key) != nil else { return true }
        return UserDefaults.standard.bool(forKey: key)
    }

    static var notificationsEnabled: Bool { boolDefaultingTrue(notificationsEnabledKey) }
    static var autoConnectEnabled: Bool { boolDefaultingTrue(autoConnectEnabledKey) }

    static var lastBLEAdapterUUID: UUID? {
        guard let raw = UserDefaults.standard.string(forKey: lastBLEAdapterUUIDKey) else { return nil }
        return UUID(uuidString: raw)
    }

    static var lastBLEAdapterName: String? {
        UserDefaults.standard.string(forKey: lastBLEAdapterNameKey)
    }

    static func saveLastBLEAdapter(uuid: UUID, name: String) {
        UserDefaults.standard.set(uuid.uuidString, forKey: lastBLEAdapterUUIDKey)
        UserDefaults.standard.set(name, forKey: lastBLEAdapterNameKey)
        UserDefaults.standard.set(LastAdapter.Kind.ble.rawValue, forKey: lastAdapterKindKey)
    }

    static func clearLastBLEAdapter() {
        let wasLastAdapter = lastAdapter?.kind == .ble
        UserDefaults.standard.removeObject(forKey: lastBLEAdapterUUIDKey)
        UserDefaults.standard.removeObject(forKey: lastBLEAdapterNameKey)
        if wasLastAdapter {
            UserDefaults.standard.removeObject(forKey: lastAdapterKindKey)
        }
    }

    // MARK: - Last WiFi adapter

    static var lastWiFiAdapterHost: String? {
        let host = UserDefaults.standard.string(forKey: lastWiFiAdapterHostKey)?
            .trimmingCharacters(in: .whitespacesAndNewlines)
        return (host?.isEmpty == false) ? host : nil
    }

    static var lastWiFiAdapterPort: UInt16? {
        let port = UserDefaults.standard.integer(forKey: lastWiFiAdapterPortKey)
        return (1...65535).contains(port) ? UInt16(port) : nil
    }

    static var lastWiFiAdapterName: String? {
        UserDefaults.standard.string(forKey: lastWiFiAdapterNameKey)
    }

    static func saveLastWiFiAdapter(host: String, port: UInt16, name: String) {
        UserDefaults.standard.set(host, forKey: lastWiFiAdapterHostKey)
        UserDefaults.standard.set(Int(port), forKey: lastWiFiAdapterPortKey)
        UserDefaults.standard.set(name, forKey: lastWiFiAdapterNameKey)
        UserDefaults.standard.set(LastAdapter.Kind.wifi.rawValue, forKey: lastAdapterKindKey)
    }

    // MARK: - Last adapter (either transport)

    /// Whichever adapter connected most recently. Builds before
    /// WiFi auto-connect saved only a BLE adapter with no kind —
    /// that still counts as the last adapter.
    static var lastAdapter: LastAdapter? {
        let kind = UserDefaults.standard.string(forKey: lastAdapterKindKey)
            .flatMap { LastAdapter.Kind(rawValue: $0) }
        switch kind {
        case .wifi:
            guard let host = lastWiFiAdapterHost else { return nil }
            return LastAdapter(
                kind: .wifi,
                name: lastWiFiAdapterName ?? "WiFi adapter \(host)",
                bleUUID: nil,
                wifiHost: host,
                wifiPort: lastWiFiAdapterPort ?? 35000
            )
        case .ble, .none:
            guard let uuid = lastBLEAdapterUUID else { return nil }
            return LastAdapter(
                kind: .ble,
                name: lastBLEAdapterName ?? "BLE adapter",
                bleUUID: uuid,
                wifiHost: nil,
                wifiPort: nil
            )
        }
    }

    static var lastAdapterName: String? { lastAdapter?.name }

    static func clearLastAdapter() {
        UserDefaults.standard.removeObject(forKey: lastAdapterKindKey)
        UserDefaults.standard.removeObject(forKey: lastBLEAdapterUUIDKey)
        UserDefaults.standard.removeObject(forKey: lastBLEAdapterNameKey)
        UserDefaults.standard.removeObject(forKey: lastWiFiAdapterHostKey)
        UserDefaults.standard.removeObject(forKey: lastWiFiAdapterPortKey)
        UserDefaults.standard.removeObject(forKey: lastWiFiAdapterNameKey)
    }
}

// MARK: - Local notifications
//
// iOS port of Android's CosmicNotifications: local alerts for a
// finished scan, a key-programming result, and a lost/restored car
// connection. No push, no server — UNUserNotificationCenter posts
// them on this phone with the default sound.
//
// Honest iOS limits (also stated in Settings): there is no
// persistent foreground-service notification on iOS like Android's,
// so nothing keeps Cosmic visibly "connected" in the background.
// Background Bluetooth relies on the bluetooth-central background
// mode in Info.plist, and iOS can still suspend or kill the app —
// a background connection is best-effort, never guaranteed.
//
// Permission is requested ONLY from the Settings toggle, never at
// launch or mid-scan. Every post is fail-silent: toggle off or
// permission not granted means nothing is posted and nothing throws.

@MainActor
final class NotificationManager: ObservableObject {
    static let shared = NotificationManager()

    @Published private(set) var authorizationStatus: UNAuthorizationStatus = .notDetermined

    private init() {}

    /// Refresh the published permission state (Settings onAppear).
    /// Reading settings never prompts.
    func refreshAuthorizationStatus() async {
        let settings = await UNUserNotificationCenter.current().notificationSettings()
        authorizationStatus = settings.authorizationStatus
    }

    /// Ask iOS for permission. Call ONLY from the Settings toggle.
    /// Returns true when alerts may be posted afterwards.
    @discardableResult
    func requestPermissionFromSettings() async -> Bool {
        do {
            let granted = try await UNUserNotificationCenter.current()
                .requestAuthorization(options: [.alert, .sound, .badge])
            await refreshAuthorizationStatus()
            return granted
        } catch {
            await refreshAuthorizationStatus()
            return false
        }
    }

    // MARK: - Events (mirrors Android titles/bodies)

    func scanComplete(codeCount: Int) {
        let body: String
        switch codeCount {
        case ...0: body = "No fault codes found."
        case 1: body = "1 fault code found. Tap to see it."
        default: body = "\(codeCount) fault codes found. Tap to see them."
        }
        post(identifier: "cosmic.scanComplete", title: "Scan complete", body: body)
    }

    /// Ready for the key-programming flow when it lands on iOS;
    /// there is no enrollment call site in the app yet.
    func keyProgrammingResult(success: Bool, message: String) {
        post(
            identifier: "cosmic.keyResult",
            title: success ? "Key programmed" : "Key programming failed",
            body: message
        )
    }

    func connectionLost() {
        post(
            identifier: "cosmic.connectionLost",
            title: "Connection to your car lost",
            body: "Cosmic disconnected from the adapter. Tap to reconnect."
        )
    }

    func connectionRestored(adapterName: String?) {
        let body = adapterName.map { "Connected to \($0)." } ?? "Connected to your adapter."
        post(identifier: "cosmic.connectionRestored", title: "Connected to your car", body: body)
    }

    // MARK: - Posting

    private func post(identifier: String, title: String, body: String) {
        guard CosmicPreferences.notificationsEnabled else { return }
        Task {
            // Check permission at post time: it can be revoked in
            // iOS Settings between any earlier check and now.
            let settings = await UNUserNotificationCenter.current().notificationSettings()
            authorizationStatus = settings.authorizationStatus
            guard settings.authorizationStatus == .authorized
                    || settings.authorizationStatus == .provisional else { return }

            let content = UNMutableNotificationContent()
            content.title = title
            content.body = body
            content.sound = .default

            // Fixed identifier per event type: a newer alert of the
            // same kind replaces the older one instead of stacking.
            // No trigger = deliver immediately. While Cosmic is in
            // the foreground iOS suppresses the banner (no delegate
            // override), so these surface when the user has looked
            // away — which is when they matter.
            let request = UNNotificationRequest(identifier: identifier, content: content, trigger: nil)
            try? await UNUserNotificationCenter.current().add(request)
        }
    }
}
