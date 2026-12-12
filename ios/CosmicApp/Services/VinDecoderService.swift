import Foundation

// VinDecoderService: turns a 17-character VIN into real vehicle
// details using NHTSA's free vPIC API (no key, no account):
//   GET https://vpic.nhtsa.dot.gov/api/vehicles/DecodeVinValues/{vin}?format=json
//
// vPIC is US-market data and works best for 1981+ vehicles; older
// cars and some imports decode partially or not at all. That is
// fine — every field here is best-effort, blanks stay blank, and
// nothing is invented.
//
// Offline / failure behavior: the raw JSON response is cached per
// VIN in UserDefaults, so a car decoded once keeps its details with
// no signal. With no cache and no network, decode() returns nil and
// the caller simply shows nothing extra — the scan flow is never
// blocked or errored by a lookup. Ported from Android's VinDecoder.
//
// Note: iOS VehicleInfo only carries vin/make/model/year/engine/
// fuel, so the extra decoded fields (trim, body, drivetrain, …)
// live on DecodedVin for display. The merge helper below fills
// VehicleInfo's blanks from a decode; car-read data always wins.

struct DecodedVin: Equatable {
    var vin: String = ""
    var year: Int = 0
    var make: String = ""
    var model: String = ""
    var trim: String = ""
    var bodyClass: String = ""
    var vehicleType: String = ""
    /// e.g. "2.0L" — empty when vPIC didn't say.
    var engineDisplacement: String = ""
    var engineCylinders: String = ""
    var fuelType: String = ""
    var drivetrain: String = ""
    var transmission: String = ""
    var plantCity: String = ""
    var plantCountry: String = ""
    var gvwr: String = ""
    var doors: String = ""
    var brakeSystem: String = ""

    /// True when the decode identified the car at all (make or model).
    var hasIdentity: Bool { !make.isEmpty || !model.isEmpty }

    /// "2021 Honda Civic" — only the parts vPIC actually gave us.
    var displayName: String {
        [year > 0 ? String(year) : "", make, model]
            .filter { !$0.isEmpty }
            .joined(separator: " ")
    }

    /// Plain labeled rows for a summary card; blank fields are left
    /// out entirely rather than shown as "unknown".
    var summaryRows: [(label: String, value: String)] {
        let engine = [
            engineDisplacement,
            engineCylinders.isEmpty ? "" : "\(engineCylinders) cyl",
            fuelType,
        ].filter { !$0.isEmpty }.joined(separator: " · ")
        let builtIn = [plantCity, plantCountry]
            .filter { !$0.isEmpty }.joined(separator: ", ")
        return [
            ("Trim", trim),
            ("Body", bodyClass),
            ("Engine", engine),
            ("Drive", drivetrain),
            ("Transmission", transmission),
            ("Doors", doors),
            ("Brakes", brakeSystem),
            ("Built in", builtIn),
            ("GVWR", gvwr),
        ].filter { !$0.value.isEmpty }
    }
}

enum VinDecoderService {
    private static let cachePrefix = "cosmic.vinDecode.v1."

    /// Decode `vin`; never throws. Nil when the VIN is malformed, or
    /// when there's no cache and the lookup fails / identifies
    /// nothing — callers treat nil as "show nothing extra".
    static func decode(vin rawVin: String) async -> DecodedVin? {
        let vin = VinValidator.normalize(rawVin)
        guard VinValidator.isValidStructure(vin) else { return nil }

        // Cache first: instant, offline, and kind to a free public API.
        if let cached = cachedDecode(vin: vin) { return cached }

        guard let data = await fetch(vin: vin),
              let decoded = parse(vin: vin, data: data) else {
            return nil
        }
        UserDefaults.standard.set(data, forKey: cachePrefix + vin)
        return decoded
    }

    /// The cached decode for a VIN, if this phone has decoded it
    /// before. Synchronous, so the UI can show it immediately.
    static func cachedDecode(vin rawVin: String) -> DecodedVin? {
        let vin = VinValidator.normalize(rawVin)
        guard VinValidator.isValidStructure(vin),
              let data = UserDefaults.standard.data(forKey: cachePrefix + vin)
        else { return nil }
        return parse(vin: vin, data: data)
    }

