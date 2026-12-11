package com.myshop.emilocker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (!Store.b(c, "enrolled")) return
        Engine.evaluateLock(c)      // restore lock state from local cache straight after reboot
        SyncWorker.schedule(c)
        Engine.startService(c)      // may be refused by newer Android; the worker is the fallback
    }
}
