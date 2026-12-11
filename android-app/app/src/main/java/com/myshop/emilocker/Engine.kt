package com.myshop.emilocker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.firebase.firestore.FirebaseFirestore
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Locale

/** All phone-side rules in one place. The server (shop panel) decides; the phone only follows and reports. */
object Engine {
    const val CH = "emi_main"
    private const val OFFLINE_MS = 72L * 3600 * 1000      // offline lock needs 72h without server contact
    private const val ALARM_MS = 2L * 60 * 1000           // alarm always stops by itself
    private var player: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())

    private fun db() = FirebaseFirestore.getInstance()
    fun custRef(c: Context) = db().collection("shops").document(Store.s(c, "shopId"))
        .collection("customers").document(Store.s(c, "customerId"))

    fun channel(c: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(NotificationChannel(CH, "EMI Locker", NotificationManager.IMPORTANCE_DEFAULT))
        }
    }

    fun notify(c: Context, id: Int, text: String) {
        channel(c)
        val n = NotificationCompat.Builder(c, CH).setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(c.getString(R.string.app_name)).setContentText(text).setAutoCancel(true).build()
        try { (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(id, n) } catch (_: Exception) { }
    }

    fun sha256(s: String): String =
        MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    fun startService(c: Context) {
        try { ContextCompat.startForegroundService(c, Intent(c, LockService::class.java)) } catch (_: Exception) { }
    }

    fun startEngine(c: Context) { SyncWorker.schedule(c); startService(c) }

    fun loadShopInfo(c: Context) {
        db().collection("shops").document(Store.s(c, "shopId")).collection("public").document("info").get()
            .addOnSuccessListener { d ->
                Store.put(c, "shopName" to (d.getString("shopName") ?: ""), "supportPhone" to (d.getString("supportPhone") ?: ""), "upiId" to (d.getString("upiId") ?: ""))
            }
    }

    fun heartbeat(c: Context) {
        val bm = c.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        custRef(c).update(mapOf("lastSeen" to System.currentTimeMillis(), "battery" to pct))
    }

    /** fresh=false means data came from the local cache (offline): lock state is applied but "last server contact" is not refreshed. */
    fun applyServer(c: Context, d: Map<String, Any?>, fresh: Boolean) {
        val nextDue = d["nextDueDate"] as? String ?: ""
        Store.put(c,
            "name" to (d["name"] as? String ?: ""),
            "dueAmount" to ((d["dueAmount"] as? Number)?.toLong() ?: 0L),
            "overdue" to ((d["overdueAmount"] as? Number)?.toLong() ?: 0L),
            "nextDue" to nextDue,
            "grace" to ((d["graceDays"] as? Number)?.toLong() ?: 0L),
            "isLocked" to (d["isLocked"] == true),
            "pinSalt" to (d["pinSalt"] as? String ?: ""),
            "pinHash" to (d["pinHash"] as? String ?: ""))
        if (fresh) Store.put(c, "lastSyncWall" to System.currentTimeMillis())
        Policy.setProtection(c, nextDue != "DONE")
        evaluateLock(c)
        if (!fresh) return
        val alarmOn = d["playAlarm"] == true
        if (alarmOn && !Store.b(c, "alarmHandled")) { Store.put(c, "alarmHandled" to true); alarm(c, true) }
        if (!alarmOn) { Store.put(c, "alarmHandled" to false); alarm(c, false) }
        if (d["requestLocation"] == true) locate(c)
    }

    /** Lock only when: the shop locked it, or (overdue per last server data AND 72h with no server contact AND clock looks sane). */
    fun evaluateLock(c: Context) {
        val now = System.currentTimeMillis()
        val recovered = now < Store.l(c, "recoveredUntil")
        val should = Store.b(c, "enrolled") && !recovered && (Store.b(c, "isLocked") || offlineOverdue(c, now))
        if (should) { if (LockActivity.current == null) LockActivity.start(c) } else LockActivity.current?.unlock()
    }

    private fun offlineOverdue(c: Context, now: Long): Boolean {
        val last = Store.l(c, "lastSyncWall")
        if (last == 0L) return false
        if (now < last) return false                       // clock moved back: cannot trust time, do NOT lock
        if (now - last < OFFLINE_MS) return false          // never lock just because network is missing for a short time
        val next = Store.s(c, "nextDue")
        if (next.isEmpty() || next == "DONE") return false
        val overdueNow = Store.l(c, "overdue") > 0 || try {
            val due = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(next)!!.time + (Store.l(c, "grace") + 1) * 86400000L
            now > due
        } catch (_: Exception) { false }
        return overdueNow
    }

    fun alarm(c: Context, on: Boolean) {
        handler.post {
            player?.let { try { it.stop(); it.release() } catch (_: Exception) { } }
            player = null
            handler.removeCallbacksAndMessages(null)
            if (!on) return@post
            try {
                val am = c.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                am.setStreamVolume(AudioManager.STREAM_ALARM, am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0)
                val mp = MediaPlayer()
                mp.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                mp.setDataSource(c, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))
                mp.isLooping = true; mp.prepare(); mp.start(); player = mp
                notify(c, 2, c.getString(R.string.alarm_note))
                handler.postDelayed({ alarm(c, false) }, ALARM_MS)
                custRef(c).update("alarmAck", System.currentTimeMillis())
            } catch (_: Exception) { }
        }
    }

    /** One-time location, only on shop request. Permission was given at consent. The customer is told every time. */
    fun locate(c: Context) {
        val ok = c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!ok) { custRef(c).update("requestLocation", false); return }
        try {
            LocationServices.getFusedLocationProviderClient(c).getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener { l ->
                    val upd = HashMap<String, Any?>()
                    upd["requestLocation"] = false
                    if (l != null) {
                        upd["location"] = mapOf("lat" to l.latitude, "lng" to l.longitude, "acc" to l.accuracy.toDouble(), "time" to System.currentTimeMillis())
                        notify(c, 3, c.getString(R.string.loc_sent))
                    }
                    custRef(c).update(upd)
                }
                .addOnFailureListener { custRef(c).update("requestLocation", false) }
        } catch (_: SecurityException) { custRef(c).update("requestLocation", false) }
    }

    fun pinUsed(c: Context) { custRef(c).update("lockAck", "pin_used_" + System.currentTimeMillis()) }

    /** Shop deleted this customer (loan closed / returned): remove everything and free the phone. */
    fun decommission(c: Context) {
        alarm(c, false)
        Policy.release(c)
        SyncWorker.cancel(c)
        LockActivity.current?.unlock()
        c.stopService(Intent(c, LockService::class.java))
        Store.clear(c)
        notify(c, 4, "EMI Locker removed. This phone is no longer managed.")
    }
}
