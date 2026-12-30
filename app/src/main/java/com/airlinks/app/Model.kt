package com.airlinks.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

val PKT: ZoneId = ZoneId.of("Asia/Karachi")

fun JSONObject.str(k: String): String = if (isNull(k)) "" else optString(k, "")
fun JSONObject.num(k: String): Double = if (isNull(k)) 0.0 else optDouble(k, 0.0).let { if (it.isNaN()) 0.0 else it }
fun JSONObject.numOrNull(k: String): Double? = if (!has(k) || isNull(k)) null else optDouble(k).takeIf { !it.isNaN() }
fun JSONObject.list(k: String): List<JSONObject> = optJSONArray(k)?.objs() ?: emptyList()
fun JSONArray.objs(): List<JSONObject> = (0 until length()).mapNotNull { optJSONObject(it) }
fun JSONArray.arrs(): List<JSONArray> = (0 until length()).mapNotNull { optJSONArray(it) }

/* ---------- text ---------- */
fun nf(n: Double): String = NumberFormat.getIntegerInstance(Locale.US).format(n.roundToLong())
fun rs(n: Double): String = "Rs " + nf(n)
fun db(v: Double): String = String.format(Locale.US, "%.1f", v).replace("-", "−")
fun bytes(b: Double): String {
    if (b < 1) return "0 B"; val u = listOf("B", "KB", "MB", "GB", "TB"); var i = 0; var x = b
    while (x >= 1000 && i < u.lastIndex) { x /= 1000; i++ }
    return (if (i == 0) nf(x) else String.format(Locale.US, if (x >= 100) "%.0f" else if (x >= 10) "%.1f" else "%.2f", x)) + " " + u[i]
}
fun plural(n: Int, one: String, many: String = one + "s") = "$n ${if (n == 1) one else many}"
fun initials(n: String) = n.trim().split(Regex("\\s+")).mapNotNull { it.firstOrNull() }.take(2).joinToString("").uppercase().ifEmpty { "?" }

private val F_SHORT = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
private val F_LONG = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
private val F_CLOCK = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
private val F_FULL = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)
fun day(s: String): LocalDate? = runCatching { LocalDate.parse(s.take(10)) }.getOrNull()?.takeIf { it.year > 2000 }
/** "2026-12-25 09:25:00" and "2026-12-25T09:25:00.000Z" are both Pakistan time in this system */
fun time(s: String): LocalDateTime? = runCatching { LocalDateTime.parse(s.take(19).replace(' ', 'T')) }.getOrNull()?.takeIf { it.year > 2000 }
fun dShort(s: String) = day(s)?.format(F_SHORT) ?: "—"
fun dLong(s: String) = day(s)?.format(F_LONG) ?: "—"
fun dLong(d: LocalDate): String = d.format(F_LONG)
fun clock(t: LocalDateTime): String = t.format(F_CLOCK).lowercase()
fun at(t: LocalDateTime): String = t.format(F_SHORT) + ", " + clock(t)
fun at(s: String): String = time(s)?.let { at(it) } ?: "—"
fun span(a: LocalDateTime, b: LocalDateTime) = at(a) + " to " + if (a.toLocalDate() == b.toLocalDate()) clock(b) else at(b)
fun nowPk(): LocalDateTime = LocalDateTime.now(PKT)
fun todayPk(): LocalDate = LocalDate.now(PKT)
fun fullToday(): String = todayPk().format(F_FULL)
fun dur(a: LocalDateTime, b: LocalDateTime): String = durS(Duration.between(a, b).seconds)
fun durS(sec: Long): String {
    val s = maxOf(0, sec); if (s < 60) return "$s sec"
    val m = (s + 30) / 60; val h = m / 60; val d = h / 24
    return if (m < 60) "$m min" else if (h < 24) "${h}h ${m % 60}m" else "${d}d ${h % 24}h"
}
fun waNumber(p: String): String {
    var d = p.filter { it.isDigit() }; if (d.isEmpty()) return ""
    if (d.startsWith("00")) d = d.drop(2)
    if (d.startsWith("0")) d = "92" + d.drop(1) else if (d.length == 10 && d.startsWith("3")) d = "92$d"
    return d
}

