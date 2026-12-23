package com.ais.vehiclediagnostics.domain.model

import androidx.compose.runtime.Immutable

@Immutable
data class LiveDataParameter(
    val pid: PID,
    val value: Double = 0.0,
    val rawValue: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val isAbnormal: Boolean = false,
    val trend: Trend = Trend.STABLE
) {
    val formattedValue: String get() = pid.formatValue(value)
    val displayName: String get() = pid.displayName
    val unit: String get() = pid.unit
}

enum class Trend { RISING, FALLING, STABLE }

enum class PID(
    val mode: String,
    val code: String,
    val displayName: String,
    val unit: String,
    val minValue: Double,
    val maxValue: Double,
    val normalMin: Double,
    val normalMax: Double
) {
    ENGINE_RPM("01", "0C", "Engine RPM", "rpm", 0.0, 8000.0, 600.0, 6500.0),
    VEHICLE_SPEED("01", "0D", "Vehicle Speed", "km/h", 0.0, 255.0, 0.0, 200.0),
    COOLANT_TEMP("01", "05", "Coolant Temp", "°C", -40.0, 215.0, 80.0, 110.0),
    INTAKE_AIR_TEMP("01", "0F", "Intake Air Temp", "°C", -40.0, 215.0, -20.0, 60.0),
    THROTTLE_POSITION("01", "11", "Throttle Position", "%", 0.0, 100.0, 0.0, 100.0),
    ENGINE_LOAD("01", "04", "Engine Load", "%", 0.0, 100.0, 0.0, 80.0),
    FUEL_LEVEL("01", "2F", "Fuel Level", "%", 0.0, 100.0, 10.0, 100.0),
    SHORT_FUEL_TRIM_1("01", "06", "Short Fuel Trim B1", "%", -100.0, 99.2, -10.0, 10.0),
    LONG_FUEL_TRIM_1("01", "07", "Long Fuel Trim B1", "%", -100.0, 99.2, -10.0, 10.0),
    SHORT_FUEL_TRIM_2("01", "08", "Short Fuel Trim B2", "%", -100.0, 99.2, -10.0, 10.0),
    LONG_FUEL_TRIM_2("01", "09", "Long Fuel Trim B2", "%", -100.0, 99.2, -10.0, 10.0),
    FUEL_PRESSURE("01", "0A", "Fuel Pressure", "kPa", 0.0, 765.0, 250.0, 600.0),
    INTAKE_MANIFOLD_PRESSURE("01", "0B", "Intake Manifold Pressure", "kPa", 0.0, 255.0, 30.0, 100.0),
    TIMING_ADVANCE("01", "0E", "Timing Advance", "°", -64.0, 63.5, -5.0, 45.0),
    MAF_RATE("01", "10", "MAF Air Flow Rate", "g/s", 0.0, 655.35, 2.0, 200.0),
    O2_VOLTAGE_B1S1("01", "14", "O2 Sensor B1S1", "V", 0.0, 1.275, 0.1, 0.9),
    O2_VOLTAGE_B1S2("01", "15", "O2 Sensor B1S2", "V", 0.0, 1.275, 0.1, 0.9),
    COMMANDED_EGR("01", "2C", "Commanded EGR", "%", 0.0, 100.0, 0.0, 100.0),
    BAROMETRIC_PRESSURE("01", "33", "Barometric Pressure", "kPa", 0.0, 255.0, 90.0, 110.0),
    CATALYST_TEMP_B1S1("01", "3C", "Catalyst Temp B1S1", "°C", -40.0, 6513.5, 400.0, 900.0),
    CONTROL_MODULE_VOLTAGE("01", "42", "Control Module Voltage", "V", 0.0, 65.535, 11.0, 15.0),
    ABSOLUTE_LOAD("01", "43", "Absolute Load Value", "%", 0.0, 25700.0, 0.0, 100.0),
    FUEL_RATE("01", "5E", "Engine Fuel Rate", "L/h", 0.0, 3276.75, 0.0, 50.0),
    OIL_TEMP("01", "5C", "Engine Oil Temp", "°C", -40.0, 215.0, 80.0, 130.0);

    val fullCode: String get() = "$mode $code"

    fun formatValue(value: Double): String = when (this) {
        ENGINE_RPM -> "%.0f".format(value)
        VEHICLE_SPEED -> "%.0f".format(value)
        COOLANT_TEMP, INTAKE_AIR_TEMP, OIL_TEMP, CATALYST_TEMP_B1S1 -> "%.1f".format(value)
        THROTTLE_POSITION, ENGINE_LOAD, FUEL_LEVEL, SHORT_FUEL_TRIM_1,
        LONG_FUEL_TRIM_1, SHORT_FUEL_TRIM_2, LONG_FUEL_TRIM_2 -> "%.1f".format(value)
        CONTROL_MODULE_VOLTAGE -> "%.2f".format(value)
        else -> "%.2f".format(value)
    }

    fun isAbnormal(value: Double): Boolean =
        value < normalMin || value > normalMax
}
