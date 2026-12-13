import Foundation
import UIKit

// MARK: - Local-only storage for the new simple features.
//
// Everything here lives on this phone only (UserDefaults + the app's
// Documents folder). Nothing is sent anywhere.

// MARK: - Family / fleet: multiple vehicle profiles

struct VehicleProfile: Codable, Identifiable, Equatable {
    var id: UUID = UUID()
    var nickname: String
    var vin: String
    var lastScore: Int?
    var lastDTCs: Int?
    var lastBatteryLow: Bool = false
    var lastReadinessIncomplete: Bool = false
    var lastChecked: Date?

    /// One plain line, or nil when there is nothing to warn about.
    var alertText: String? {
        var parts: [String] = []
        if let count = lastDTCs, count > 0 {
            parts.append("\(count) fault code\(count == 1 ? "" : "s")")
        }
        if lastBatteryLow { parts.append("battery low") }
        if lastReadinessIncomplete { parts.append("emissions checks not finished") }
        guard !parts.isEmpty else { return nil }
        return parts.joined(separator: " · ")
    }
}

@MainActor
final class VehicleStore: ObservableObject {
    static let shared = VehicleStore()

    @Published private(set) var profiles: [VehicleProfile] = []
    @Published var activeID: UUID?

    private let profilesKey = "cosmic.vehicleProfiles.v1"
    private let activeKey = "cosmic.activeVehicle.v1"

    var activeProfile: VehicleProfile? {
        profiles.first { $0.id == activeID } ?? profiles.first
    }

    private init() {
        if let data = UserDefaults.standard.data(forKey: profilesKey),
           let saved = try? JSONDecoder().decode([VehicleProfile].self, from: data) {
            profiles = saved
        }
        if let idString = UserDefaults.standard.string(forKey: activeKey) {
            activeID = UUID(uuidString: idString)
        }
    }

    private func save() {
        if let data = try? JSONEncoder().encode(profiles) {
            UserDefaults.standard.set(data, forKey: profilesKey)
        }
        UserDefaults.standard.set(activeID?.uuidString, forKey: activeKey)
    }

    func add(nickname: String, vin: String) {
        let cleanVIN = vin.trimmingCharacters(in: .whitespacesAndNewlines).uppercased()
        let name = nickname.trimmingCharacters(in: .whitespacesAndNewlines)
        profiles.append(VehicleProfile(
            nickname: name.isEmpty ? (cleanVIN.isEmpty ? "My car" : cleanVIN) : name,
            vin: cleanVIN
        ))
        if activeID == nil { activeID = profiles.last?.id }
        save()
    }

    func remove(_ profile: VehicleProfile) {
        profiles.removeAll { $0.id == profile.id }
        if activeID == profile.id { activeID = profiles.first?.id }
        save()
    }

    func setActive(_ profile: VehicleProfile) {
        activeID = profile.id
        save()
    }

    /// Called after a scan so each car keeps its own last-known health.
    func updateHealth(vin: String, score: Int, dtcCount: Int, batteryLow: Bool, readinessIncomplete: Bool) {
        guard !vin.isEmpty else { return }
        guard let index = profiles.firstIndex(where: { $0.vin == vin }) else { return }
        profiles[index].lastScore = score
        profiles[index].lastDTCs = dtcCount
        profiles[index].lastBatteryLow = batteryLow
        profiles[index].lastReadinessIncomplete = readinessIncomplete
        profiles[index].lastChecked = Date()
        save()
    }
}

// MARK: - Key vault: photos of keys, saved on this phone only
//
// The cut code is only ever what the user typed. We never invent one.
//
// Encrypted at rest (iOS equivalent of Android VaultCrypto):
// entries (incl. cut codes) are AES-256-GCM ciphertext with the
// key in the Keychain (see KeyVaultCrypto); photos are encrypted
// files with complete Data Protection. A legacy plaintext store
// (cosmic.keyVault.v1) and legacy plaintext photos are migrated
// to encrypted form on first read, then the plaintext is removed.
// If ciphertext can't be decrypted (Keychain key gone), entries
// read as empty and the ciphertext is left untouched — never
// overwritten with plaintext or an empty list.