/* ---------- customer ---------- */
class Pay(val id: Int, val amt: Double, val by: String, val at: String, val note: String)
class Bill(val from: String, val to: String, val amt: Double)
class Customer(j: JSONObject) {
    val ppp = j.str("ppp"); val name = j.str("name").ifEmpty { ppp }; val phone = j.str("phone"); val pack = j.str("package")
    val expiry = j.str("expiry"); val loc = j.str("loc"); val off = j.str("acct") == "discontinued"
    val discAt = j.str("disc_at"); val discBy = j.str("disc_by"); val discWhy = j.str("disc_reason"); val frozen = j.num("frozen_balance")
    val note = j.str("fu_note"); val noteDate = j.str("fu_date"); val noteBy = j.str("fu_by"); val lastBy = j.str("last_by")
    var online: Boolean? by mutableStateOf(if (!j.has("online") || j.isNull("online")) null else j.optBoolean("online"))
    val state = j.str("zstate"); val blocked = j.optBoolean("zblocked"); val uptime = j.str("uptime"); val created = j.str("created")
    val mac = j.str("mac"); val onuMac = j.str("onu_mac"); val useDay = j.str("use_day"); val useMonth = j.str("use_month")
    val hasSms = j.has("bill_sms"); val billSms = !hasSms || j.optBoolean("bill_sms", true)
    val price = j.num("price"); val status = j.str("status"); val current = j.num("current_balance"); val arrears = j.num("carry_forward")
    val total = j.num("grand_total"); val months = j.optInt("months_pending"); val advance = j.num("advance")
    val lastPaidAt = j.str("last_paid_at"); val lastPaid = j.num("last_paid_amount"); val from = j.str("cycle_from"); val to = j.str("cycle_to")
    val pays = j.optJSONArray("pays")?.arrs()?.map { Pay(it.optInt(0), it.optDouble(1, 0.0), it.optString(2), it.optString(3), it.optString(4)) } ?: emptyList()
    val bills = j.optJSONArray("bills")?.arrs()?.map { Bill(it.optString(0), it.optString(1), it.optDouble(2, 0.0)) } ?: emptyList()

    /** A customer of a location with partial access: the connection and the ONU, without bills and payments */
    val part = j.optBoolean("part")
    val suspended = state == "suspended" || state == "warning" || state == "inactive"
    val owes = total > 0.009
    val due: String get() = expiry.ifEmpty { to }
    val daysLeft: Long? get() = day(due)?.let { ChronoUnit.DAYS.between(todayPk(), it) }
    fun matches(q: String): Boolean {
        val s = q.trim().lowercase(); if (s.isEmpty()) return true
        if (name.lowercase().contains(s) || ppp.lowercase().contains(s)) return true
        val dg = s.filter { it.isDigit() }
        if (dg.length >= 4 && dg.length == s.count { it != ' ' && it != '-' && it != '+' } && waNumber(phone).contains(if (dg.startsWith("0")) dg.drop(1) else dg)) return true
        val hex = s.filter { it in "0123456789abcdef" }
        return hex.length >= 4 && s.all { it in "0123456789abcdef:-. " } && (hx(mac).contains(hex) || hx(onuMac).contains(hex))
    }
    private fun hx(m: String) = m.lowercase().filter { it in "0123456789abcdef" }
}

class Me(j: JSONObject) {
    val username = j.str("username"); val name = j.str("name"); val role = j.str("role")
    val locations = j.optJSONArray("locations")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()
    private val perms = j.optJSONObject("perms") ?: JSONObject()
    /** This account sees ONU signals and nothing else */
    val onuOnly = j.optBoolean("onu_only")
    /** Locations with partial access. Null: the server does not know them yet */
    val part: List<String>? = j.optJSONArray("part")?.let { a -> (0 until a.length()).map { a.optString(it) } }
    val onuAll get() = can("onu_all") || "all" in locations
    val onuSee get() = onuOnly || can("devices") || can("onu_view") || can("onu_all") || !part.isNullOrEmpty()
    val admin = role != "standard"; val top = role == "superadmin"
    val roleName = if (onuOnly) "ONU signal only" else when (role) { "superadmin" -> "Administrator"; "admin" -> "Admin"; else -> "Collector" }
    fun can(p: String) = perms.optBoolean(p)
}

