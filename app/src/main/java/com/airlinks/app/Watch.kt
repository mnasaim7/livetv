package com.airlinks.app

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Alerts, also when the app is closed. The router is checked about every 5 minutes; customers, ONUs and payments every 15.
 * The open app hands its own fresh numbers to onRouter and onDash, so nothing is told twice.
 */
class Watch(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result { runCatching { check(applicationContext, true) }; alarm(applicationContext); return Result.success() }

    companion object {
        private val one = Mutex()
        private val EVERY = if (BuildConfig.QA) 60_000L else 5 * 60_000L

        /** Who is signed in, as the server last said */
        private fun who(): Me? = Store.readData("me")?.let { runCatching { JSONObject(it).let { j -> Me(j.optJSONObject("user") ?: j) } }.getOrNull() }
        /** The server has news about a payment or a suspended customer */
        suspend fun look(c: Context) = one.withLock {
            val me = who()
            if (Store.user.isNotEmpty() && me != null && !me.onuOnly) runCatching { Dash(Api.call("dashboard", PARTS)) }.getOrNull()?.let { onDash(c, it, me) }
        }
        fun test(c: Context) = say(c, 6, "network", "Instant notifications work", "This phone hears about the router, suspended customers and payments at once.", "network")

        suspend fun check(c: Context, all: Boolean) = one.withLock {
            if (Store.user.isEmpty()) return@withLock
            onRouter(c, runCatching { Router(Api.call("router")) }.getOrNull() ?: return@withLock)      // no internet: look again at the next turn
            val now = System.currentTimeMillis(); val last = Store.mark("full").toLongOrNull() ?: 0
            if (!BuildConfig.QA && now - last in 0..(if (all) 4 else 14) * 60_000L) return@withLock
            Store.setMark("full", "$now")
            runCatching { Push.sync(c) }
            val me = who()
            if (me?.onuSee == true && (Store.notify("cut") || Store.notify("signal"))) runCatching { Api.call("onus").list("onus").map { Onu(it) } }.getOrNull()?.let { l ->
                if (Store.notify("cut")) cuts(l, 2).forEach {
                    val k = "${it.pon}@${it.at.toLocalDate()} ${it.at.hour}"
                    if (Store.mark("cut${it.pon}") != k) { Store.setMark("cut${it.pon}", k); say(c, 10 + it.pon, "network", "${it.count} ONUs offline on PON ${it.pon}", "They went off together at ${clock(it.at)}. Check the line and the power there.", "network") }
                }
                val old = runCatching { JSONObject(Store.readData("rx") ?: "{}") }.getOrDefault(JSONObject()); val new = JSONObject()
                val fell = l.filter { it.online && it.rx != null && it.ppp.isNotEmpty() }.filter { o ->
                    val b = old.optDouble(o.mac); val rx = o.rx ?: return@filter false; val drop = !b.isNaN() && b - rx >= 3 && rx < -25
                    new.put(o.mac, if (!b.isNaN() && !drop && b > rx) b - 0.05 else rx); drop
                }
                old.keys().forEach { if (!new.has(it)) new.put(it, old.optDouble(it)) }
                Store.saveData("rx", new.toString())
                if (Store.notify("signal")) fell.take(3).forEach { say(c, it.mac.hashCode(), "network", "Signal dropped to ${db(it.rx!!)} dBm", "${it.ppp}, PON ${it.pon} / ${it.no}. Check the fibre and connectors.", "c:" + it.ppp) }
            }
            runCatching { Updater.fetch() }.getOrNull()?.let { if (Store.mark("version") != "${it.code}") { Store.setMark("version", "${it.code}"); say(c, 4, "billing", "New app version ${it.name}", "Open Airlinks to download and install it.", "update") } }
            if (me != null && !me.onuOnly) runCatching { Dash(Api.call("dashboard", PARTS)) }.getOrNull()?.let { onDash(c, it, me) }
        }

        /** A customer somebody follows went online or offline */
        fun onPpp(c: Context, ppp: String, on: Boolean, at: String) {
            if (!Store.notify("ppp")) return
            val name = Store.readData("dash")?.let { runCatching { JSONObject(it).list("rows").firstOrNull { r -> r.str("ppp").equals(ppp, true) }?.str("name") }.getOrNull() }.orEmpty().ifEmpty { ppp }
            say(c, 8, "customers", name + if (on) " is online" else " is offline", ppp + (time(at)?.let { ", since ${clock(it)}" } ?: ""), "c:$ppp", time(at), tag = "ppp:" + ppp.lowercase())
        }
        /** News about the OLT, a whole PON or one signal, as the server saw it */
        @Synchronized fun onOnu(c: Context, d: Map<String, String>) {
            val at = time(d["at"] ?: "")
            when (d["k"]) {
                "olt" -> if (Store.notify("cut")) say(c, 9, "network", if (d["on"] == "1") "OLT is back online" else "OLT is not answering", if (d["on"] == "1") "All ONUs are being read again." else "No ONU can be read since ${at?.let { clock(it) } ?: "now"}. Check its power and cable.", "network")
                "cut" -> { val p = d["pon"]?.toIntOrNull() ?: return; val t = at ?: nowPk(); val k = "$p@${t.toLocalDate()} ${t.hour}"
                    if (Store.notify("cut") && Store.mark("cut$p") != k) { Store.setMark("cut$p", k); say(c, 10 + p, "network", "${d["n"]} ONUs offline on PON $p", "They went off together at ${clock(t)}. Check the line and the power there.", "network", t) } }
                "box" -> { val a = d["a"] ?: return; val b = d["b"] ?: return; val id = 1000 + (d["link"]?.toIntOrNull() ?: 0) % 90000; val s = time(d["since"] ?: "")
                    if (Store.notify("cut")) { if (d["on"] == "1") say(c, id, "network", "Wire works again, $a to $b", if (s != null && at != null) "It was off for ${dur(s, at)}, ${span(s, at)}." else "The homes behind it are back.", "map:", at)
                        else say(c, id, "network", "Wire cut, $a to $b", "${d["n"]} homes went off together at ${clock(at ?: nowPk())}. Tap to see the place.", "map:${d["link"]}", at) } }
                "sig" -> { val m = d["m"] ?: return; val rx = d["rx"]?.toDoubleOrNull() ?: return
                    val o = Store.readData("onus")?.let { runCatching { JSONObject(it).list("onus").firstOrNull { x -> x.str("mac") == m } }.getOrNull() }; val ppp = o?.str("ppp") ?: ""
                    runCatching { Store.saveData("rx", JSONObject(Store.readData("rx") ?: "{}").put(m, rx).toString()) }      // the 15-minute look must not tell it again
                    if (Store.notify("signal")) say(c, m.hashCode(), "network", "Signal dropped to ${db(rx)} dBm", (if (ppp.isEmpty()) "" else "$ppp, ") + "PON ${d["pon"]} / ${d["no"]}. Check the fibre and connectors.", if (ppp.isEmpty()) "network" else "c:$ppp") }
            }
        }

        @Synchronized fun onRouter(c: Context, r: Router) {
            if (Store.user.isEmpty() || r.state != "on" && r.state != "off") return
            val was = Store.mark("router"); val old = Store.mark("rup"); val (dn, up) = r.events.firstOrNull() ?: ("" to ""); val a = time(dn); val b = time(up)
            val again = old.isNotEmpty() && up.isNotEmpty() && up > old                                  // an outage has ended since the last look
            if (Store.notify("router")) {
                if (r.state == "off" && (was != "off" || again)) say(c, 1, "network", "Router is offline", time(r.seen)?.let { "No signal since ${at(it)}." } ?: "No signal from the main router.", "network")
                if (r.state == "on" && (was == "off" || was == "on" && again)) {
                    if (was == "on" && a != null) say(c, 1, "network", "Router went offline", "The signal stopped on ${at(a)}.", "network", a)
                    say(c, 5, "network", "Router is back online", if (again && a != null && b != null) "It was offline for ${dur(a, b)}, ${span(a, b)}." else "The internet is working again.", "network")
                }
            }
            Store.setMark("router", r.state); Store.setMark("rup", up.ifEmpty { "-" })
        }

        @Synchronized fun onDash(c: Context, d: Dash, me: Me?) {
            if (Store.user.isEmpty()) return
            suspended(c, d)
            val today = todayPk().toString()
            if (Store.notify("expiry") && Store.mark("expiry") != today && nowPk().hour >= 9) {
                Store.setMark("expiry", today)
                val e = d.active.filter { it.owes && it.daysLeft == 0L }
                if (e.isNotEmpty()) say(c, 2, "billing", plural(e.size, "unpaid connection") + (if (e.size == 1) " expires" else " expire") + " today", e.take(4).joinToString { it.name }, "due")
            }
            if (Store.notify("pay") && me?.can("collections") == true) {
                val last = Store.mark("pay").toIntOrNull(); val top = d.got.maxOfOrNull { it.p.id } ?: 0
                if (last != null) d.got.filter { it.p.id > last && it.p.by != Store.user }.sortedBy { it.p.id }.takeLast(5).forEach { say(c, 100000 + it.p.id, "billing", "${rs(it.p.amt)} received", "${it.c.name} paid. Taken by ${d.userName(it.p.by)}.", "c:" + it.c.ppp) }
                if (last == null || top > last) Store.setMark("pay", "$top")
            }
        }

        /** One notification for every customer whose internet was closed since the last look */
        private fun suspended(c: Context, d: Dash) {
            if (!d.live) return                                                                             // the network did not answer: nothing is known
            val old = Store.readData("susp")?.let { runCatching { JSONObject(it) }.getOrNull() }; val new = JSONObject(); val fresh = ArrayList<Customer>()
            d.active.forEach { x -> val k = x.ppp.lowercase()
                if (x.state.isEmpty()) { if (old?.has(k) == true) new.put(k, 1) }
                else if (x.suspended || x.blocked) { new.put(k, 1); if (old != null && !old.has(k)) fresh += x }
                else if (old?.has(k) == true) NotificationManagerCompat.from(c).cancel(k, SUSP) }
            Store.saveData("susp", new.toString())
            if (fresh.isEmpty()) return
            val now = nowPk(); val log = JSONArray()
            fresh.forEach { log.put(JSONObject().put("ppp", it.ppp).put("name", it.name).put("text", why(it)).put("blocked", it.blocked).put("at", now.toString())) }
            suspLog().filter { (time(it.str("at")) ?: now).isAfter(now.minusDays(2)) }.take(400).forEach { log.put(it) }
            Store.saveData("susplog", log.toString())
            if (!Store.notify("susp")) return
            fresh.take(22).forEach { say(c, SUSP, "customers", title(it.name, it.blocked), why(it), "c:" + it.ppp, tag = it.ppp.lowercase(), group = "susp") }      // a phone shows about 25 of one app; the summary and the app list name the rest
            if (fresh.size > 1) say(c, SUSP + 1, "customers", plural(fresh.size, "customer") + " suspended", fresh.joinToString("\n") { "${it.name}, ${it.ppp}" }, "susp", group = "susp", summary = true)
        }
        private const val SUSP = 7
        fun title(name: String, blocked: Boolean) = name + if (blocked) " is blocked" else " is suspended"
        private fun why(x: Customer) = x.ppp + (if (x.blocked) "" else x.daysLeft?.takeIf { it <= 0 }?.let { "\nPackage ended ${dShort(x.due)}" } ?: "") + if (x.owes) "\n${rs(x.total)} pending" else ""
        fun suspLog(): List<JSONObject> = Store.readData("susplog")?.let { runCatching { JSONArray(it).objs() }.getOrNull() } ?: emptyList()

        private fun say(c: Context, id: Int, ch: String, title: String, text: String, go: String, at: LocalDateTime? = null, tag: String? = null, group: String? = null, summary: Boolean = false) {
            if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
            val i = PendingIntent.getActivity(c, if (tag != null) tag.hashCode() else id, Intent(c, MainActivity::class.java).putExtra("go", go).setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val n = NotificationCompat.Builder(c, ch).setSmallIcon(R.drawable.ic_stat).setColor(0xFF1557E0.toInt()).setContentTitle(title).setContentText(text.replace("\n", ", "))
                .setStyle(if (summary) NotificationCompat.InboxStyle().also { s -> text.split("\n").take(6).forEach { l -> s.addLine(l) } } else NotificationCompat.BigTextStyle().bigText(text)).setAutoCancel(true).setContentIntent(i).setShowWhen(true)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setPriority(if (ch == "billing") NotificationCompat.PRIORITY_DEFAULT else NotificationCompat.PRIORITY_HIGH)
            at?.let { n.setWhen(ZonedDateTime.of(it, PKT).toInstant().toEpochMilli()) }
            group?.let { n.setGroup(it).setGroupSummary(summary) }
            runCatching { NotificationManagerCompat.from(c).notify(tag, id, n.build()) }
        }

        fun start(c: Context) {
            val r = PeriodicWorkRequestBuilder<Watch>(15, TimeUnit.MINUTES).setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
            WorkManager.getInstance(c).enqueueUniquePeriodicWork("watch", ExistingPeriodicWorkPolicy.KEEP, r); alarm(c)
        }
        fun stop(c: Context) { WorkManager.getInstance(c).cancelUniqueWork("watch"); Push.off(); mgr(c).cancel(tick(c)); NotificationManagerCompat.from(c).cancelAll() }
        private fun mgr(c: Context) = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        private fun tick(c: Context) = PendingIntent.getBroadcast(c, 9, Intent(c, Tick::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        /** Wakes also a sleeping phone; the phone itself may delay it by some minutes to save battery */
        fun alarm(c: Context) { if (Store.user.isNotEmpty()) mgr(c).setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + EVERY, tick(c)) }
    }
}

class Tick : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val x = c.applicationContext; Watch.alarm(x); val p = goAsync(); val s = CoroutineScope(Dispatchers.IO); val job = s.launch { runCatching { Watch.check(x, false) } }
        s.launch { withTimeoutOrNull(40_000) { job.join() }; p.finish() }
    }
}