struct KeyVaultEntry: Codable, Identifiable, Equatable {
    var id: UUID = UUID()
    var label: String
    var vin: String
    var cutCode: String = ""
    var photoFileName: String?
    var created: Date = Date()

    var hasCutCode: Bool { !cutCode.trimmingCharacters(in: .whitespaces).isEmpty }
}

@MainActor
final class KeyVaultStore: ObservableObject {
    static let shared = KeyVaultStore()

    @Published private(set) var entries: [KeyVaultEntry] = []
    /// Set when a save could not be encrypted/written. Plaintext
    /// is never written as a fallback.
    @Published private(set) var lastError: String?

    private let legacyKey = "cosmic.keyVault.v1"
    private let encryptedKey = "cosmic.keyVault.v2.encrypted"
    /// True when existing ciphertext was unreadable at load; saves
    /// are refused so the ciphertext is not destroyed.
    private var ciphertextUnreadable = false

    private var photosDir: URL {
        let dir = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
            .appendingPathComponent("KeyVault", isDirectory: true)
        try? FileManager.default.createDirectory(
            at: dir, withIntermediateDirectories: true,
            attributes: [.protectionKey: FileProtectionType.complete])
        return dir
    }

    private init() {
        if let ciphertext = UserDefaults.standard.data(forKey: encryptedKey) {
            if let plain = KeyVaultCrypto.decrypt(ciphertext),
               let saved = try? JSONDecoder().decode([KeyVaultEntry].self, from: plain) {
                entries = saved
            } else {
                ciphertextUnreadable = true
                lastError = "Your saved keys couldn't be unlocked on this phone, so they aren't shown. Nothing was deleted."
            }
        } else if let legacy = UserDefaults.standard.data(forKey: legacyKey),
                  let saved = try? JSONDecoder().decode([KeyVaultEntry].self, from: legacy) {
            // Legacy plaintext: migrate to encrypted form, then
            // remove the plaintext copy.
            entries = saved
            if save() {
                UserDefaults.standard.removeObject(forKey: legacyKey)
            }
        }
        // Migrate any legacy plaintext photos in place.
        for entry in entries {
            if let url = photoURL(for: entry) {
                _ = KeyVaultCrypto.readFileDecrypted(url)
            }
        }
    }

    @discardableResult
    private func save() -> Bool {
        guard !ciphertextUnreadable else {
            lastError = "Saved keys can't be changed until the existing vault can be unlocked."
            return false
        }
        do {
            let plain = try JSONEncoder().encode(entries)
            let ciphertext = try KeyVaultCrypto.encrypt(plain)
            UserDefaults.standard.set(ciphertext, forKey: encryptedKey)
            lastError = nil
            return true
        } catch {
            lastError = "Couldn't encrypt and save your keys, so nothing was written."
            return false
        }
    }

    func photoURL(for entry: KeyVaultEntry) -> URL? {
        guard let name = entry.photoFileName else { return nil }
        return photosDir.appendingPathComponent(name)
    }

    func photoImage(for entry: KeyVaultEntry) -> UIImage? {
        guard let url = photoURL(for: entry),
              let data = KeyVaultCrypto.readFileDecrypted(url) else { return nil }
        return UIImage(data: data)
    }

    func add(label: String, vin: String, cutCode: String, photoData: Data?) {
        var entry = KeyVaultEntry(
            label: label.trimmingCharacters(in: .whitespacesAndNewlines),
            vin: vin.trimmingCharacters(in: .whitespacesAndNewlines).uppercased(),
            cutCode: cutCode.trimmingCharacters(in: .whitespacesAndNewlines)
        )
        if entry.label.isEmpty { entry.label = "My key" }
        if let data = photoData, let image = UIImage(data: data),
           let jpeg = image.jpegData(compressionQuality: 0.8) {
            let name = "\(entry.id.uuidString).jpg"
            do {
                try KeyVaultCrypto.writeEncrypted(jpeg, to: photosDir.appendingPathComponent(name))
                entry.photoFileName = name
            } catch {
                lastError = "Couldn't encrypt the key photo, so it wasn't saved."
            }
        }
        entries.append(entry)
        if !save() {
            // Keep the in-memory entry visible but say plainly it
            // was not persisted; never fall back to plaintext.
            if lastError == nil {
                lastError = "This key is shown for now but couldn't be saved encrypted."
            }
        }
    }

