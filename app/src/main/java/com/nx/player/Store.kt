package com.nx.player

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Phone mein saved cheezein: accounts, favorites, resume position, settings. */
class Store(context: Context) {

    private val dir = context.applicationContext.filesDir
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
        get() = prefs.getInt("buffer2", 0) // 0 = Auto
        set(v) { prefs.edit().putInt("buffer2", v).apply() }

    @Suppress("unused")
    private var oldBuffer: Int
        get() = prefs.getInt("buffer", 3000)
        set(v) { prefs.edit().putInt("buffer", v).apply() }

    /** Adaptive (HLS) streams par quality 480p tak rakho - kam data, kam buffering */
    var dataSaver: Boolean
        get() = prefs.getBoolean("datasaver", true)
        set(v) { prefs.edit().putBoolean("datasaver", v).apply() }

    var hardwareDecoding: Boolean
        get() = prefs.getBoolean("hw", true)
        set(v) { prefs.edit().putBoolean("hw", v).apply() }

    var liveHls: Boolean
        get() = prefs.getBoolean("hls", false)
        set(v) { prefs.edit().putBoolean("hls", v).apply() }

    var autoPlayNext: Boolean
        get() = prefs.getBoolean("autonext", true)
        set(v) { prefs.edit().putBoolean("autonext", v).apply() }

    var externalPlayer: Boolean
        get() = prefs.getBoolean("extplayer", false)
        set(v) { prefs.edit().putBoolean("extplayer", v).apply() }

    fun clearHistory(acc: Account) {
        val e = prefs.edit().remove(recentKey(acc))
        prefs.all.keys.filter { it.startsWith("pos_") || it.startsWith("len_") }.forEach { e.remove(it) }
        e.apply()
    }

    // ---------- Poori list ka file cache ----------
    private fun streamFile(acc: Account, kind: Kind) = java.io.File(dir, "list_${acc.key.hashCode()}_${kind.name}.txt")

    fun writeStreams(acc: Account, kind: Kind, list: List<Stream>) {
        val f = streamFile(acc, kind)
        val tmp = java.io.File(dir, f.name + ".tmp")
        tmp.bufferedWriter().use { w ->
            for (s in list) {
                w.write(listOf(s.id, s.name, s.icon, s.categoryId, s.ext, s.rating, s.epgId, s.added.toString())
                    .joinToString(SEP) { it.replace('\n', ' ').replace(SEP, " ") })
                w.write("\n")
            }
        }
        tmp.renameTo(f)
    }

    fun readStreams(acc: Account, kind: Kind): List<Stream>? {
        val f = streamFile(acc, kind)
        if (!f.exists()) return null
        return runCatching {
            val out = ArrayList<Stream>(8192)
            f.bufferedReader().useLines { lines ->
                lines.forEach { line ->
                    val p = line.split(SEP)
                    if (p.size >= 8) out.add(Stream(kind, p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7].toLongOrNull() ?: 0))
                }
            }
            out
        }.getOrNull()
    }

    fun streamsAgeMs(acc: Account, kind: Kind): Long {
        val f = streamFile(acc, kind)
        return if (f.exists()) System.currentTimeMillis() - f.lastModified() else Long.MAX_VALUE
    }

    // ---------- Simple cache (low internet ke liye) ----------
    fun cache(key: String): String? = prefs.getString("cache_$key", null)
    fun putCache(key: String, value: String) { prefs.edit().putString("cache_$key", value).apply() }

    companion object {
        private const val SEP = "\u001F"

        fun catsToJson(c: List<Category>) = JSONArray(c.map { JSONObject().put("id", it.id).put("name", it.name) }).toString()
        fun catsFromJson(s: String): List<Category> {
            val a = JSONArray(s)
            return (0 until a.length()).map { a.getJSONObject(it).let { o -> Category(o.optString("id"), o.optString("name")) } }
        }
    }
}
