import Foundation

enum Trend: String {
    case rising  = "Rising"
    case falling = "Falling"
    case stable  = "Stable"

    var icon: String {
        switch self {
        case .rising:  return "arrow.up.right"
        case .falling: return "arrow.down.right"
        case .stable:  return "arrow.right"
        }
    }
}

enum PID: String, CaseIterable, Identifiable {
    case engineRPM              = "ENGINE_RPM"
    case vehicleSpeed           = "VEHICLE_SPEED"
    case coolantTemp            = "COOLANT_TEMP"
    case intakeAirTemp          = "INTAKE_AIR_TEMP"
    case throttlePosition       = "THROTTLE_POSITION"
    case engineLoad             = "ENGINE_LOAD"
    case fuelLevel              = "FUEL_LEVEL"
    case shortFuelTrim1         = "SHORT_FUEL_TRIM_1"
    case longFuelTrim1          = "LONG_FUEL_TRIM_1"
    case shortFuelTrim2         = "SHORT_FUEL_TRIM_2"
    case longFuelTrim2          = "LONG_FUEL_TRIM_2"
    case fuelPressure           = "FUEL_PRESSURE"
    case intakeManifoldPressure = "INTAKE_MANIFOLD_PRESSURE"
    case timingAdvance          = "TIMING_ADVANCE"
    case mafRate                = "MAF_RATE"
    case o2VoltageB1S1          = "O2_VOLTAGE_B1S1"
    case o2VoltageB1S2          = "O2_VOLTAGE_B1S2"
    case commandedEGR           = "COMMANDED_EGR"
    case barometricPressure     = "BAROMETRIC_PRESSURE"
    case catalystTempB1S1       = "CATALYST_TEMP_B1S1"
    case controlModuleVoltage   = "CONTROL_MODULE_VOLTAGE"
    case absoluteLoad           = "ABSOLUTE_LOAD"
    case fuelRate               = "FUEL_RATE"
    case oilTemp                = "OIL_TEMP"

    var id: String { rawValue }

    var mode: String {
        switch self {
        default: return "01"
        }
    }

    var code: String {
        switch self {
        case .engineRPM:              return "0C"
        case .vehicleSpeed:           return "0D"
        case .coolantTemp:            return "05"
        case .intakeAirTemp:          return "0F"
        case .throttlePosition:       return "11"
        case .engineLoad:             return "04"
        case .fuelLevel:              return "2F"
        case .shortFuelTrim1:         return "06"
        case .longFuelTrim1:          return "07"
        case .shortFuelTrim2:         return "08"
        case .longFuelTrim2:          return "09"
        case .fuelPressure:           return "0A"
        case .intakeManifoldPressure: return "0B"
        case .timingAdvance:          return "0E"
        case .mafRate:                return "10"
        case .o2VoltageB1S1:          return "14"
        case .o2VoltageB1S2:          return "15"
        case .commandedEGR:           return "2C"
        case .barometricPressure:     return "33"
        case .catalystTempB1S1:       return "3C"
        case .controlModuleVoltage:   return "42"
        case .absoluteLoad:           return "43"
        case .fuelRate:               return "5E"
        case .oilTemp:                return "5C"
        }
    }

    var displayName: String {
        switch self {
        case .engineRPM:              return "Engine RPM"
        case .vehicleSpeed:           return "Vehicle Speed"
        case .coolantTemp:            return "Coolant Temp"
        case .intakeAirTemp:          return "Intake Air Temp"
        case .throttlePosition:       return "Throttle Position"
        case .engineLoad:             return "Engine Load"
        case .fuelLevel:              return "Fuel Level"
        case .shortFuelTrim1:         return "Short Fuel Trim B1"
        case .longFuelTrim1:          return "Long Fuel Trim B1"
        case .shortFuelTrim2:         return "Short Fuel Trim B2"
        case .longFuelTrim2:          return "Long Fuel Trim B2"
        case .fuelPressure:           return "Fuel Pressure"
        case .intakeManifoldPressure: return "Intake Manifold Pressure"
        case .timingAdvance:          return "Timing Advance"
        case .mafRate:                return "MAF Air Flow Rate"
        case .o2VoltageB1S1:          return "O2 Sensor B1S1"
        case .o2VoltageB1S2:          return "O2 Sensor B1S2"
        case .commandedEGR:           return "Commanded EGR"
        case .barometricPressure:     return "Barometric Pressure"
        case .catalystTempB1S1:       return "Catalyst Temp B1S1"
        case .controlModuleVoltage:   return "Control Module Voltage"
        case .absoluteLoad:           return "Absolute Load Value"
        case .fuelRate:               return "Engine Fuel Rate"
        case .oilTemp:                return "Engine Oil Temp"
        }
    }

