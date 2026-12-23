package com.nx.livetv

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class Channel(
    val id: String,
    val title: String,
    val category: String,
    val poster: String,
    val url: String,
    val userAgent: String?,
    val referer: String?,
)

data class Catalog(
    val notice: String,
    val categories: List<String>,
    val items: List<Channel>,
)

data class AppVersion(
    val code: Int,
    val name: String,
    val apkUrl: String,
    val message: String,
)

/**
 * GitHub se channels.json aur version.json parhta hai.
 * Pehle GitHub API (ETag ke saath, jaldi update) try hoti hai,
 * fail ho to raw.githubusercontent.com (thora cache hota hai).
 */
class Repo(context: Context) {

    private val prefs = context.getSharedPreferences("catalog", Context.MODE_PRIVATE)

    private fun apiUrl(path: String) =
        "https://api.github.com/repos/${BuildConfig.REPO_SLUG}/contents/$path?ref=${BuildConfig.BRANCH}"

    private fun rawUrl(path: String) =
        "https://raw.githubusercontent.com/${BuildConfig.REPO_SLUG}/${BuildConfig.BRANCH}/$path"

    private class Resp(val code: Int, val body: String?, val etag: String?)

    private fun get(url: String, headers: Map<String, String> = emptyMap()): Resp {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10_000
            c.readTimeout = 15_000
            c.useCaches = false
            c.setRequestProperty("User-Agent", "LiveTV-App")
            headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
            val code = c.responseCode
            val body = if (code == 200) c.inputStream.bufferedReader().use { it.readText() } else null
            return Resp(code, body, c.getHeaderField("ETag"))
        } finally {
            c.disconnect()
        }
    }

    /** Naya text lautata hai, ya null agar file badli nahi. */
    private fun fetchText(path: String): String? {
        val etagKey = "etag_$path"
        val bodyKey = "body_$path"
        val headers = mutableMapOf("Accept" to "application/vnd.github.raw+json")
        prefs.getString(etagKey, null)?.let { headers["If-None-Match"] = it }

        val api = runCatching { get(apiUrl(path), headers) }.getOrNull()
        if (api != null) {
            if (api.code == 304) return null
            if (api.code == 200 && api.body != null) {
                prefs.edit().putString(etagKey, api.etag).apply()
                return if (api.body == prefs.getString(bodyKey, null)) null else api.body
            }
        }
        // API limit khatam ya error -> raw link
        val raw = get(rawUrl(path) + "?t=" + System.currentTimeMillis() / 30_000)
        if (raw.code != 200 || raw.body == null) error("Server se data nahi mila (${raw.code})")
        return if (raw.body == prefs.getString(bodyKey, null)) null else raw.body
    }

    fun cachedCatalog(): Catalog? =
        prefs.getString("body_channels.json", null)?.let { runCatching { parseCatalog(it) }.getOrNull() }

    /** Naya Catalog, ya null agar kuch nahi badla. JSON ghalat ho to exception. */
    fun fetchCatalog(): Catalog? {
        val text = fetchText("channels.json") ?: return null
        val catalog = try {
            parseCatalog(text)
        } catch (e: Exception) {
            error("channels.json mein ghalti hai: ${e.message}")
        }
        prefs.edit().putString("body_channels.json", text).apply()
        return catalog
    }

    fun fetchVersion(): AppVersion? {
        val r = get(rawUrl("version.json") + "?t=" + System.currentTimeMillis() / 60_000)
        if (r.code != 200 || r.body == null) return null
        val o = JSONObject(r.body)
        val code = o.optInt("version_code", 0)
        if (code <= 0) return null
        return AppVersion(
            code = code,
            name = o.optString("version_name"),
            apkUrl = o.optString("apk_url"),
            message = o.optString("message"),
        )
    }

    private fun parseCatalog(text: String): Catalog {
        val o = JSONObject(text)
        val arr = o.optJSONArray("items") ?: JSONArray()
        val items = (0 until arr.length()).mapNotNull { i ->
            val j = arr.getJSONObject(i)
            if (!j.optBoolean("enabled", true)) return@mapNotNull null
            val url = j.optString("url").trim()
            if (url.isEmpty()) return@mapNotNull null
            Channel(
                id = j.optString("id", i.toString()),
                title = j.optString("title", "Channel ${i + 1}"),
                category = j.optString("category", "Other").ifBlank { "Other" },
                poster = j.optString("poster").trim(),
                url = url,
                userAgent = j.optString("user_agent").trim().ifEmpty { null },
                referer = j.optString("referer").trim().ifEmpty { null },
            )
        }
        val cats = o.optJSONArray("categories")?.let { a -> (0 until a.length()).map { a.getString(it) } }
            ?: items.map { it.category }.distinct()
        val usedCats = cats.filter { c -> items.any { it.category == c } } +
            items.map { it.category }.distinct().filter { it !in cats }
        return Catalog(notice = o.optString("notice"), categories = usedCats, items = items)
    }
}
