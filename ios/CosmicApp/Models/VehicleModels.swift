import Foundation

enum OBDProtocol: String, CaseIterable {
    case auto             = "0"
    case saeJ1850PWM      = "1"
    case saeJ1850VPW      = "2"
    case iso9141_2        = "3"
    case iso14230_KWP     = "4"
    case iso14230_KWPFast = "5"
    case can11bit500k     = "6"
    case can29bit500k     = "7"
    case can11bit250k     = "8"
    case can29bit250k     = "9"
    case saeJ1939         = "A"

    var description: String {
        switch self {
        case .auto:             return "Auto"
        case .saeJ1850PWM:      return "SAE J1850 PWM"
        case .saeJ1850VPW:      return "SAE J1850 VPW"
        case .iso9141_2:        return "ISO 9141-2"
        case .iso14230_KWP:     return "ISO 14230-4 KWP"
        case .iso14230_KWPFast: return "ISO 14230-4 KWP Fast"
        case .can11bit500k:     return "ISO 15765-4 CAN 11-bit 500k"
        case .can29bit500k:     return "ISO 15765-4 CAN 29-bit 500k"
        case .can11bit250k:     return "ISO 15765-4 CAN 11-bit 250k"
        case .can29bit250k:     return "ISO 15765-4 CAN 29-bit 250k"
        case .saeJ1939:         return "SAE J1939"
        }
    }
}

enum AdapterTier: String {
    case basic = "BASIC"
    case mid   = "MID"
    case full  = "FULL"
}

struct AdapterCapability {
    var tier: AdapterTier = .basic
    var supportsIsoTp: Bool = false
    var supportsUds: Bool = false
    var supportsMultiModule: Bool = false
    var supportsFastLiveData: Bool = false
    var maxProtocol: OBDProtocol = .auto
    var adapterName: String = "Unknown"
    var firmwareVersion: String = ""
    var compatibility: AdapterCompatibility = .unknown
    var compatibilityNote: String = ""
    var hardwareClass: AdapterHardwareClass = .unknown

    /// Key writing needs Full tier AND STN-class hardware AND full
    /// compatibility. A validated per-car profile is additionally
    /// required before anything is sent — hardware alone never
    /// unlocks key writing (J2534 included: no Cosmic driver yet).
    var canWriteKeys: Bool {
        tier == .full && hardwareClass == .stnObdLink && compatibility == .full
    }
}

struct VehicleInfo: Equatable {
    var vin: String = ""
    var make: String = ""
    var model: String = ""
    var year: Int = 0
    var engineDisplacement: String = ""
    var fuelType: String = ""
    /// From NHTSA vPIC VIN decode; blank until decoded. Feeds the
    /// matching car hero silhouette.
    var bodyClass: String = ""
    var trim: String = ""
    var protocol_: OBDProtocol = .auto
    var ecuAddress: String = ""

    var displayName: String {
        year > 0 && !make.isEmpty ? "\(year) \(make) \(model)" : "Unknown Vehicle"
    }

    var hasVin: Bool { vin.count == 17 }
}

struct VehicleSession: Identifiable {
    let id: String
    let startTime: Date
    var vehicleInfo: VehicleInfo
    var adapterCapability: AdapterCapability
    var isActive: Bool

    init(vehicleInfo: VehicleInfo = VehicleInfo(), adapterCapability: AdapterCapability = AdapterCapability()) {
        self.id = UUID().uuidString
        self.startTime = Date()
        self.vehicleInfo = vehicleInfo
        self.adapterCapability = adapterCapability
        self.isActive = true
    }
}

enum ConnectionType: String {
    case wifi      = "WiFi"
    case bluetooth = "Bluetooth LE"
    case demo      = "Demo"
}

enum ConnectionState: Equatable {
    case disconnected
    case scanning
    case connecting
    case connected
    case error(String)

    var isConnected: Bool {
        if case .connected = self { return true }
        return false
    }

    var displayText: String {
        switch self {
        case .disconnected:    return "Disconnected"
        case .scanning:        return "Scanning..."
        case .connecting:      return "Connecting..."
        case .connected:       return "Connected"
        case .error(let msg):  return "Error: \(msg)"
        }
    }
}