    var unit: String {
        switch self {
        case .engineRPM:              return "rpm"
        case .vehicleSpeed:           return "km/h"
        case .coolantTemp, .intakeAirTemp, .oilTemp, .catalystTempB1S1: return "°C"
        case .throttlePosition, .engineLoad, .fuelLevel,
             .shortFuelTrim1, .longFuelTrim1, .shortFuelTrim2, .longFuelTrim2,
             .commandedEGR, .absoluteLoad:  return "%"
        case .fuelPressure, .intakeManifoldPressure, .barometricPressure: return "kPa"
        case .timingAdvance:          return "°"
        case .mafRate:                return "g/s"
        case .o2VoltageB1S1, .o2VoltageB1S2: return "V"
        case .controlModuleVoltage:   return "V"
        case .fuelRate:               return "L/h"
        }
    }

    var normalMin: Double {
        switch self {
        case .engineRPM:              return 600
        case .vehicleSpeed:           return 0
        case .coolantTemp:            return 80
        case .intakeAirTemp:          return -20
        case .throttlePosition:       return 0
        case .engineLoad:             return 0
        case .fuelLevel:              return 10
        case .shortFuelTrim1, .longFuelTrim1,
             .shortFuelTrim2, .longFuelTrim2: return -10
        case .fuelPressure:           return 250
        case .intakeManifoldPressure: return 30
        case .timingAdvance:          return -5
        case .mafRate:                return 2
        case .o2VoltageB1S1, .o2VoltageB1S2: return 0.1
        case .commandedEGR:           return 0
        case .barometricPressure:     return 90
        case .catalystTempB1S1:       return 400
        case .controlModuleVoltage:   return 11
        case .absoluteLoad:           return 0
        case .fuelRate:               return 0
        case .oilTemp:                return 80
        }
    }

    var normalMax: Double {
        switch self {
        case .engineRPM:              return 6500
        case .vehicleSpeed:           return 200
        case .coolantTemp:            return 110
        case .intakeAirTemp:          return 60
        case .throttlePosition:       return 100
        case .engineLoad:             return 80
        case .fuelLevel:              return 100
        case .shortFuelTrim1, .longFuelTrim1,
             .shortFuelTrim2, .longFuelTrim2: return 10
        case .fuelPressure:           return 600
        case .intakeManifoldPressure: return 100
        case .timingAdvance:          return 45
        case .mafRate:                return 200
        case .o2VoltageB1S1, .o2VoltageB1S2: return 0.9
        case .commandedEGR:           return 100
        case .barometricPressure:     return 110
        case .catalystTempB1S1:       return 900
        case .controlModuleVoltage:   return 15
        case .absoluteLoad:           return 100
        case .fuelRate:               return 50
        case .oilTemp:                return 130
        }
    }

    func isAbnormal(_ value: Double) -> Bool {
        value < normalMin || value > normalMax
    }

    func formatValue(_ value: Double) -> String {
        switch self {
        case .engineRPM, .vehicleSpeed:
            return String(format: "%.0f", value)
        case .coolantTemp, .intakeAirTemp, .oilTemp, .catalystTempB1S1,
             .throttlePosition, .engineLoad, .fuelLevel,
             .shortFuelTrim1, .longFuelTrim1, .shortFuelTrim2, .longFuelTrim2:
            return String(format: "%.1f", value)
        case .controlModuleVoltage:
            return String(format: "%.2f", value)
        default:
            return String(format: "%.2f", value)
        }
    }
}

struct LiveDataParameter: Identifiable {
    let id = UUID()
    var pid: PID
    var value: Double = 0.0
    var rawValue: String = ""
    var timestamp: Date = Date()
    var isAbnormal: Bool = false
    var trend: Trend = .stable

    var formattedValue: String { pid.formatValue(value) }
    var displayName: String { pid.displayName }
    var unit: String { pid.unit }
}
