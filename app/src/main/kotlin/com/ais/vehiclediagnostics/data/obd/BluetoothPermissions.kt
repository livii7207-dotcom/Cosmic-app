package com.ais.vehiclediagnostics.data.obd

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat

/**
 * Runtime-permission guards for every Bluetooth call site.
 *
 * minSdk is 33 / targetSdk 35, so BLUETOOTH_CONNECT and
 * BLUETOOTH_SCAN are always runtime permissions: bondedDevices,
 * BluetoothDevice.name/address, createRfcommSocketToServiceRecord,
 * cancelDiscovery, BLE startScan/stopScan and connectGatt all
 * throw SecurityException when the matching permission is not
 * granted. @SuppressLint("MissingPermission") only silences the
 * linter — it does not stop the crash (Liv, 2026-12-12: Retry on
 * Bluetooth rescan closed the app).
 *
 * Rule: check here first, and still wrap the call — permission
 * can be revoked between the check and the call.
 */
object BluetoothPermissions {

    const val PERMISSION_MESSAGE =
        "Bluetooth permission needed. Allow Cosmic to use Bluetooth " +
            "(tap Grant Permission, or Android Settings → Apps → Cosmic → " +
            "Permissions → Nearby devices), then tap Scan again."

    fun hasConnect(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context, Manifest.permission.BLUETOOTH_CONNECT
        ) == PackageManager.PERMISSION_GRANTED

    fun hasScan(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context, Manifest.permission.BLUETOOTH_SCAN
        ) == PackageManager.PERMISSION_GRANTED

    /** Device name, or null if unavailable / permission missing. Never throws. */
    fun safeName(device: BluetoothDevice): String? =
        try {
            device.name
        } catch (_: SecurityException) {
            null
        } catch (_: Exception) {
            null
        }

    /** Device address, or a placeholder if unavailable. Never throws. */
    fun safeAddress(device: BluetoothDevice): String =
        try {
            device.address ?: "Unknown address"
        } catch (_: SecurityException) {
            "Unknown address"
        } catch (_: Exception) {
            "Unknown address"
        }

    fun safeLabel(device: BluetoothDevice): String =
        safeName(device) ?: safeAddress(device)
}
