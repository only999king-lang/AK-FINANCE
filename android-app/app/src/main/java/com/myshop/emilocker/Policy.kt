package com.myshop.emilocker

import android.Manifest
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.UserManager
import android.telecom.TelecomManager

/** Everything that needs Device Owner. Every call is a safe no-op when the app is not Device Owner. */
object Policy {
    private fun dpm(c: Context) = c.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    private fun admin(c: Context) = ComponentName(c, MyDeviceAdminReceiver::class.java)
    fun isOwner(c: Context): Boolean = dpm(c).isDeviceOwnerApp(c.packageName)

    /** Uninstall block + factory reset block + safe boot block. Removed when all EMIs are paid. */
    fun setProtection(c: Context, on: Boolean) {
        if (!isOwner(c)) return
        try {
            val d = dpm(c); val a = admin(c)
            d.setUninstallBlocked(a, c.packageName, on)
            for (r in listOf(UserManager.DISALLOW_FACTORY_RESET, UserManager.DISALLOW_SAFE_BOOT)) {
                if (on) d.addUserRestriction(a, r) else d.clearUserRestriction(a, r)
            }
        } catch (_: Exception) { }
    }

    /** Lock task allows only this app and the phone dialer, so Call Shop and 112 keep working. */
    fun prepareLockTask(c: Context) {
        if (!isOwner(c)) return
        try {
            val dialer = (c.getSystemService(Context.TELECOM_SERVICE) as TelecomManager).defaultDialerPackage
            val pkgs = listOfNotNull(c.packageName, dialer).toTypedArray()
            dpm(c).setLockTaskPackages(admin(c), pkgs)
            if (Build.VERSION.SDK_INT >= 28) dpm(c).setLockTaskFeatures(admin(c), DevicePolicyManager.LOCK_TASK_FEATURE_NONE)
        } catch (_: Exception) { }
    }

    /** Called only after the customer accepted the consent screen. */
    fun grantPermissions(c: Context) {
        if (!isOwner(c)) return
        val list = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= 29) list.add(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) list.add(Manifest.permission.POST_NOTIFICATIONS)
        for (p in list) try {
            dpm(c).setPermissionGrantState(admin(c), c.packageName, p, DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED)
        } catch (_: Exception) { }
    }

    /** Decommission: remove all restrictions and give the phone back to the customer. */
    @Suppress("DEPRECATION")
    fun release(c: Context) {
        if (!isOwner(c)) return
        val d = dpm(c)
        val a = admin(c)
        // Remove every policy this DPC applied before relinquishing ownership.
        d.setUninstallBlocked(a, c.packageName, false)
        d.clearUserRestriction(a, UserManager.DISALLOW_FACTORY_RESET)
        d.clearUserRestriction(a, UserManager.DISALLOW_SAFE_BOOT)
        d.setLockTaskPackages(a, emptyArray())
        if (Build.VERSION.SDK_INT >= 28) {
            d.setLockTaskFeatures(a, DevicePolicyManager.LOCK_TASK_FEATURE_NONE)
        }
        d.clearDeviceOwnerApp(c.packageName)
        if (d.isDeviceOwnerApp(c.packageName)) {
            throw IllegalStateException("Android did not release Device Owner")
        }
    }
}
