package com.nx.player

import android.net.Uri
import android.util.Base64
import android.util.JsonReader
import android.util.JsonToken
import java.io.InputStreamReader
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class Account(
    val name: String,
    val server: String,
    val username: String,
    val password: String,
) {
    val key get() = "$server|$username"

    fun toJson(): JSONObject = JSONObject()
        .put("name", name).put("server", server)
        .put("username", username).put("password", password)

    companion object {
        fun fromJson(o: JSONObject) = Account(
            o.optString("name"), o.optString("server"),
            o.optString("username"), o.optString("password"),
        )
    }
}

data class UserInfo(
    val status: String,
    val expDate: Long?,
    val maxConnections: String,
    val activeConnections: String,
    val isTrial: Boolean,
)

data class Category(val id: String, val name: String)

enum class Kind { LIVE, MOVIE, SERIES }

/** Live channel, movie or series in a list. */
data class Stream(
    val kind: Kind,
    val id: String,
    val name: String,
    val icon: String,
    val categoryId: String,
    val ext: String = "",
    val rating: String = "",
    val epgId: String = "",
    val added: Long = 0,
) {
    val favKey get() = "${kind.name}:$id"

    fun toJson(): JSONObject = JSONObject()
        .put("kind", kind.name).put("id", id).put("name", name).put("icon", icon)
        .put("cat", categoryId).put("ext", ext).put("rating", rating).put("epg", epgId)

    companion object {
        fun fromJson(o: JSONObject) = Stream(
            Kind.valueOf(o.optString("kind", "LIVE")), o.optString("id"), o.optString("name"),
            o.optString("icon"), o.optString("cat"), o.optString("ext"), o.optString("rating"),
            o.optString("epg"),
        )
    }
}

data class MovieInfo(
    val name: String,
    val poster: String,
    val backdrop: String,
    val plot: String,
    val cast: String,
    val director: String,
    val genre: String,
    val release: String,
    val duration: String,
    val rating: String,
    val ext: String,
)

data class Episode(
    val id: String,
    val season: Int,
    val number: Int,
    val title: String,
    val ext: String,
    val image: String,
    val plot: String,
    val duration: String,
)

data class SeriesInfo(
    val name: String,
    val cover: String,
    val backdrop: String,
    val plot: String,
    val cast: String,
    val genre: String,
    val release: String,
    val rating: String,
    val seasons: Map<Int, List<Episode>>,
)

data class EpgEntry(val title: String, val start: Long, val end: Long, val description: String)

class XtreamException(msg: String) : Exception(msg)

/** Xtream Codes player_api.php client. */
class Xtream(val account: Account) {

    private val base = account.server.trimEnd('/')
    private val u = account.username
    private val p = account.password

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun api(action: String?, extra: String = ""): String {
        val url = buildString {
            append("$base/player_api.php?username=${enc(u)}&password=${enc(p)}")
            if (action != null) append("&action=$action")
            append(extra)
        }
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15_000
            c.readTimeout = 60_000
            c.instanceFollowRedirects = true
            c.setRequestProperty("User-Agent", "NXPlayer/1.0")
            c.setRequestProperty("Accept-Encoding", "gzip")
            val code = c.responseCode
            if (code != 200) throw XtreamException("Server error: HTTP $code")
            val input = if ("gzip".equals(c.contentEncoding, true))
                java.util.zip.GZIPInputStream(c.inputStream) else c.inputStream
            return input.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    private fun arr(text: String): JSONArray {
        val t = text.trim()
        return if (t.startsWith("[")) JSONArray(t) else JSONArray()
    }

    fun login(): UserInfo {
        val text = try {
            api(null)
        } catch (e: XtreamException) {
            throw e
        } catch (e: Exception) {
            throw XtreamException("Could not reach the server. Check the URL and your internet.")
        }
        val o = try { JSONObject(text) } catch (e: Exception) {
            throw XtreamException("This does not look like an Xtream server. Check the URL.")
        }
        val ui = o.optJSONObject("user_info") ?: throw XtreamException("Unexpected server response")
        if (ui.optInt("auth", 0) != 1) throw XtreamException("Wrong username or password")
        val status = ui.optString("status", "Active")
        if (!status.equals("Active", true)) throw XtreamException("Account is $status")
        return UserInfo(
            status = status,
            expDate = ui.optString("exp_date").toLongOrNull(),
            maxConnections = ui.optString("max_connections"),
            activeConnections = ui.optString("active_cons"),
            isTrial = ui.optString("is_trial") == "1",
        )
    }

    private fun categories(action: String): List<Category> {
        val a = arr(api(action))
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            Category(o.optString("category_id"), o.optString("category_name"))
        }
    }

