package com.nx.player

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Phone mein saved cheezein: accounts, favorites, resume position, settings. */
class Store(context: Context) {

    private val prefs = context.getSharedPreferences("nxplayer", Context.MODE_PRIVATE)

    // ---------- Accounts ----------
    fun accounts(): List<Account> {
        val a = runCatching { JSONArray(prefs.getString("accounts", "[]")) }.getOrElse { JSONArray() }
        return (0 until a.length()).map { Account.fromJson(a.getJSONObject(it)) }
    }

    fun saveAccount(acc: Account) {
        val list = accounts().filter { it.key != acc.key } + acc
        prefs.edit().putString("accounts", JSONArray(list.map { it.toJson() }).toString())
            .putString("current", acc.key).apply()
    }

    fun deleteAccount(acc: Account) {
        val list = accounts().filter { it.key != acc.key }
        prefs.edit().putString("accounts", JSONArray(list.map { it.toJson() }).toString()).apply()
        if (prefs.getString("current", null) == acc.key) prefs.edit().remove("current").apply()
    }

    fun currentAccount(): Account? {
        val key = prefs.getString("current", null) ?: return null
        return accounts().firstOrNull { it.key == key }
    }

    fun setCurrent(acc: Account?) {
        prefs.edit().putString("current", acc?.key).apply()
    }

    // ---------- Favorites (account ke hisaab se) ----------
    private fun favKey(acc: Account) = "fav_${acc.key.hashCode()}"

    fun favorites(acc: Account): List<Stream> {
        val a = runCatching { JSONArray(prefs.getString(favKey(acc), "[]")) }.getOrElse { JSONArray() }
        return (0 until a.length()).mapNotNull { runCatching { Stream.fromJson(a.getJSONObject(it)) }.getOrNull() }
    }

    fun toggleFavorite(acc: Account, s: Stream): Boolean {
        val list = favorites(acc)
        val exists = list.any { it.favKey == s.favKey }
        val newList = if (exists) list.filter { it.favKey != s.favKey } else list + s
        prefs.edit().putString(favKey(acc), JSONArray(newList.map { it.toJson() }).toString()).apply()
        return !exists
    }

    // ---------- Recently watched ----------
    private fun recentKey(acc: Account) = "recent_${acc.key.hashCode()}"

    fun recent(acc: Account): List<Stream> {
        val a = runCatching { JSONArray(prefs.getString(recentKey(acc), "[]")) }.getOrElse { JSONArray() }
        return (0 until a.length()).mapNotNull { runCatching { Stream.fromJson(a.getJSONObject(it)) }.getOrNull() }
    }

    fun addRecent(acc: Account, s: Stream) {
        val list = (listOf(s) + recent(acc).filter { it.favKey != s.favKey }).take(40)
        prefs.edit().putString(recentKey(acc), JSONArray(list.map { it.toJson() }).toString()).apply()
    }

    // ---------- Resume (movie / episode kahan tak dekha) ----------
    fun resumePosition(key: String): Long = prefs.getLong("pos_$key", 0)
    fun resumeLength(key: String): Long = prefs.getLong("len_$key", 0)

    fun saveResume(key: String, pos: Long, length: Long) {
        val e = prefs.edit()
        // Aakhri 3% ya shuru ke 10 sec -> resume ki zaroorat nahi
        if (length > 0 && (pos > length * 0.97 || pos < 10_000)) {
            e.remove("pos_$key").remove("len_$key")
        } else {
            e.putLong("pos_$key", pos).putLong("len_$key", length)
        }
        e.apply()
    }

    // ---------- Settings ----------
    var bufferMs: Int
        get() = prefs.getInt("buffer", 3000)
        set(v) { prefs.edit().putInt("buffer", v).apply() }

    var hardwareDecoding: Boolean
        get() = prefs.getBoolean("hw", true)
        set(v) { prefs.edit().putBoolean("hw", v).apply() }

    var liveHls: Boolean
        get() = prefs.getBoolean("hls", false)
        set(v) { prefs.edit().putBoolean("hls", v).apply() }

    var autoPlayNext: Boolean
        get() = prefs.getBoolean("autonext", true)
        set(v) { prefs.edit().putBoolean("autonext", v).apply() }

    // ---------- Simple cache (low internet ke liye) ----------
    fun cache(key: String): String? = prefs.getString("cache_$key", null)
    fun putCache(key: String, value: String) { prefs.edit().putString("cache_$key", value).apply() }

    companion object {
        fun catsToJson(c: List<Category>) = JSONArray(c.map { JSONObject().put("id", it.id).put("name", it.name) }).toString()
        fun catsFromJson(s: String): List<Category> {
            val a = JSONArray(s)
            return (0 until a.length()).map { a.getJSONObject(it).let { o -> Category(o.optString("id"), o.optString("name")) } }
        }
    }
}
