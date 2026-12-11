package com.myshop.emilocker

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.Intent
import android.os.Bundle

/** Answers the Android setup wizard. Required for Android 9+ managed-device provisioning. */
class ProvisioningActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        when (intent?.action) {
            "android.app.action.GET_PROVISIONING_MODE" -> {
                val r = Intent().putExtra("android.app.extra.PROVISIONING_MODE", 1) // 1 = fully managed device
                setResult(RESULT_OK, r)
            }
            DevicePolicyManager.ACTION_ADMIN_POLICY_COMPLIANCE -> {
                setResult(RESULT_OK)
                startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            else -> setResult(RESULT_CANCELED)
        }
        finish()
    }
}
