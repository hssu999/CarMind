package com.hussain.carmind.data.obd

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Runtime permission helpers for Bluetooth Classic scanning/connecting and Android 13+ notifications,
 * supporting both legacy Android (API 26–30) and Android 12+ (API 31+).
 */
object ObdPermissions {

    private val obdAdapterNameKeywords = listOf(
        "vlinker",
        "vgate",
        "obd",
        "elm327",
        "elm",
        "konnwei",
        "veepeak",
        "icar",
        "carista",
        "bafx",
        "obdlink",
        "scan"
    )

    /**
     * Returns the runtime Bluetooth permissions required for the current Android API level.
     */
    fun requiredBluetoothPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT
            )
        } else {
            arrayOf(
                Manifest.permission.BLUETOOTH,
                Manifest.permission.BLUETOOTH_ADMIN,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        }

    /**
     * Returns notification permission required on Android 13+ (API 33+) for Foreground Service notifications.
     */
    fun requiredNotificationPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            emptyArray()
        }

    /**
     * Returns runtime location permissions required for GPS trip route recording across all Android versions.
     */
    fun requiredLocationPermissions(): Array<String> = arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION
    )

    fun hasLocationPermission(context: Context): Boolean =
        isGranted(context, Manifest.permission.ACCESS_FINE_LOCATION) ||
            isGranted(context, Manifest.permission.ACCESS_COARSE_LOCATION)

    fun hasFineLocationPermission(context: Context): Boolean =
        isGranted(context, Manifest.permission.ACCESS_FINE_LOCATION)

    fun hasBluetoothScanPermission(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            isGranted(context, Manifest.permission.BLUETOOTH_SCAN)
        } else {
            isGranted(context, Manifest.permission.BLUETOOTH) &&
                isGranted(context, Manifest.permission.BLUETOOTH_ADMIN) &&
                (
                    isGranted(context, Manifest.permission.ACCESS_FINE_LOCATION) ||
                        isGranted(context, Manifest.permission.ACCESS_COARSE_LOCATION)
                    )
        }

    fun hasBluetoothConnectPermission(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            isGranted(context, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            isGranted(context, Manifest.permission.BLUETOOTH)
        }

    fun hasAllBluetoothPermissions(context: Context): Boolean =
        hasBluetoothScanPermission(context) && hasBluetoothConnectPermission(context)

    fun hasOverlayPermission(context: Context): Boolean =
        Settings.canDrawOverlays(context)

    fun createOverlayPermissionIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun isLikelyObdAdapterName(name: String?): Boolean {
        if (name.isNullOrBlank()) return false
        val lower = name.lowercase()
        return obdAdapterNameKeywords.any { keyword -> lower.contains(keyword) }
    }

    private fun isGranted(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
