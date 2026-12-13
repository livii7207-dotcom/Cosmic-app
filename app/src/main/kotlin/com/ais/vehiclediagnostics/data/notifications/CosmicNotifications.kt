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
        const val CHANNEL_GENERAL = "cosmic_general"
        const val CHANNEL_CAR_ALERTS = "cosmic_car_alerts"

        const val ID_SCAN_COMPLETE = 1001
        const val ID_KEY_RESULT = 1002
        const val ID_CONNECTION_LOST = 1003
        /** Used by ConnectionForegroundService for its persistent notification. */
        const val ID_FOREGROUND_CONNECTION = 1004
    }

    /** Creates both channels. Safe to call repeatedly; Android keeps user edits. */
    fun ensureChannels() {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_GENERAL,
                "Cosmic",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Scan and key-programming results"
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_CAR_ALERTS,
                "Car alerts",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Connection to your car lost or restored"
            }
        )
    }

    /** True only when the Settings toggle is on AND the system permission is granted. */
    fun canPost(): Boolean {
        if (!localStore.notificationsEnabled()) return false
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun scanComplete(codeCount: Int) {
        val body = when {
            codeCount <= 0 -> "No fault codes found."
            codeCount == 1 -> "1 fault code found. Tap to see it."
            else -> "$codeCount fault codes found. Tap to see them."
        }
        post(ID_SCAN_COMPLETE, CHANNEL_GENERAL, "Scan complete", body)
    }

    fun keyProgrammingResult(success: Boolean, message: String) {
        val title = if (success) "Key programmed" else "Key programming failed"
        post(ID_KEY_RESULT, CHANNEL_GENERAL, title, message)
    }

    fun connectionLost() {
        post(
            ID_CONNECTION_LOST,
            CHANNEL_CAR_ALERTS,
            "Connection to your car lost",
            "Cosmic disconnected from the adapter. Tap to reconnect."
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
    fun buildConnectionNotification(stopIntent: PendingIntent): Notification {
        ensureChannels()
        return NotificationCompat.Builder(context, CHANNEL_CAR_ALERTS)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle("Cosmic connected to your car")
            .setContentText("Keeping the adapter connection alive in the background.")
            .setContentIntent(openAppIntent(ID_FOREGROUND_CONNECTION))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, "Stop", stopIntent)
            .build()
    }

    private fun post(id: Int, channelId: String, title: String, body: String) {
        if (!canPost()) return
        ensureChannels()
        val notification = NotificationCompat.Builder(context, channelId)
            // No monochrome notification drawable exists yet (the launcher
            // foreground is a coloured vector, which renders as a blob
            // silhouette in the status bar), so use a system stat icon.
            // TODO: add res/drawable/ic_stat_cosmic.xml (white-on-transparent).
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openAppIntent(id))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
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
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
