package com.myshop.emilocker

import android.content.Context
import androidx.work.*
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.Source
import java.util.concurrent.TimeUnit

/** Every 15 min (Android minimum): offline rule check + server sync + heartbeat. Works even if the service was killed. */
class SyncWorker(c: Context, p: WorkerParameters) : Worker(c, p) {
    override fun doWork(): Result {
        val c = applicationContext
        if (!Store.b(c, "enrolled")) return Result.success()
        Engine.evaluateLock(c)
        try {
            val snap = Tasks.await(Engine.custRef(c).get(Source.SERVER), 30, TimeUnit.SECONDS)
            if (!snap.exists()) Engine.decommission(c)
            else { snap.data?.let { Engine.applyServer(c, it, true) }; Engine.heartbeat(c) }
        } catch (_: Exception) { /* offline or denied: local rules above already ran */ }
        if (!LockService.running) Engine.startService(c)
        return Result.success()
    }

    companion object {
        fun schedule(c: Context) {
            val req = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES).build()
            WorkManager.getInstance(c).enqueueUniquePeriodicWork("emi_sync", ExistingPeriodicWorkPolicy.UPDATE, req)
        }
        fun cancel(c: Context) { WorkManager.getInstance(c).cancelUniqueWork("emi_sync") }
    }
}