class Dash(j: JSONObject) {
    val month = j.str("month"); val today = j.str("today"); val at = j.str("generated_at"); val warning = j.str("warning")
    val live = j.optBoolean("net_live")
    val rows = j.list("rows").map { Customer(it) }
    val by = rows.associateBy { it.ppp.lowercase() }
    val users = j.list("users").associate { it.str("username") to it.str("name") }
    val active = rows.filter { !it.off }
    /** Cash of last month up to the same day and time; an older server does not send it */
    val lastGot = j.numOrNull("last_month_got")
    val online get() = active.count { it.online == true }; val offline get() = active.count { it.online == false }
    class Got(val c: Customer, val p: Pay)
    val got: List<Got> = active.flatMap { c -> c.pays.map { Got(c, it) } }.sortedByDescending { it.p.at }
    val gotToday = got.filter { it.p.at.take(10) == today }
    /** Today against yesterday, and this month against last month, each up to the same time of the day. Null = nothing to compare with. */
    val dayUp: Int? get() { val n = time(at) ?: return null; val y = n.minusDays(1); if (y.month != n.month) return null
        return up(gotToday.sumOf { it.p.amt }, got.filter { g -> time(g.p.at)?.let { it.toLocalDate() == y.toLocalDate() && !it.isAfter(y) } == true }.sumOf { it.p.amt }) }
    val monthUp: Int? get() = lastGot?.let { up(got.sumOf { g -> g.p.amt }, it) }
    private fun up(a: Double, b: Double) = if (b < 1) null else ((a - b) * 100 / b).roundToLong().toInt().coerceIn(-100, 999)
    fun userName(u: String) = users[u]?.ifEmpty { u } ?: u
}

class Onu(j: JSONObject) {
    val mac = j.str("mac"); val pon = j.optInt("pon"); val no = j.optInt("onu"); var online by mutableStateOf(j.optBoolean("online"))
    var rx: Double? by mutableStateOf(j.numOrNull("rx")); val temp = j.numOrNull("temp"); val dist = j.numOrNull("distance"); val ppp = j.str("ppp"); val name = j.str("name"); val loc = j.str("loc")
    val onSince = j.str("on_since"); var offSince = j.str("off_since")
    val level get() = lvl(rx)
    /** Full name or PPP name; the MAC works too */
    fun matches(q: String, full: String): Boolean { val s = q.trim().lowercase(); if (s.isEmpty()) return true
        if (full.lowercase().contains(s) || ppp.lowercase().contains(s)) return true
        val h = s.filter { it in "0123456789abcdef" }; return h.length >= 4 && s.all { it in "0123456789abcdef:-. " } && mac.lowercase().filter { it in "0123456789abcdef" }.contains(h) }
}
fun lvl(rx: Double?): Int = if (rx == null) -1 else if (rx < -27) 2 else if (rx < -25) 1 else 0
val LVL = listOf("Good", "Weak", "Very low")

class Router(val j: JSONObject) {
    val state = j.str("state"); val age = j.optLong("age"); val seen = j.str("seen_at"); val fast = j.optBoolean("fast")
    val uptime = j.str("uptime").replace(Regex("(\\d+[wd])(?=\\d)"), "$1 "); val cpu = j.str("cpu"); val connected = j.optInt("connected")
    val events = j.list("events").map { it.str("down_at") to it.str("up_at") }
}

/** Five or more ONUs of one PON that went off within five minutes */
class Cut(val pon: Int, val count: Int, val at: LocalDateTime)
fun cuts(onus: List<Onu>, hours: Long = 24): List<Cut> {
    val from = nowPk().minusHours(hours)
    return onus.filter { !it.online }.groupBy { it.pon }.mapNotNull { (pon, l) ->
        val t = l.mapNotNull { time(it.offSince) }.filter { it.isAfter(from) }.sorted()
        t.indices.map { i -> Cut(pon, t.count { !it.isBefore(t[i]) && !it.isAfter(t[i].plusMinutes(5)) }, t[i]) }.maxByOrNull { it.count }?.takeIf { it.count >= 5 }
    }.sortedByDescending { it.at }
}

