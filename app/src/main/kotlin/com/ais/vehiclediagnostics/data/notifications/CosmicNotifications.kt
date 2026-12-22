package com.ais.vehiclediagnostics.data.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ais.vehiclediagnostics.MainActivity
import com.ais.vehiclediagnostics.data.local.LocalStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Local notifications for scan / key-programming results and a lost
 * car connection. No push, no server, no sound files — the channel's
 * default system sound (if any) is whatever the user has set for the
 * channel in Android settings. In-app feedback stays as it was:
 * ORION text-to-speech (VoiceManager) and haptics (Motion.kt).
 *
 * Every entry point is fail-silent: if the user turned notifications
 * off in Settings, or never granted POST_NOTIFICATIONS (Android 13+,
 * and minSdk is 33 so the permission always exists), nothing is
 * posted and nothing throws. NotificationManagerCompat.notify() can
 * also throw SecurityException if the permission is revoked between
 * the check and the post, so the post itself is wrapped too.
 */
@Singleton
class CosmicNotifications @Inject constructor(
    @ApplicationContext private val context: Context,
    private val localStore: LocalStore
) {

    companion object {
        const val CHANNEL_LIVE_SESSION = "cosmic_live_session"
        const val CHANNEL_FAULT_BATTERY = "cosmic_fault_battery"
        const val CHANNEL_GARAGE = "cosmic_garage"
        const val CHANNEL_TASK_COMPLETE = "cosmic_task_complete"

        const val ID_SCAN_COMPLETE = 1001
        const val ID_KEY_RESULT = 1002
        const val ID_CONNECTION_LOST = 1003
        /** Used by ConnectionForegroundService for its persistent notification. */
        const val ID_FOREGROUND_CONNECTION = 1004
        const val ID_FAULT = 1005
        const val ID_COOLANT = 1006
        const val ID_BATTERY = 1007
        const val ID_VIN = 1008
        const val ID_READINESS = 1009
        const val ID_GARAGE = 1010
        const val ID_LIVE_SCAN = 1011
        const val ID_LIVE_KEY = 1012
        const val ID_RECALL = 1013
    }

    /**
     * Exactly 4 channels (Liv spec), managed in Settings ->
     * Notifications & Fault Alerts. Safe to call repeatedly; Android
     * keeps user edits. Legacy general/car-alerts channels are deleted
     * so only these four ever show in system settings.
     */
    fun ensureChannels() {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.deleteNotificationChannel("cosmic_general")
        manager.deleteNotificationChannel("cosmic_car_alerts")
        // Live Session: silent, ongoing.
        manager.createNotificationChannel(NotificationChannel(CHANNEL_LIVE_SESSION, "Live Session", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Silent ongoing session while plugged in, scanning, streaming or key timer runs"
            setSound(null, null); enableVibration(false); lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        })
        // Fault & Battery Alerts: high priority, double-pulse.
        manager.createNotificationChannel(NotificationChannel(CHANNEL_FAULT_BATTERY, "Fault & Battery Alerts", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Battery under 12.2V, adapter dropped mid-run, new fault codes"
            enableVibration(true); vibrationPattern = longArrayOf(0, 120, 80, 120)
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        })
        // Task Complete: default priority, ascending pulse.
        manager.createNotificationChannel(NotificationChannel(CHANNEL_TASK_COMPLETE, "Task Complete", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Scan finished or key session complete"
            enableVibration(true); vibrationPattern = longArrayOf(0, 60, 60, 90, 60, 140)
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        })
        // Garage Reminders: low priority, silent, opt-in, never promo.
        manager.createNotificationChannel(NotificationChannel(CHANNEL_GARAGE, "Garage Reminders", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Saved VIN, recall and maintenance check-ins (opt-in)"
            setSound(null, null); enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        })
    }

    /** True only when the Settings toggle is on AND the system permission is granted. */
    fun canPost(): Boolean {
        if (!localStore.notificationsEnabled()) return false
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Live Update while a scan / key session actually runs: ongoing
     * progress on the lock screen, promoted to Android 16 Live
     * Updates where the system supports it (ProgressStyle +
     * requestPromotedOngoing via NotificationCompat; older Android
     * shows the same ongoing progress notification). Progress is
     * indeterminate unless a real fraction is known — never a fake
     * percentage. Cancelled/replaced by the result notification.
     */
    fun liveProgress(id: Int, title: String, text: String, fraction: Float? = null) {
        if (!canPost()) return
        ensureChannels()
        val style = NotificationCompat.ProgressStyle()
            .setProgressSegments(
                listOf(NotificationCompat.ProgressStyle.Segment(100).setColor(0xFF22D3EE.toInt()))
            )
        if (fraction != null) {
            style.setProgress((fraction.coerceIn(0f, 1f) * 100).toInt())
        } else {
            style.setProgressIndeterminate(true)
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_LIVE_SESSION)
            .setSmallIcon(com.ais.vehiclediagnostics.R.drawable.ic_stat_cosmic)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(style)
            .setContentIntent(openAppIntent(id))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setRequestPromotedOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
        }
    }

    fun cancelLive(id: Int) {
        runCatching { NotificationManagerCompat.from(context).cancel(id) }
    }

    fun scanComplete(codeCount: Int) {
        cancelLive(ID_LIVE_SCAN)
        val body = when {
            codeCount <= 0 -> "ALL CLEAR | 0 DTCs"
            codeCount == 1 -> "1 DTC found"
            else -> "$codeCount DTCs found"
        }
        post(ID_SCAN_COMPLETE, CHANNEL_TASK_COMPLETE, "Scan Complete", body)
    }

    fun keyProgrammingResult(success: Boolean, message: String) {
        cancelLive(ID_LIVE_KEY)
        val title = if (success) "KEY READY" else "Key programming failed"
        post(ID_KEY_RESULT, CHANNEL_TASK_COMPLETE, title, message)
    }

    fun faultAlert(count: Int, firstCode: String?) {
        if (count <= 0) return
        post(ID_FAULT, CHANNEL_FAULT_BATTERY, "Fault code${if (count>1) "s" else ""} found", "$count DTC${firstCode?.let { " | $it" } ?: ""}", high = true)
    }
    fun coolantAlert(celsius: Double) {
        if (celsius < 110.0) return
        post(ID_COOLANT, CHANNEL_FAULT_BATTERY, "Coolant hot", "Coolant ${"%.0f".format(celsius)}°C", high = true)
    }
    fun batteryLow(volts: Double) {
        if (volts <= 0 || volts >= 12.2) return
        post(ID_BATTERY, CHANNEL_FAULT_BATTERY, "Battery low", "Battery ${"%.1f".format(volts)}V | below 12.2V", high = true)
    }
    fun vinDecoded(vinLast6: String) {
        // Lock screen never shows more than the last 4 when masking is on
        // (default); the public version shows no VIN digits at all.
        val shown = if (localStore.maskVinOnLockScreen()) "••••" + vinLast6.takeLast(4) else "…$vinLast6"
        post(ID_VIN, CHANNEL_TASK_COMPLETE, "VIN decoded", "VIN $shown", publicBody = "VIN decoded")
    }

    /** Garage reminder for a saved VIN / recall / maintenance note. Opt-in only. */
    fun garageReminder(title: String, body: String, vin: String? = null) {
        if (!localStore.garageRemindersEnabled()) return
        val masked = vin?.let { "VIN " + if (localStore.maskVinOnLockScreen()) "••••" + it.takeLast(4) else "…" + it.takeLast(6) }
        post(ID_GARAGE, CHANNEL_GARAGE, title, listOfNotNull(body, masked).joinToString(" | "), publicBody = title)
    }
    fun readinessNudge(incomplete: Int) {
        if (!localStore.readinessNudgeEnabled() || incomplete <= 0) return
        post(ID_READINESS, CHANNEL_GARAGE, "Garage Reminder", "Readiness | $incomplete check(s) incomplete", publicBody = "Garage Reminder")
    }
    /**
     * Recalls found by a check the user triggered (VIN save or the
     * manual check in the VIN card) — a task result like "VIN
     * decoded", so it rides the Task Complete channel and the normal
     * notifications toggle/permission, not the opt-in garage
     * reminders. RecallRepository posts this once per distinct
     * campaign set per vehicle. Tap opens the VIN card.
     * Wording stays model-level: the NHTSA list is year/make/model,
     * not proof this exact car is affected.
     */
    fun recallAlert(vehicleLabel: String, count: Int, firstComponent: String?) {
        if (count <= 0) return
        val body = "$count safety recall${if (count > 1) "s" else ""} listed for " +
            vehicleLabel.ifBlank { "this vehicle" } +
            (firstComponent?.takeIf { it.isNotBlank() }?.let { " | $it" } ?: "") +
            " — tap to see the list"
        post(ID_RECALL, CHANNEL_TASK_COMPLETE, "Safety recalls found", body,
            publicBody = "Safety recalls found")
    }

    fun connectionLost() {
        post(
            ID_CONNECTION_LOST,
            CHANNEL_FAULT_BATTERY,
            "Adapter disconnected",
            "Adapter dropped mid-run",
            high = true
        )
    }

    /**
     * The persistent foreground-service notification. Deliberately NOT
     * gated by the notifications toggle or POST_NOTIFICATIONS: a
     * foreground service must show a notification, and if the user
     * denied the permission Android hides it from the shade (it still
     * appears under Active apps) while the service keeps running.
     * [stopIntent] is the service's own Stop action.
     */
    fun buildConnectionNotification(stopIntent: PendingIntent, pauseIntent: PendingIntent? = null, volts: Double? = null, timerLeft: String? = null): Notification {
        ensureChannels()
        return NotificationCompat.Builder(context, CHANNEL_LIVE_SESSION)
            .setSmallIcon(com.ais.vehiclediagnostics.R.drawable.ic_stat_cosmic)
            .setContentTitle("Live Session")
            .setContentText(listOfNotNull("CONNECTED", volts?.takeIf { it > 0 }?.let { "%.1fV".format(it) }, timerLeft?.let { "$it left" }).joinToString(" | "))
            .setContentIntent(openAppIntent(ID_FOREGROUND_CONNECTION))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, "Open", openAppIntent(ID_FOREGROUND_CONNECTION))
            .apply { if (pauseIntent != null) addAction(0, "Pause", pauseIntent) }
            .addAction(0, "Disconnect", stopIntent)
            .build()
    }

    private fun post(id: Int, channelId: String, title: String, body: String, high: Boolean = false, publicBody: String? = null) {
        if (!canPost()) return
        ensureChannels()
        val notification = NotificationCompat.Builder(context, channelId)
            // Monochrome stat icon (white tach arc on transparent).
            .setSmallIcon(com.ais.vehiclediagnostics.R.drawable.ic_stat_cosmic)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openAppIntent(id))
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .apply {
                if (publicBody != null) setPublicVersion(
                    NotificationCompat.Builder(context, channelId)
                        .setSmallIcon(com.ais.vehiclediagnostics.R.drawable.ic_stat_cosmic)
                        .setContentTitle(title)
                        .setContentText(publicBody)
                        .build()
                )
            }
            .setPriority(if (high) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // Permission revoked between canPost() and notify() — stay silent.
        }
    }

    private fun openAppIntent(requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            // Tap lands straight on the payoff screen, not just Home.
            putExtra("payoff", when (requestCode) {
                ID_SCAN_COMPLETE, ID_FAULT, ID_LIVE_SCAN -> "scan"
                ID_KEY_RESULT, ID_LIVE_KEY -> "key"
                ID_VIN, ID_RECALL -> "vin"
                ID_COOLANT -> "live"
                ID_CONNECTION_LOST, ID_BATTERY -> "connect"
                ID_READINESS, ID_GARAGE -> "garage"
                ID_FOREGROUND_CONNECTION -> "live"
                else -> null
            })
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