    func remove(_ entry: KeyVaultEntry) {
        if let url = photoURL(for: entry) { try? FileManager.default.removeItem(at: url) }
        entries.removeAll { $0.id == entry.id }
        save()
    }
}

// MARK: - Trip / gas tracker
//
// Trips are logged automatically from live data while Live Data is open
// and streaming. Gas price is typed in once by the user — blank by
// default, never invented.

struct TripRecord: Codable, Identifiable {
    var id: UUID = UUID()
    var date: Date
    var miles: Double
    var gallonsUsed: Double?
    var mpg: Double?
    var cost: Double?
}

@MainActor
final class TripStore: ObservableObject {
    static let shared = TripStore()

    @Published private(set) var trips: [TripRecord] = []

    /// Dollars per gallon, typed in by the user. Nil = not set.
    @Published var gasPrice: Double? {
        didSet {
            if let price = gasPrice {
                UserDefaults.standard.set(price, forKey: "cosmic.gasPrice.v1")
            } else {
                UserDefaults.standard.removeObject(forKey: "cosmic.gasPrice.v1")
            }
        }
    }

    private let key = "cosmic.trips.v1"

    private init() {
        if let data = UserDefaults.standard.data(forKey: key),
           let saved = try? JSONDecoder().decode([TripRecord].self, from: data) {
            trips = saved.sorted { $0.date > $1.date }
        }
        if UserDefaults.standard.object(forKey: "cosmic.gasPrice.v1") != nil {
            gasPrice = UserDefaults.standard.double(forKey: "cosmic.gasPrice.v1")
        }
    }

    private func save() {
        if let data = try? JSONEncoder().encode(trips) {
            UserDefaults.standard.set(data, forKey: key)
        }
    }

    func addTrip(miles: Double, gallonsUsed: Double?, mpg: Double?) {
        var cost: Double?
        if let gallons = gallonsUsed, let price = gasPrice {
            cost = gallons * price
        }
        trips.insert(TripRecord(date: Date(), miles: miles, gallonsUsed: gallonsUsed, mpg: mpg, cost: cost), at: 0)
        save()
    }

    func remove(_ trip: TripRecord) {
        trips.removeAll { $0.id == trip.id }
        save()
    }
}

// MARK: - Automatic trip logging from live PIDs
//
// Watches speed (for miles) and fuel use (fuel-rate PID first, otherwise
// the air-flow sensor as a rough estimate). A trip starts when the car
// moves and ends after 2 minutes stopped. If the car doesn't share fuel
// data, miles are still logged and MPG simply says "not available".

@MainActor
final class TripTracker: ObservableObject {
    static let shared = TripTracker()

    @Published private(set) var currentMiles: Double = 0
    @Published private(set) var currentMPG: Double?
    @Published private(set) var isDriving: Bool = false
    @Published private(set) var hasSpeedData: Bool = false
    @Published private(set) var hasFuelData: Bool = false

    private var lastUpdate: Date?
    private var stoppedSince: Date?
    private var gallonsUsed: Double = 0

    private init() {}

