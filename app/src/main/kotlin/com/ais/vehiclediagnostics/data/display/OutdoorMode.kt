package com.ais.vehiclediagnostics.data.display

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Outdoor mode auto: watches the phone's ambient light sensor and
 * reports when Cosmic is in bright sunlight, so MainActivity can
 * boost window brightness and switch to the high-contrast light
 * appearance — then restore her exact theme/brightness when the
 * light drops. Nothing about the layout or design changes; only
 * brightness and the existing Dark/Light appearance flip.
 *
 * Thresholds (lux): a bright office is ~300–750, overcast daylight
 * ~1,000–10,000, open shade ~10,000, direct sun 50,000+. Entering
 * at 10,000 keeps indoor/window light from triggering it; leaving
 * at 4,000 (hysteresis) plus a sustained-light requirement on
 * both edges keeps passing shadows, hand-over-sensor, and
 * walking through a doorway from flapping the theme.
 *
 * Lifecycle is the Activity's: register in onResume, unregister
 * in onPause, so the sensor never runs in the background. Phones
 * without a light sensor simply never activate — Settings says so
 * honestly via [hasLightSensor].
 */
class OutdoorMode(context: Context) : SensorEventListener {

    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val lightSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)

    val hasLightSensor: Boolean get() = lightSensor != null

    private val _active = MutableStateFlow(false)
    /** True while bright-sunlight outdoor mode should apply. */
    val active: StateFlow<Boolean> = _active.asStateFlow()

    /** Settings toggle; turning it off deactivates immediately. */
    var enabled: Boolean = true
        set(value) {
            field = value
            if (!value) {
                _active.value = false
                resetTracking()
            }
        }

    // Smoothed lux (exponential average) so one spiky reading —
    // a reflection, a camera flash — cannot trigger the flip.
    private var smoothedLux = -1f
    private var brightSinceMs = 0L
    private var dimSinceMs = 0L

    fun start() {
        val sensor = lightSensor ?: return
        resetTracking()
        // SENSOR_DELAY_NORMAL (~200ms) is plenty for sunlight and
        // costs almost no battery; the sustain timers do the rest.
        runCatching {
            sensorManager?.registerListener(
                this, sensor, SensorManager.SENSOR_DELAY_NORMAL
            )
        }
    }

    fun stop() {
        runCatching { sensorManager?.unregisterListener(this) }
        // Leaving the app restores normal appearance: MainActivity
        // observes active=false and puts brightness/theme back.
        _active.value = false
        resetTracking()
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (!enabled || event.sensor.type != Sensor.TYPE_LIGHT) return
        val lux = event.values.firstOrNull() ?: return
        smoothedLux = if (smoothedLux < 0f) lux
            else smoothedLux + (lux - smoothedLux) * SMOOTHING
        val now = System.currentTimeMillis()
        if (!_active.value) {
            if (smoothedLux >= ENTER_LUX) {
                if (brightSinceMs == 0L) brightSinceMs = now
                if (now - brightSinceMs >= ENTER_SUSTAIN_MS) {
                    _active.value = true
                    dimSinceMs = 0L
                }
            } else {
                brightSinceMs = 0L
            }
        } else {
            if (smoothedLux <= EXIT_LUX) {
                if (dimSinceMs == 0L) dimSinceMs = now
                if (now - dimSinceMs >= EXIT_SUSTAIN_MS) {
                    _active.value = false
                    brightSinceMs = 0L
                }
            } else {
                dimSinceMs = 0L
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun resetTracking() {
        smoothedLux = -1f
        brightSinceMs = 0L
        dimSinceMs = 0L
    }

    companion object {
        /** Open shade / bright daylight: enter outdoor mode. */
        const val ENTER_LUX = 10_000f
        /** Well below enter (hysteresis): leave outdoor mode. */
        const val EXIT_LUX = 4_000f
        private const val ENTER_SUSTAIN_MS = 1_500L
        private const val EXIT_SUSTAIN_MS = 3_000L
        private const val SMOOTHING = 0.25f

        fun hasLightSensor(context: Context): Boolean =
            (context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager)
                ?.getDefaultSensor(Sensor.TYPE_LIGHT) != null
    }
}
