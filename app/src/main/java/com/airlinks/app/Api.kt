package com.airlinks.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.NoRouteToHostException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException

class ApiError(msg: String, val code: Int = 0, val offline: Boolean = false) : Exception(msg)

/** Talks to the billing system's own api.php, with the same rules and permissions as the panel. */
object Api {
    private val relogin = Mutex()

    suspend fun call(action: String, params: Map<String, String> = emptyMap(), body: JSONObject? = null): JSONObject = withContext(Dispatchers.IO) {
        try { send(action, params, body) }
        catch (e: ApiError) {
            // The server closes old sessions: sign in again quietly. A 401 means nothing was done, so sending again is safe.
            if (e.code != 401 || action == "login" || Store.user.isEmpty() || Store.pass.isEmpty()) throw e
            val stale = Store.cookie
            relogin.withLock { if (Store.cookie == stale) login(Store.user, Store.pass) }
            send(action, params, body)
        }
    }

    suspend fun login(user: String, pass: String): JSONObject = withContext(Dispatchers.IO) {
        val j = send("login", emptyMap(), JSONObject().put("username", user).put("password", pass))
        Store.user = user; Store.pass = pass
        j.getJSONObject("user")
    }

    private fun send(action: String, params: Map<String, String>, body: JSONObject?): JSONObject {
        val q = buildString {
            append(BuildConfig.BASE).append("api.php?action=").append(action)
            params.forEach { (k, v) -> append('&').append(k).append('=').append(URLEncoder.encode(v, "UTF-8")) }
        }
        val c = URL(q).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15000; c.readTimeout = 75000; c.useCaches = false
            c.setRequestProperty("Accept", "application/json")
            c.setRequestProperty("X-Requested-With", "airlinks")
            c.setRequestProperty("User-Agent", "AirlinksApp/${BuildConfig.VERSION_NAME} (Android)")
            Store.cookie.takeIf { it.isNotEmpty() }?.let { c.setRequestProperty("Cookie", it) }
            if (body != null) {
                val b = body.toString().toByteArray()
                c.requestMethod = "POST"; c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.setFixedLengthStreamingMode(b.size)      // the system never repeats such a request by itself, so a payment cannot be saved twice
                c.outputStream.use { it.write(b) }
            }
            val code = c.responseCode
            c.headerFields.entries.filter { it.key.equals("Set-Cookie", true) }.flatMap { it.value }
                .firstOrNull { it.startsWith("ALBILL=") }?.substringBefore(';')
                ?.let { if (it.length > 10 && !it.endsWith("=deleted")) Store.cookie = it }
            val text = (if (code >= 400) c.errorStream else c.inputStream)?.bufferedReader()?.use { it.readText() } ?: ""
            val j = runCatching { JSONObject(text) }.getOrNull() ?: throw ApiError("The server did not answer properly (code $code). Try again in a minute.", code)
            if (!j.optBoolean("success")) throw ApiError(j.str("message").ifEmpty { "Something went wrong (code $code)." }, code)
            return j
        } catch (e: IOException) {
            val never = e is UnknownHostException || e is ConnectException || e is NoRouteToHostException
            throw ApiError(when {
                body == null || action == "login" -> "No internet connection"
                never -> "No internet connection. Nothing was saved."
                else -> "The connection broke before the server answered. Refresh and check this customer before you try again."
            }, offline = true)
        } finally { c.disconnect() }
    }
}