    private static func fetch(vin: String) async -> Data? {
        guard let url = URL(
            string: "https://vpic.nhtsa.dot.gov/api/vehicles/DecodeVinValues/\(vin)?format=json"
        ) else { return nil }
        var request = URLRequest(url: url)
        request.setValue("application/json", forHTTPHeaderField: "Accept")
        request.timeoutInterval = 10
        do {
            let (data, response) = try await URLSession.shared.data(for: request)
            guard let http = response as? HTTPURLResponse,
                  (200..<300).contains(http.statusCode) else { return nil }
            return data
        } catch {
            return nil
        }
    }

    /// Parse a DecodeVinValues response; nil if it carries no usable
    /// identity (no make and no model).
    private static func parse(vin: String, data: Data) -> DecodedVin? {
        guard let object = try? JSONSerialization.jsonObject(with: data),
              let root = object as? [String: Any],
              let results = root["Results"] as? [[String: Any]],
              let result = results.first else { return nil }

        func field(_ name: String) -> String {
            let raw: String
            if let string = result[name] as? String {
                raw = string
            } else if let number = result[name] as? NSNumber {
                raw = number.stringValue
            } else {
                return ""
            }
            let value = raw.trimmingCharacters(in: .whitespacesAndNewlines)
            // vPIC uses "Not Applicable" as an empty marker.
            return value.caseInsensitiveCompare("Not Applicable") == .orderedSame
                ? "" : value
        }

        let make = titleCase(field("Make"))
        let model = titleCase(field("Model"))
        guard !make.isEmpty || !model.isEmpty else { return nil }

        let displacement = field("DisplacementL")
        return DecodedVin(
            vin: vin,
            year: Int(field("ModelYear")) ?? VinValidator.modelYear(vin: vin) ?? 0,
            make: make,
            model: model,
            trim: field("Trim"),
            bodyClass: field("BodyClass"),
            vehicleType: field("VehicleType"),
            engineDisplacement: displacement.isEmpty || displacement.hasSuffix("L")
                ? displacement : "\(displacement)L",
            engineCylinders: field("EngineCylinders"),
            fuelType: field("FuelTypePrimary"),
            drivetrain: field("DriveType"),
            transmission: field("TransmissionStyle"),
            plantCity: titleCase(field("PlantCity")),
            plantCountry: titleCase(field("PlantCountry")),
            gvwr: field("GVWR"),
            doors: field("Doors") == "0" ? "" : field("Doors"),
            brakeSystem: field("BrakeSystemType")
        )
    }

    /// vPIC shouts some values ("HONDA", "CIVIC"); present them normally.
    private static func titleCase(_ raw: String) -> String {
        guard !raw.isEmpty else { return raw }
        let acronyms: Set<String> = ["GMC", "BMW", "VW", "AMG", "SRT", "USA"]
        return raw.split(separator: " ").map { word -> String in
            let upper = word.uppercased()
            if acronyms.contains(upper) { return upper }
            if word.contains(where: { $0.isNumber }) { return String(word) } // "F-150"
            // Title-case each hyphenated part: "MERCEDES-BENZ" → "Mercedes-Benz".
            return word.split(separator: "-")
                .map { $0.lowercased().capitalized }
                .joined(separator: "-")
        }.joined(separator: " ")
    }
}

extension VehicleInfo {
    /// Fill this VehicleInfo's blank fields from a VIN decode (same
    /// VIN). Existing non-blank values win — data read from the car
    /// itself is never overwritten by a database lookup. A decode
    /// for a different VIN changes nothing.
    func mergedWithDecoded(_ decoded: DecodedVin) -> VehicleInfo {
        if !decoded.vin.isEmpty, !vin.isEmpty,
           decoded.vin.caseInsensitiveCompare(vin) != .orderedSame {
            return self
        }
        var merged = self
        if merged.vin.isEmpty { merged.vin = decoded.vin }
        if merged.make.isEmpty { merged.make = decoded.make }
        if merged.model.isEmpty { merged.model = decoded.model }
        if merged.year == 0 { merged.year = decoded.year }
        if merged.engineDisplacement.isEmpty {
            merged.engineDisplacement = decoded.engineDisplacement
        }
        if merged.fuelType.isEmpty { merged.fuelType = decoded.fuelType }
        if merged.bodyClass.isEmpty { merged.bodyClass = decoded.bodyClass }
        if merged.trim.isEmpty { merged.trim = decoded.trim }
        return merged
    }
}
