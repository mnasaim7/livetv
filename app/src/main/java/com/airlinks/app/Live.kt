package com.airlinks.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** While the app is open: who is online, every ONU and the router, as they change. Closed app = no connection, no battery. */
class Live(private val vm: Vm) {
    private var url = ""; private var q = ""; private var until = 0L; private var who = ""
    @Volatile private var con: HttpURLConnection? = null

    suspend fun run() {
        var wait = 2_000L
        while (true) {
            if (vm.me == null || !vm.visible) { delay(700); continue }
            try {
                link(); val t = System.currentTimeMillis()
                withContext(Dispatchers.IO) { listen() }
                if (System.currentTimeMillis() - t > 20_000) wait = 2_000
            } catch (e: ApiError) { if (e.code in 400..499) wait = 300_000 }          // an older server does not know it
            catch (_: Exception) { }
            vm.quiet(); delay(if (vm.visible) wait else 500); wait = (wait * 2).coerceAtMost(maxOf(30_000, wait))
        }
    }
    private suspend fun link() {
        if (url.isNotEmpty() && who == Store.user && System.currentTimeMillis() < until) return
        val j = Api.call("live_link"); url = j.str("url"); q = j.str("q"); who = Store.user; until = System.currentTimeMillis() + 6 * 3_600_000L
    }
    private suspend fun listen() {
        val c = URL("${url}stream?$q").openConnection() as HttpURLConnection; con = c
        try {
            c.connectTimeout = 10_000; c.readTimeout = 40_000; c.useCaches = false; c.setRequestProperty("Accept", "text/event-stream"); c.setRequestProperty("Accept-Encoding", "identity")
            if (c.responseCode != 200) { url = ""; return }
            c.inputStream.bufferedReader().use { r ->
                while (vm.visible) { val l = r.readLine() ?: break; if (l.startsWith("data: ")) runCatching { JSONObject(l.drop(6)) }.getOrNull()?.let { j -> withContext(Dispatchers.Main) { vm.hear(j) } } }
            }
        } finally { con = null; c.disconnect() }
    }
    /** The app left the screen */
    fun stop() { val c = con ?: return; Thread { runCatching { c.disconnect() } }.start() }

    /** The signal of one ONU at this moment */
    suspend fun onu(mac: String): JSONObject? = withContext(Dispatchers.IO) {
        if (url.isEmpty()) return@withContext null
        val c = URL("${url}onu?$q&m=$mac").openConnection() as HttpURLConnection
        try { c.connectTimeout = 6_000; c.readTimeout = 10_000; if (c.responseCode == 200) JSONObject(c.inputStream.bufferedReader().use { it.readText() }).optJSONObject("onu") else null }
        catch (_: Exception) { null } finally { c.disconnect() }
    }
}