    func update(parameters: [LiveDataParameter]) {
        let now = Date()
        defer { lastUpdate = now }

        guard let speedParam = parameters.first(where: { $0.pid == .vehicleSpeed }) else { return }
        hasSpeedData = true
        let speedKmh = speedParam.value

        // First sample: just start the clock.
        guard let previous = lastUpdate else { return }
        let dt = now.timeIntervalSince(previous)
        guard dt > 0, dt < 10 else { return } // gap too big — don't guess

        // Miles from speed.
        currentMiles += (speedKmh * dt / 3600.0) * 0.621371

        // Fuel used, only from PIDs the car actually shares.
        if let fuelRate = parameters.first(where: { $0.pid == .fuelRate }) {
            hasFuelData = true
            gallonsUsed += (fuelRate.value * dt / 3600.0) * 0.264172 // L -> gal
        } else if let maf = parameters.first(where: { $0.pid == .mafRate }) {
            hasFuelData = true
            // Rough estimate only: fuel = air / 14.7, petrol ~720 g/L.
            let fuelGrams = (maf.value / 14.7) * dt
            gallonsUsed += (fuelGrams / 720.0) * 0.264172
        }

        if gallonsUsed > 0.02, currentMiles > 0.1 {
            currentMPG = currentMiles / gallonsUsed
        }

        if speedKmh > 5 {
            isDriving = true
            stoppedSince = nil
        } else if isDriving {
            if stoppedSince == nil { stoppedSince = now }
            if let stopped = stoppedSince, now.timeIntervalSince(stopped) > 120 {
                finishTrip()
            }
        }
    }

    /// Save the current drive as a trip (only if it went anywhere).
    func finishTrip() {
        if currentMiles >= 0.5 {
            TripStore.shared.addTrip(
                miles: currentMiles,
                gallonsUsed: hasFuelData && gallonsUsed > 0 ? gallonsUsed : nil,
                mpg: currentMPG
            )
        }
        currentMiles = 0
        gallonsUsed = 0
        currentMPG = nil
        isDriving = false
        stoppedSince = nil
    }
}

// MARK: - Saved scan reports (garage drawer)
//
// Ported from Android LocalStore SavedReport: a real scan snapshot,
// newest first, capped at 50. Saved only when the fault codes were
// actually read — an unread scan is never stored as "no codes" —
// and deduped against the latest report: same VIN + same codes
// within 6 hours is not saved again.

struct SavedReport: Codable, Identifiable, Equatable {
    var id: String
    var createdAt: Date
    var vin: String = ""
    var vehicleLabel: String = ""
    /// Fault codes found; empty only when codes were actually read.
    var codes: [String] = []
    var codesRead: Bool = true
    var summary: String = ""
}

@MainActor
final class SavedReportStore: ObservableObject {
    static let shared = SavedReportStore()
    static let maxReports = 50
    static let dedupeWindow: TimeInterval = 6 * 60 * 60

    @Published private(set) var reports: [SavedReport] = []

    private let key = "cosmic.savedReports.v1"

    private init() {
        if let data = UserDefaults.standard.data(forKey: key),
           let saved = try? JSONDecoder().decode([SavedReport].self, from: data) {
            reports = Array(saved.prefix(Self.maxReports))
        }
    }

    private func save() {
        if let data = try? JSONEncoder().encode(reports) {
            UserDefaults.standard.set(data, forKey: key)
        }
    }

    func addReport(_ report: SavedReport) {
        reports = Array(([report] + reports).prefix(Self.maxReports))
        save()
    }

    func remove(_ report: SavedReport) {
        reports.removeAll { $0.id == report.id }
        save()
    }

    /// Save a diagnostics/dashboard scan snapshot, Android rules:
    /// only when stored+pending codes were read; skip when the
    /// latest report is the same VIN + same codes within 6 hours.
    /// Returns true when a report was actually saved.
    @discardableResult
    func saveScanReport(
        scan: ScanResult,
        vin: String,
        vehicleLabel: String,
        now: Date = Date()
    ) -> Bool {
        guard scan.dtcsRead else { return false }
        var seen = Set<String>()
        let codes = scan.allDTCs.map(\.code).filter { seen.insert($0).inserted }
        if let latest = reports.first,
           latest.vin == vin,
           latest.codes == codes,
           now.timeIntervalSince(latest.createdAt) < Self.dedupeWindow {
            return false
        }
        addReport(SavedReport(
            id: String(Int(now.timeIntervalSince1970 * 1000)),
            createdAt: now,
            vin: vin,
            vehicleLabel: vehicleLabel.isEmpty ? "Vehicle" : vehicleLabel,
            codes: codes,
            codesRead: true,
            summary: codes.isEmpty ? "No fault codes found"
                : codes.joined(separator: ", ")
        ))
        return true
    }
}
