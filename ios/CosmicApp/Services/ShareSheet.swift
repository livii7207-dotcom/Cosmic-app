import SwiftUI
import UIKit
import MapKit
import CoreLocation

// MARK: - Share sheet (UIActivityViewController), text only

struct ActivityView: UIViewControllerRepresentable {
    var activityItems: [Any]

    func makeUIViewController(context: Context) -> UIActivityViewController {
        let controller = UIActivityViewController(activityItems: activityItems, applicationActivities: nil)
        // iPad needs a popover anchor or the share sheet crashes.
        if let window = UIApplication.shared.connectedScenes
            .compactMap({ ($0 as? UIWindowScene)?.keyWindow }).first {
            controller.popoverPresentationController?.sourceView = window.rootViewController?.view
            controller.popoverPresentationController?.sourceRect = CGRect(
                x: window.bounds.midX, y: window.bounds.midY, width: 0, height: 0)
            controller.popoverPresentationController?.permittedArrowDirections = []
        }
        return controller
    }

    func updateUIViewController(_ uiViewController: UIActivityViewController, context: Context) {}
}

// MARK: - Plain-text reports (only what the car actually shared)

enum VehicleReport {
    static let coverageNote = "Diagnostics work on any 1996+ car. Key programming works on most older cars (pre-2018 GM, Ford, Stellantis, Toyota, VW, BMW). 2020+ or unvalidated cars: check by VIN — they may need a locksmith or dealer."

