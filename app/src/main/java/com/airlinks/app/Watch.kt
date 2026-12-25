package com.airlinks.app

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** Every 15 minutes, also when the app is closed: router, line cuts, signal drops, payments and today's expiries. */
class Watch(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result {
        if (Store.user.isEmpty()) return Result.success()
        try {
            if (Store.notify("router")) runCatching { Router(Api.call("router")) }.getOrNull()?.let { r ->
                val was = Store.mark("router")
                if (r.state == "off" && was != "off") say(1, "network", "Router is offline", time(r.seen)?.let { "No signal since ${at(it)}." } ?: "No signal from the main router.", "network")
                if (r.state == "on" && was == "off") say(1, "network", "Router is back online", r.events.firstOrNull()?.let { (a, b) -> val x = time(a); val y = time(b); if (x != null && y != null) "It was offline for ${dur(x, y)}." else null } ?: "The internet is working again.", "network")
                if (r.state == "on" || r.state == "off") Store.setMark("router", r.state)
            }
            val me = Store.readData("me")?.let { runCatching { Me(JSONObject(it)) }.getOrNull() }
            if (me?.can("devices") == true && (Store.notify("cut") || Store.notify("signal"))) runCatching { Api.call("onus").list("onus").map { Onu(it) } }.getOrNull()?.let { l ->
                if (Store.notify("cut")) cuts(l, 2).forEach {
                    val k = "${it.pon}@${it.at.toLocalDate()} ${it.at.hour}"
                    if (Store.mark("cut${it.pon}") != k) { Store.setMark("cut${it.pon}", k); say(10 + it.pon, "network", "${it.count} ONUs offline on PON ${it.pon}", "They went off together at ${clock(it.at)}. Check the line and the power there.", "network") }
                }
                val old = runCatching { JSONObject(Store.readData("rx") ?: "{}") }.getOrDefault(JSONObject()); val new = JSONObject()
                val fell = l.filter { it.online && it.rx != null && it.ppp.isNotEmpty() }.filter { o ->
                    val b = old.optDouble(o.mac); val drop = !b.isNaN() && b - o.rx!! >= 3 && o.rx < -25
                    new.put(o.mac, if (!b.isNaN() && !drop && b > o.rx!!) b - 0.05 else o.rx); drop
                }
                old.keys().forEach { if (!new.has(it)) new.put(it, old.optDouble(it)) }
                Store.saveData("rx", new.toString())
                if (Store.notify("signal")) fell.take(3).forEach { say(it.mac.hashCode(), "network", "Signal dropped to ${db(it.rx!!)} dBm", "${it.ppp}, PON ${it.pon} / ${it.no}. Check the fibre and connectors.", "c:" + it.ppp) }
            }
            runCatching { Updater.fetch() }.getOrNull()?.let { if (Store.mark("version") != "${it.code}") { Store.setMark("version", "${it.code}"); say(4, "billing", "New app version ${it.name}", "Open Airlinks to download and install it.", "update") } }
            val today = todayPk().toString()
            val expire = Store.notify("expiry") && Store.mark("expiry") != today && nowPk().hour >= 9
            val pays = Store.notify("pay") && me?.can("collections") == true
            if (expire || pays) runCatching { Dash(Api.call("dashboard")) }.getOrNull()?.let { d ->
                if (expire) {
                    Store.setMark("expiry", today)
                    val e = d.active.filter { it.owes && it.daysLeft == 0L }
                    if (e.isNotEmpty()) say(2, "billing", plural(e.size, "unpaid connection") + (if (e.size == 1) " expires" else " expire") + " today", e.take(4).joinToString { it.name }, "due")
                }
                if (pays) {
                    val last = Store.mark("pay").toIntOrNull(); val top = d.got.maxOfOrNull { it.p.id } ?: 0
                    if (last != null) d.got.filter { it.p.id > last && it.p.by != Store.user }.sortedBy { it.p.id }.takeLast(5).forEach { say(100000 + it.p.id, "billing", "${rs(it.p.amt)} received", "${it.c.name} paid. Taken by ${d.userName(it.p.by)}.", "c:" + it.c.ppp) }
                    if (top > (last ?: 0)) Store.setMark("pay", "$top")
                }
            }
        } catch (e: Exception) { return Result.success() }
        return Result.success()
    }

    private fun say(id: Int, ch: String, title: String, text: String, go: String) {
        val c = applicationContext
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val i = PendingIntent.getActivity(c, id, Intent(c, MainActivity::class.java).putExtra("go", go).setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(c, ch).setSmallIcon(R.drawable.ic_stat).setColor(0xFF1557E0.toInt()).setContentTitle(title).setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text)).setAutoCancel(true).setContentIntent(i)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setPriority(if (ch == "network") NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT).build()
        NotificationManagerCompat.from(c).notify(id, n)
    }

    companion object {
        fun start(c: Context) {
            val r = PeriodicWorkRequestBuilder<Watch>(15, TimeUnit.MINUTES).setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
            WorkManager.getInstance(c).enqueueUniquePeriodicWork("watch", ExistingPeriodicWorkPolicy.KEEP, r)
        }
        fun stop(c: Context) = WorkManager.getInstance(c).cancelUniqueWork("watch")
    }
}