    fun liveCategories() = categories("get_live_categories")
    fun vodCategories() = categories("get_vod_categories")
    fun seriesCategories() = categories("get_series_categories")

    /** Connection kholta hai (gzip ke saath). */
    private fun open(action: String): java.io.InputStream {
        val url = "$base/player_api.php?username=${enc(u)}&password=${enc(p)}&action=$action"
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 120_000
        c.setRequestProperty("User-Agent", "NXPlayer/1.0")
        c.setRequestProperty("Accept-Encoding", "gzip")
        val code = c.responseCode
        if (code != 200) { c.disconnect(); throw XtreamException("Server error: HTTP $code") }
        return if ("gzip".equals(c.contentEncoding, true)) java.util.zip.GZIPInputStream(c.inputStream) else c.inputStream
    }

    private fun JsonReader.str(): String = when (peek()) {
        JsonToken.STRING, JsonToken.NUMBER -> nextString()
        JsonToken.BOOLEAN -> nextBoolean().toString()
        JsonToken.NULL -> { nextNull(); "" }
        JsonToken.BEGIN_ARRAY -> {
            // backdrop_path jaisi list: pehla item
            var first = ""
            beginArray()
            while (hasNext()) { val v = str(); if (first.isEmpty()) first = v }
            endArray()
            first
        }
        else -> { skipValue(); "" }
    }

    /**
     * Poori list ek dafa download (live / movies / series), streaming parse
     * taake 70,000+ items par bhi memory na bhar jaye.
     */
    fun fetchAll(kind: Kind): List<Stream> {
        val action = when (kind) {
            Kind.LIVE -> "get_live_streams"
            Kind.MOVIE -> "get_vod_streams"
            Kind.SERIES -> "get_series"
        }
        val out = ArrayList<Stream>(4096)
        JsonReader(InputStreamReader(open(action), Charsets.UTF_8)).use { r ->
            if (r.peek() != JsonToken.BEGIN_ARRAY) return emptyList()
            r.beginArray()
            while (r.hasNext()) {
                if (r.peek() != JsonToken.BEGIN_OBJECT) { r.skipValue(); continue }
                var id = ""; var name = ""; var icon = ""; var cat = ""; var ext = ""
                var rating = ""; var epg = ""; var added = 0L
                r.beginObject()
                while (r.hasNext()) {
                    when (r.nextName()) {
                        "stream_id", "series_id" -> id = r.str()
                        "name" -> name = r.str()
                        "stream_icon", "cover" -> icon = r.str()
                        "category_id" -> cat = r.str()
                        "container_extension" -> ext = r.str()
                        "rating" -> rating = r.str()
                        "epg_channel_id" -> epg = r.str()
                        "added", "last_modified" -> added = r.str().toLongOrNull() ?: added
                        else -> r.skipValue()
                    }
                }
                r.endObject()
                if (id.isNotEmpty()) out.add(Stream(kind, id, name, icon, cat, ext, rating, epg, added))
            }
            r.endArray()
        }
        return out
    }

    private fun firstImage(v: Any?): String = when (v) {
        is JSONArray -> if (v.length() > 0) v.optString(0) else ""
        is String -> v
        else -> ""
    }

    fun movieInfo(s: Stream): MovieInfo {
        val o = JSONObject(api("get_vod_info", "&vod_id=${s.id}"))
        val info = o.optJSONObject("info") ?: JSONObject()
        val data = o.optJSONObject("movie_data") ?: JSONObject()
        return MovieInfo(
            name = data.optString("name").ifBlank { s.name },
            poster = info.optString("movie_image").ifBlank { s.icon },
            backdrop = firstImage(info.opt("backdrop_path")),
            plot = info.optString("plot").ifBlank { info.optString("description") },
            cast = info.optString("cast").ifBlank { info.optString("actors") },
            director = info.optString("director"),
            genre = info.optString("genre"),
            release = info.optString("releasedate").ifBlank { info.optString("release_date") },
            duration = info.optString("duration"),
            rating = info.optString("rating").ifBlank { s.rating },
            ext = data.optString("container_extension").ifBlank { s.ext.ifBlank { "mp4" } },
        )
    }

