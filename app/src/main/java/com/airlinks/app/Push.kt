package com.airlinks.app

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

/**
 * Instant notifications. The billing server names the Firebase project and the topics this person may hear, so nothing of it is in the app.
 * A message only says "look now" (or gives the router's state); customers and amounts are read from the billing server, never sent through Google.
 */
object Push {
    private fun saved() = Store.readData("push")?.let { runCatching { JSONObject(it) }.getOrNull() }
    val follow: Set<String> get() = saved()?.optJSONArray("watch")?.let { a -> (0 until a.length()).map { a.optString(it).lowercase() }.toSet() } ?: emptySet()
    val on: Boolean get() = saved()?.optBoolean("on") == true && FirebaseMessagingReady
    private var FirebaseMessagingReady = false

    /** At every start of the process, also when a message wakes the closed app */
    fun init(c: Context) { runCatching {
        val g = saved()?.optJSONObject("cfg") ?: return
        val o = FirebaseOptions.Builder().setApiKey(g.str("apiKey")).setApplicationId(g.str("appId")).setProjectId(g.str("projectId")).setGcmSenderId(g.str("senderId")).build()
        FirebaseApp.getApps(c).firstOrNull()?.let { if (it.options == o) { FirebaseMessagingReady = true; return }; it.delete() }
        FirebaseApp.initializeApp(c, o); FirebaseMessagingReady = true
    } }

    /** Asks the server what to listen to; once a day is enough, and at every sign-in */
    suspend fun sync(c: Context, now: Boolean = false) {
        val day = todayPk().toString()
        if (Store.user.isEmpty() || !now && Store.mark("push") == day) return
        val j = runCatching { Api.call("push_info") }.getOrNull() ?: return                     // an older server does not know it
        Store.saveData("push", j.toString()); if (j.optBoolean("on")) Store.setMark("push", day)
        init(c); topics(c)
    }

    /** Listens to what is allowed and switched on, and to nothing else */
    fun topics(c: Context) {
        if (!FirebaseMessagingReady) return
        val a = saved()?.optJSONArray("topics") ?: JSONArray(); val want = (0 until a.length()).map { a.optString(it) }.filter { Store.notify(it.substringBefore('_')) }.toSet()
        val have = Store.pushTopics; Store.pushTopics = want
        runCatching { val m = FirebaseMessaging.getInstance(); (have - want).forEach { m.unsubscribeFromTopic(it) }; (want - have).forEach { m.subscribeToTopic(it) } }
    }
    fun off() {
        val have = Store.pushTopics; Store.pushTopics = emptySet()
        if (FirebaseMessagingReady) runCatching { val m = FirebaseMessaging.getInstance(); have.forEach { m.unsubscribeFromTopic(it) } }
    }

    /** What to do with a message */
    suspend fun take(c: Context, d: Map<String, String>) {
        if (Store.user.isEmpty()) return
        when (d["t"]) {
            "router" -> runCatching { Watch.onRouter(c, Router(JSONObject(d["r"] ?: return))) }
            "look" -> Watch.look(c)
            "ppp" -> Watch.onPpp(c, d["p"] ?: return, d["on"] == "1", d["at"] ?: "")
            "onu" -> Watch.onOnu(c, d)
            "test" -> Watch.test(c)
        }
    }
}

class PushService : FirebaseMessagingService() {
    override fun onMessageReceived(m: RemoteMessage) { runBlocking { withTimeoutOrNull(18_000) { runCatching { Push.take(applicationContext, m.data) } } } }
    override fun onNewToken(t: String) { Store.pushTopics = emptySet(); Push.topics(applicationContext) }
}
