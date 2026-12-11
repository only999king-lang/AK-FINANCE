package com.myshop.emilocker

import android.Manifest
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.google.firebase.firestore.ListenerRegistration

/** Visible foreground service with a permanent notification. Listens to this customer's record only. */
class LockService : Service() {
    companion object { @Volatile var running = false }
    private var reg: ListenerRegistration? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        running = true
        Engine.channel(this)
        val n = NotificationCompat.Builder(this, Engine.CH).setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle(getString(R.string.app_name)).setContentText(getString(R.string.svc_note)).setOngoing(true).build()
        var type = 0
        if (Build.VERSION.SDK_INT >= 29) {
            type = ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED)
                type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        }
        try { ServiceCompat.startForeground(this, 1, n, type) } catch (_: Exception) { stopSelf(); return }
        Engine.loadShopInfo(this)
        reg = Engine.custRef(this).addSnapshotListener { snap, err ->
            if (err != null || snap == null) return@addSnapshotListener
            if (!snap.exists()) { if (!snap.metadata.isFromCache) Engine.decommission(this); return@addSnapshotListener }
            val d = snap.data ?: return@addSnapshotListener
            val fresh = !snap.metadata.isFromCache
            Engine.applyServer(this, d, fresh)
            if (fresh) Engine.heartbeat(this)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_STICKY

    override fun onDestroy() { running = false; reg?.remove(); super.onDestroy() }
}
