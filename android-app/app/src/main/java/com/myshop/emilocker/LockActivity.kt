package com.myshop.emilocker

import android.app.Activity
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.*
import androidx.core.app.NotificationCompat

/** Kiosk reminder screen. Call shop and 112 always work. In lock-task mode (Device Owner) back/home/recents are blocked. */
class LockActivity : Activity() {
    companion object {
        @Volatile var current: LockActivity? = null
        fun start(c: Context) {
            val i = Intent(c, LockActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            try { c.startActivity(i) } catch (_: Exception) {
                Engine.channel(c)
                val pi = PendingIntent.getActivity(c, 0, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                val n = NotificationCompat.Builder(c, Engine.CH).setSmallIcon(android.R.drawable.ic_lock_idle_lock)
                    .setContentTitle(c.getString(R.string.lock_title)).setContentText(c.getString(R.string.lock_note))
                    .setFullScreenIntent(pi, true).setContentIntent(pi).setPriority(NotificationCompat.PRIORITY_HIGH).build()
                (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(9, n)
            }
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.parseColor("#7C1D14")); setPadding(dp(20), dp(40), dp(20), dp(20)); gravity = Gravity.CENTER_HORIZONTAL }
        fun tv(t: String, sp: Float, bold: Boolean = false) = TextView(this).apply { text = t; textSize = sp; setTextColor(Color.WHITE); gravity = Gravity.CENTER; if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD); setPadding(0, dp(6), 0, dp(6)) }
        fun btn(t: String, a: () -> Unit) = Button(this).apply { text = t; setOnClickListener { a() }; minimumHeight = dp(52) }
        root.addView(tv(getString(R.string.lock_title), 26f, true))
        root.addView(tv(Store.s(this, "name"), 20f))
        root.addView(tv("₹" + "%,.2f".format(Store.l(this, "dueAmount") / 100.0), 30f, true))
        root.addView(tv(getString(R.string.lock_note), 15f))
        root.addView(btn(getString(R.string.pay_upi)) { payUpi() })
        root.addView(btn(getString(R.string.call_shop)) { dial(Store.s(this, "supportPhone")) })
        root.addView(btn(getString(R.string.emergency)) { dial("112") })
        val pin = EditText(this).apply { hint = getString(R.string.pin_hint); inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD; setHintTextColor(Color.LTGRAY); setTextColor(Color.WHITE) }
        val msg = tv("", 14f)
        root.addView(pin)
        root.addView(btn(getString(R.string.pin_verify)) { verify(pin.text.toString(), msg) })
        root.addView(msg)
        setContentView(ScrollView(this).apply { setBackgroundColor(Color.parseColor("#7C1D14")); addView(root, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)) })
    }

    override fun onResume() {
        super.onResume(); current = this
        if (Policy.isOwner(this)) try { startLockTask() } catch (_: Exception) { }
    }

    override fun onDestroy() { if (current === this) current = null; super.onDestroy() }

    @Deprecated("Back is intentionally disabled while locked")
    override fun onBackPressed() { }

    fun unlock() = runOnUiThread { try { stopLockTask() } catch (_: Exception) { }; finish() }

    private fun dial(n: String) { if (n.isNotBlank()) try { startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$n"))) } catch (_: Exception) { } }

    private fun payUpi() {
        val upi = Store.s(this, "upiId")
        if (upi.isBlank()) { Toast.makeText(this, R.string.no_upi, Toast.LENGTH_LONG).show(); return }
        val amt = "%.2f".format((if (Store.l(this, "overdue") > 0) Store.l(this, "overdue") else Store.l(this, "dueAmount")) / 100.0)
        val u = Uri.parse("upi://pay").buildUpon().appendQueryParameter("pa", upi).appendQueryParameter("pn", Store.s(this, "shopName")).appendQueryParameter("am", amt).appendQueryParameter("cu", "INR").build()
        try { startActivity(Intent(Intent.ACTION_VIEW, u)) } catch (_: Exception) { Toast.makeText(this, R.string.no_upi, Toast.LENGTH_LONG).show() }
    }

    private fun verify(input: String, msg: TextView) {
        val now = System.currentTimeMillis()
        if (now < Store.l(this, "pinLockUntil")) { msg.text = getString(R.string.pin_wait); return }
        val salt = Store.s(this, "pinSalt")
        if (salt.isNotBlank() && Engine.sha256(salt + input.trim()) == Store.s(this, "pinHash")) {
            Store.put(this, "recoveredUntil" to now + 24L * 3600 * 1000, "pinFails" to 0L)
            Engine.pinUsed(this); unlock()
        } else {
            val f = Store.l(this, "pinFails") + 1
            if (f >= 3) { Store.put(this, "pinFails" to 0L, "pinLockUntil" to now + 5L * 60 * 1000); msg.text = getString(R.string.pin_wait) }
            else { Store.put(this, "pinFails" to f); msg.text = getString(R.string.pin_wrong) }
        }
    }
}
