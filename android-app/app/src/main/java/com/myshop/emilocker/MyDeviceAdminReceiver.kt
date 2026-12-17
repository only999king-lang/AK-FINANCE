package com.myshop.emilocker

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.os.PersistableBundle

class MyDeviceAdminReceiver : DeviceAdminReceiver() {
    /** Runs once when the phone is set up via QR as a managed device. No restriction is applied yet: that waits for consent. */
    @Suppress("DEPRECATION")
    override fun onProfileProvisioningComplete(context: Context, intent: Intent) {
        val b = intent.getParcelableExtra<PersistableBundle>(DevicePolicyManager.EXTRA_PROVISIONING_ADMIN_EXTRAS_BUNDLE)
        if (b != null) {
            Store.put(context, "shopId" to (b.getString("s") ?: ""), "customerId" to (b.getString("c") ?: ""), "tokenId" to (b.getString("t") ?: ""))
        }
        Policy.prepareLockTask(context)
        context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