    fun seriesInfo(s: Stream): SeriesInfo {
        val o = JSONObject(api("get_series_info", "&series_id=${s.id}"))
        val info = o.optJSONObject("info") ?: JSONObject()
        val seasons = sortedMapOf<Int, MutableList<Episode>>()

        fun addEp(e: JSONObject, seasonKey: Int) {
            val ei = e.optJSONObject("info") ?: JSONObject()
            val season = e.optString("season").toIntOrNull() ?: seasonKey
            seasons.getOrPut(season) { mutableListOf() }.add(
                Episode(
                    id = e.optString("id"),
                    season = season,
                    number = e.optString("episode_num").toIntOrNull() ?: 0,
                    title = e.optString("title"),
                    ext = e.optString("container_extension", "mp4").ifBlank { "mp4" },
                    image = ei.optString("movie_image"),
                    plot = ei.optString("plot"),
                    duration = ei.optString("duration"),
                ),
            )
        }

        when (val eps = o.opt("episodes")) {
            is JSONObject -> eps.keys().forEach { k ->
                val list = eps.optJSONArray(k) ?: return@forEach
                for (i in 0 until list.length()) addEp(list.getJSONObject(i), k.toIntOrNull() ?: 0)
            }
            is JSONArray -> for (i in 0 until eps.length()) {
                when (val item = eps.get(i)) {
                    is JSONArray -> for (j in 0 until item.length()) addEp(item.getJSONObject(j), i + 1)
                    is JSONObject -> addEp(item, i + 1)
                }
            }
        }
        seasons.values.forEach { list -> list.sortBy { it.number } }
        return SeriesInfo(
            name = info.optString("name").ifBlank { s.name },
            cover = info.optString("cover").ifBlank { s.icon },
            backdrop = firstImage(info.opt("backdrop_path")),
            plot = info.optString("plot"),
            cast = info.optString("cast"),
            genre = info.optString("genre"),
            release = info.optString("releaseDate").ifBlank { info.optString("release_date") },
            rating = info.optString("rating").ifBlank { s.rating },
            seasons = seasons,
        )
    }

    private fun b64(s: String): String = try {
        String(Base64.decode(s, Base64.DEFAULT), Charsets.UTF_8)
    } catch (e: Exception) { s }

    fun shortEpg(streamId: String, limit: Int = 4): List<EpgEntry> {
        val o = JSONObject(api("get_short_epg", "&stream_id=$streamId&limit=$limit"))
        val a = o.optJSONArray("epg_listings") ?: return emptyList()
        return (0 until a.length()).map {
            val e = a.getJSONObject(it)
            EpgEntry(
                title = b64(e.optString("title")),
                start = e.optString("start_timestamp").toLongOrNull() ?: 0,
                end = e.optString("stop_timestamp").toLongOrNull() ?: 0,
                description = b64(e.optString("description")),
            )
        }
    }

    fun liveUrl(id: String, hls: Boolean) = "$base/live/$u/$p/$id.${if (hls) "m3u8" else "ts"}"
    fun movieUrl(id: String, ext: String) = "$base/movie/$u/$p/$id.$ext"
    fun episodeUrl(id: String, ext: String) = "$base/series/$u/$p/$id.$ext"

    companion object {
        /** "example.com:8080", "http://x/get.php?..." etc. ko saaf base URL banata hai. */
        fun normalizeServer(input: String): String {
            var s = input.trim()
            if (s.isEmpty()) return s
            if (!s.startsWith("http://", true) && !s.startsWith("https://", true)) s = "http://$s"
            val uri = Uri.parse(s)
            val port = if (uri.port > 0) ":${uri.port}" else ""
            return "${uri.scheme}://${uri.host}$port"
        }

        /** M3U/get.php link se username/password nikalta hai. */
        fun parseM3uLink(input: String): Account? {
            val uri = runCatching { Uri.parse(input.trim()) }.getOrNull() ?: return null
            val user = uri.getQueryParameter("username") ?: return null
            val pass = uri.getQueryParameter("password") ?: return null
            if (uri.host.isNullOrBlank()) return null
            return Account(uri.host ?: "", normalizeServer(input), user, pass)
        }
    }
}
