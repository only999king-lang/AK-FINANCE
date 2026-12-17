package com.myshop.emilocker

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.ViewGroup
import android.widget.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import org.json.JSONObject
import java.text.DateFormat
import java.util.Date

class MainActivity : Activity() {
    private lateinit var root: LinearLayout
    private var agreed = false
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(24), dp(16), dp(24)) }
        setContentView(ScrollView(this).apply { addView(root, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)) })
    }

    override fun onResume() {
        super.onResume()
        render()
        if (Store.b(this, "enrolled")) {
            Engine.startEngine(this)
            Engine.custRef(this).get().addOnSuccessListener { s -> s.data?.let { Engine.applyServer(this, it, !s.metadata.isFromCache); render() } }
        }
    }

    private fun tv(t: String, sp: Float = 16f, bold: Boolean = false) = TextView(this).apply { text = t; textSize = sp; setPadding(0, dp(6), 0, dp(6)); if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD) }
    private fun btn(t: String, a: () -> Unit) = Button(this).apply { text = t; setOnClickListener { a() }; minimumHeight = dp(52) }
    private fun rupees(p: Long) = "₹" + "%,.2f".format(p / 100.0)

    private fun render() {
        root.removeAllViews()
        root.addView(tv(getString(R.string.app_name), 24f, true))
        root.addView(tv(getString(if (Policy.isOwner(this)) R.string.owner_on else R.string.owner_off), 14f))
        root.addView(tv(getString(if (LockService.running) R.string.svc_on else R.string.svc_off), 14f))
        if (Store.b(this, "enrolled")) dashboard() else enroll()
    }

    // ---------- first run: consent + activation ----------
    private fun enroll() {
        if (Store.s(this, "shopId").isBlank() || Store.s(this, "tokenId").isBlank()) {
            val code = EditText(this).apply { hint = getString(R.string.code_hint); inputType = InputType.TYPE_CLASS_TEXT }
            root.addView(code)
            root.addView(btn(getString(R.string.code_save)) {
                try {
                    val j = JSONObject(code.text.toString().trim())
                    val ok = Regex("^[A-Za-z0-9]{10,64}$")
                    val s = j.getString("s"); val c = j.getString("c"); val t = j.getString("t")
                    if (!ok.matches(s) || !ok.matches(c) || !ok.matches(t)) throw IllegalArgumentException()
                    Store.put(this, "shopId" to s, "customerId" to c, "tokenId" to t)
                    Toast.makeText(this, R.string.code_ok, Toast.LENGTH_SHORT).show(); render()
                } catch (_: Exception) { Toast.makeText(this, R.string.err_code, Toast.LENGTH_LONG).show() }
            })
            return
        }
        root.addView(tv(getString(R.string.consent_title), 20f, true))
        root.addView(tv(getString(R.string.consent_body), 15f))
        val cb = CheckBox(this).apply { text = getString(R.string.consent_check); isChecked = agreed }
        val go = btn(getString(R.string.activate)) { askPermissions() }.apply { isEnabled = agreed }
        cb.setOnCheckedChangeListener { _, v -> agreed = v; go.isEnabled = v }
        root.addView(cb); root.addView(go)
    }

    private fun askPermissions() {
        val p = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) p.add(Manifest.permission.POST_NOTIFICATIONS)
        requestPermissions(p.toTypedArray(), 1)   // explained on the consent screen just above; denial is allowed
    }

    @Deprecated("Deprecated in Java")
    override fun onRequestPermissionsResult(rc: Int, perms: Array<out String>, res: IntArray) {
        super.onRequestPermissionsResult(rc, perms, res)
        if (rc == 1) activate()
    }

    private fun activate() {
        if (!agreed) return
        Toast.makeText(this, R.string.activating, Toast.LENGTH_SHORT).show()
        val s = Store.s(this, "shopId"); val c = Store.s(this, "customerId"); val t = Store.s(this, "tokenId")
        FirebaseAuth.getInstance().signInAnonymously().addOnSuccessListener { r ->
            val uid = r.user?.uid ?: return@addOnSuccessListener
            val db = FirebaseFirestore.getInstance(); val b = db.batch()
            b.update(db.document("shops/$s/enroll/$t"), mapOf("claimedBy" to uid, "claimedAt" to FieldValue.serverTimestamp()))
            b.update(db.document("shops/$s/customers/$c"), mapOf("deviceUid" to uid, "enrolledAt" to FieldValue.serverTimestamp(), "agreementAcceptedAt" to FieldValue.serverTimestamp()))
            b.commit().addOnSuccessListener {
                Store.put(this, "enrolled" to true, "acceptedAt" to System.currentTimeMillis())
                Policy.prepareLockTask(this); Policy.grantPermissions(this); Policy.setProtection(this, true)
                Engine.loadShopInfo(this); Engine.startEngine(this); render()
            }.addOnFailureListener { Toast.makeText(this, "Enrollment failed: " + (it.message ?: ""), Toast.LENGTH_LONG).show() }
        }.addOnFailureListener { Toast.makeText(this, "Sign-in failed: " + (it.message ?: ""), Toast.LENGTH_LONG).show() }
    }

    // ---------- customer EMI view ----------
    private fun dashboard() {
        root.addView(tv(getString(R.string.hello, Store.s(this, "name")), 20f, true))
        root.addView(tv(Store.s(this, "shopName"), 15f))
        val due = Store.l(this, "dueAmount"); val next = Store.s(this, "nextDue")
        root.addView(tv(getString(R.string.pending), 14f)); root.addView(tv(rupees(due), 30f, true))
        root.addView(tv(getString(R.string.next_emi) + ": " + (if (next == "DONE") getString(R.string.all_clear) else next), 16f))
        val last = Store.l(this, "lastSyncWall")
        val ts = if (last == 0L) getString(R.string.never) else DateFormat.getDateTimeInstance().format(Date(last))
        root.addView(tv(getString(if (System.currentTimeMillis() - last > 15 * 60000L) R.string.stale else R.string.fresh, ts), 12f))
        root.addView(btn(getString(R.string.pay_upi)) {
            val upi = Store.s(this, "upiId")
            if (upi.isBlank()) Toast.makeText(this, R.string.no_upi, Toast.LENGTH_LONG).show()
            else try {
                val u = Uri.parse("upi://pay").buildUpon().appendQueryParameter("pa", upi).appendQueryParameter("pn", Store.s(this, "shopName"))
                    .appendQueryParameter("am", "%.2f".format(due / 100.0)).appendQueryParameter("cu", "INR").build()
                startActivity(Intent(Intent.ACTION_VIEW, u))
            } catch (_: Exception) { Toast.makeText(this, R.string.no_upi, Toast.LENGTH_LONG).show() }
        })
        root.addView(btn(getString(R.string.call_shop)) { val n = Store.s(this, "supportPhone"); if (n.isNotBlank()) startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$n"))) })
        root.addView(btn(getString(R.string.emergency)) { startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:112"))) })
        root.addView(btn(getString(R.string.refresh)) { onResume() })
        if (Policy.isOwner(this)) {
            root.addView(btn("RELEASE TEST DEVICE / REMOVE EMI LOCKER") {
                AlertDialog.Builder(this)
                    .setTitle("Release this phone?")
                    .setMessage("This removes EMI Locker Device Owner status, factory-reset and safe-boot restrictions, and uninstall protection. Continue only if this test phone is being returned to normal personal use.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("RELEASE PHONE") { _, _ ->
                        try {
                            Engine.decommission(this)
                            Toast.makeText(this, "Device Owner released. You can now uninstall EMI Locker.", Toast.LENGTH_LONG).show()
                            render()
                        } catch (e: Exception) {
                            Toast.makeText(this, "Release failed: ${e.message}", Toast.LENGTH_LONG).show()
                        }
                    }.show()
            })
        }
        root.addView(btn(getString(R.string.view_terms)) { AlertDialog.Builder(this).setMessage(R.string.consent_body).setPositiveButton("OK", null).show() })
    }
}
