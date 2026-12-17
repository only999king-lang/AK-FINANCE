package com.myshop.emilocker

import android.content.Context

/** Small local cache. Cached data is only for display and offline rules; it is never treated as verified payment. */
object Store {
    private fun p(c: Context) = c.applicationContext.getSharedPreferences("emi_store", Context.MODE_PRIVATE)
    fun s(c: Context, k: String): String = p(c).getString(k, "") ?: ""
    fun l(c: Context, k: String): Long = p(c).getLong(k, 0L)
    fun b(c: Context, k: String): Boolean = p(c).getBoolean(k, false)
    fun put(c: Context, vararg kv: Pair<String, Any?>) {
        val e = p(c).edit()
        for ((k, v) in kv) when (v) {
            is String -> e.putString(k, v)
            is Boolean -> e.putBoolean(k, v)
            is Long -> e.putLong(k, v)
            is Int -> e.putLong(k, v.toLong())
            else -> e.remove(k)
        }
        e.apply()
    }
    fun clear(c: Context) { p(c).edit().clear().apply() }
}