/* ---------- signal history (same rules as the panel) ---------- */
class SigPoint(val t: LocalDateTime, val v: Double)
class SigSpan(val a: LocalDateTime, val b: LocalDateTime, val open: Boolean = false)
class SigEvent(val a: LocalDateTime, val b: LocalDateTime, val kind: Int, val from: Double = 0.0, val to: Double = 0.0, val open: Boolean = false)   // 0 offline, 1 no reading, 2 signal
class Signal(j: JSONObject, days: Long) {
    val now: LocalDateTime = nowPk()
    private val all = j.optJSONArray("hist")?.arrs()?.mapNotNull { a -> time(a.optString(0))?.let { SigPoint(it, a.optDouble(1)) } } ?: emptyList()
    private val onu = j.optJSONObject("onu")?.let { Onu(it) }
    val start: LocalDateTime; val points: List<SigPoint>; val offs: List<SigSpan>; val gaps: List<SigSpan>; val events: List<SigEvent>
    init {
        val from = now.minusDays(days)
        var o = j.optJSONArray("off")?.arrs()?.mapNotNull { a -> time(a.optString(0))?.let { s -> val e = if (a.isNull(1)) null else time(a.optString(1)); SigSpan(s, e ?: now, e == null) } } ?: emptyList()
        if (onu != null && !onu.online && o.none { it.open }) time(onu.offSince)?.let { o = o + SigSpan(it, now, true) }
        val g = all.zipWithNext().filter { (a, b) -> Duration.between(a.t, b.t).toMinutes() > 132 && o.none { it.a < b.t && it.b > a.t } }.map { (a, b) -> SigSpan(a.t, b.t) }
        val ev = o.map { SigEvent(it.a, it.b, 0, open = it.open) } + g.map { SigEvent(it.a, it.b, 1) }
        val sig = ArrayList<SigEvent>(); var base = all.firstOrNull()?.v ?: 0.0
        all.forEach { if (abs(it.v - base) >= 2) { sig += SigEvent(it.t, it.t, 2, base, it.v); base = it.v } }
        val first = listOfNotNull(all.firstOrNull()?.t, o.minByOrNull { it.a }?.a).minOrNull() ?: now
        start = maxOf(from, minOf(first, now.minusHours(6)))
        points = all.filter { !it.t.isBefore(start) }
        offs = o.filter { it.b > start }; gaps = g.filter { it.b > start }
        events = (ev + sig).filter { !it.b.isBefore(start) }.sortedWith(compareByDescending<SigEvent> { it.b }.thenByDescending { it.a })
    }
}

/* ---------- alerts ---------- */
class Alert(val icon: String, val tone: Int, val title: String, val text: String, val at: LocalDateTime, val ppp: String = "", val go: String = "")
fun alerts(d: Dash?, onus: List<Onu>, r: Router?, me: Me?, susp: List<JSONObject> = Watch.suspLog()): List<Alert> {
    val out = ArrayList<Alert>(); val now = nowPk(); val from = now.minusDays(2)
    r?.events?.forEach { (dn, up) ->
        val a = time(dn) ?: return@forEach; val b = time(up) ?: return@forEach
        if (b > from) out += Alert("router", 1, "Router is back online", "It was offline for ${dur(a, b)}.", b, go = "network")
        if (a > from) out += Alert("router", 3, "Router went offline", "No signal from the main router.", a, go = "network")
    }
    if (r?.state == "off") time(r.seen)?.let { out += Alert("router", 3, "Router is offline", "No signal for ${dur(it, now)}.", it, go = "network") }
    cuts(onus, 48).forEach { out += Alert("onu", 3, "${it.count} ONUs offline on PON ${it.pon}", "They went off together. Check the line and the power there.", it.at, go = "network") }
    susp.forEach { j -> time(j.str("at"))?.takeIf { it > from }?.let { out += Alert("user", 2, Watch.title(j.str("name"), j.optBoolean("blocked")), j.str("text"), it, j.str("ppp")) } }
    if (d != null) {
        if (me?.can("collections") == true) d.got.filter { (time(it.p.at) ?: from) > from }.take(30).forEach {
            out += Alert("cash", 1, "${rs(it.p.amt)} received", "${it.c.name} paid. Taken by ${d.userName(it.p.by).ifEmpty { "—" }}.", time(it.p.at)!!, it.c.ppp)
        }
        val exp = d.active.filter { it.owes && it.daysLeft == 0L }
        if (exp.isNotEmpty()) out += Alert("clock", 0, plural(exp.size, "unpaid connection") + if (exp.size == 1) " expires today" else " expire today", exp.take(3).joinToString { it.name } + if (exp.size > 3) " and ${exp.size - 3} more" else "", todayPk().atStartOfDay(), go = "due")
    }
    return out.sortedByDescending { it.at }
}