    static func prePurchaseText(
        vin: String,
        vehicleName: String,
        scan: ScanResult,
        emissions: EmissionsStatus?,
        batteryVoltage: Double,
        score: HealthScore,
        vinVerified: Bool = false,
        connectedVIN: String? = nil
    ) -> String {
        var lines: [String] = []
        lines.append("USED-CAR CHECK — Cosmic")
        lines.append("Car: \(vehicleName)")
        if vin.isEmpty {
            lines.append("VIN: Not given")
        } else if vinVerified {
            lines.append("VIN: \(vin) (matches the car that was scanned)")
        } else {
            // A typed VIN the car did not confirm is labelled as typed,
            // never as verified.
            lines.append("VIN: \(vin) (typed by hand — not checked against the car that was scanned)")
            if let connected = connectedVIN, !connected.isEmpty, connected != vin {
                lines.append("The car that was scanned reports VIN \(connected) — these don't match, so check the VIN before sharing this report.")
            }
        }
        lines.append("Checked: \(DateFormatter.localizedString(from: Date(), dateStyle: .medium, timeStyle: .short))")
        lines.append("")
        lines.append(score.scoreValue.map { "Health score: \($0)/100 — \(score.verdict)" }
            ?? "Health score: not read yet — \(score.verdict)")
        lines.append("")
        lines.append("Fault codes: \(scan.dtcReadFailed ? "couldn't read — try the check again" : (scan.totalDTCs == 0 ? "None found" : "\(scan.totalDTCs)"))")
        for dtc in scan.allDTCs {
            let info = DTCInfo.info(for: dtc)
            lines.append("- \(dtc.code): \(info.plainEnglish) (\(info.urgency). \(info.costRange))")
        }
        lines.append("Check-engine light: \(scan.milUnknown ? "couldn't read" : (scan.milOn ? "ON" : "Off"))")
        lines.append(batteryVoltage > 0
            ? String(format: "Battery: %.1fV", batteryVoltage)
            : "Battery: not read")
        if let emissions {
            let incomplete = emissions.incompleteMonitors.map(\.name)
            lines.append("Emissions checks: \(emissions.completedMonitors)/\(emissions.totalMonitors) finished")
            if !incomplete.isEmpty {
                lines.append("Not finished yet: \(incomplete.joined(separator: ", "))")
            }
        } else {
            lines.append("Emissions checks: not read")
        }
        lines.append("")
        let redFlags = redFlags(scan: scan, batteryVoltage: batteryVoltage, emissions: emissions)
        if redFlags.isEmpty {
            lines.append("Red flags: none found in this scan.")
        } else {
            lines.append("Red flags:")
            for flag in redFlags { lines.append("- \(flag)") }
        }
        lines.append("")
        lines.append("This report only uses what the car shared during the scan. \(coverageNote)")
        return lines.joined(separator: "\n")
    }

    static func mechanicText(
        vehicleName: String,
        vin: String,
        scan: ScanResult,
        batteryVoltage: Double,
        score: HealthScore
    ) -> String {
        var lines: [String] = []
        lines.append("Hi — could I get a quote for my car?")
        lines.append("Car: \(vehicleName)")
        if !vin.isEmpty { lines.append("VIN: \(vin)") }
        lines.append(score.scoreValue.map { "Health score: \($0)/100 — \(score.verdict)" }
            ?? "Health score: not read yet — \(score.verdict)")
        lines.append("")
        if scan.allDTCs.isEmpty {
            lines.append(scan.dtcReadFailed
                ? "The fault codes couldn't be read — try the check again."
                : "No fault codes found in the scan.")
        } else {
            lines.append("Fault codes from the scan:")
            for dtc in scan.allDTCs {
                let info = DTCInfo.info(for: dtc)
                lines.append("- \(dtc.code): \(info.plainEnglish) \(info.urgency)")
            }
        }
        lines.append("Check-engine light: \(scan.milUnknown ? "couldn't read" : (scan.milOn ? "ON" : "Off"))")
        lines.append(batteryVoltage > 0
            ? String(format: "Battery: %.1fV", batteryVoltage)
            : "Battery: not read")
        lines.append("")
        lines.append("Please let me know the cost and when you could look at it. Thanks!")
        return lines.joined(separator: "\n")
    }

    static func redFlags(scan: ScanResult, batteryVoltage: Double, emissions: EmissionsStatus?) -> [String] {
        var flags: [String] = []
        if scan.dtcReadFailed { flags.append("The fault codes couldn't be read — try the check again.") }
        if scan.milUnknown { flags.append("The check-engine light couldn't be read.") }
        if scan.milOn { flags.append("Check-engine light is on.") }
        if batteryVoltage > 0, batteryVoltage < 11.8 { flags.append("Battery voltage is low.") }
        if let emissions, !emissions.incompleteMonitors.isEmpty {
            flags.append("Emissions checks not finished — it may not pass inspection yet.")
        }
        return flags
    }
}

// MARK: - Nearby repair shops (real place data only)
//
// Uses the phone's location + MapKit search for "auto repair". If there is
// no location or no results, the UI offers Apple Maps instead — we never
// invent a shop listing.

struct MechanicShop: Identifiable {
    let id = UUID()
    var name: String
    var distanceMiles: Double?
    var phone: String?
    var mapItem: MKMapItem

    var distanceText: String? {
        guard let miles = distanceMiles else { return nil }
        return String(format: "%.1f mi away", miles)
    }
}

@MainActor
final class ShopFinder: NSObject, ObservableObject, CLLocationManagerDelegate {
    @Published private(set) var shops: [MechanicShop] = []
    @Published private(set) var isSearching = false
    @Published private(set) var message: String?

    static let appleMapsSearchURL = URL(string: "https://maps.apple.com/?q=auto+repair+near+me")!

    private let locationManager = CLLocationManager()
    private var userLocation: CLLocation?

    override init() {
        super.init()
        locationManager.delegate = self
    }

    func search() {
        shops = []
        message = nil
        let status = locationManager.authorizationStatus
        if status == .denied || status == .restricted {
            message = "Location is off for Cosmic. Turn it on in Settings, or use the Apple Maps button below."
            return
        }
        isSearching = true
        locationManager.requestWhenInUseAuthorization()
        locationManager.requestLocation()
    }

    func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        guard let location = locations.last else {
            isSearching = false
            message = "Couldn't get your location. Try the Apple Maps button below."
            return
        }
        userLocation = location
        let request = MKLocalSearch.Request()
        request.naturalLanguageQuery = "auto repair"
        request.region = MKCoordinateRegion(
            center: location.coordinate,
            latitudinalMeters: 15000,
            longitudinalMeters: 15000
        )
        MKLocalSearch(request: request).start { [weak self] response, error in
            Task { @MainActor in
                guard let self else { return }
                self.isSearching = false
                guard let items = response?.mapItems, !items.isEmpty else {
                    self.message = "No repair shops found nearby. Try the Apple Maps button below."
                    return
                }
                self.shops = items.prefix(10).map { item in
                    let distance = item.placemark.location.map {
                        location.distance(from: $0) * 0.000621371
                    }
                    return MechanicShop(
                        name: item.name ?? "Auto repair shop",
                        distanceMiles: distance,
                        phone: item.phoneNumber,
                        mapItem: item
                    )
                }
            }
        }
    }

    func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        isSearching = false
        message = "Couldn't get your location. Try the Apple Maps button below."
    }

    func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        // The search continues once the user answers the permission prompt.
        if manager.authorizationStatus == .authorizedWhenInUse || manager.authorizationStatus == .authorizedAlways {
            if isSearching { manager.requestLocation() }
        }
    }
}
