@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
package com.airlinks.app.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airlinks.app.*
import org.json.JSONObject
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import java.time.Duration
import java.time.LocalDateTime
import kotlin.math.abs

const val OLT_IP = "10.20.30.200"
@Composable fun Network(vm: Vm) {
    val r = vm.router; val d = vm.dash; val dev = vm.me?.onuSee == true
    Column {
        Bar("Network", if (vm.live) "Updating by itself" else if (vm.onuAt.isNotEmpty()) "ONUs checked ${time(vm.onuAt)?.let { dur(it, nowPk()) + " ago" } ?: ""}" else " ", beside = if (vm.live) ({ LiveTag() }) else null) { IcoBtn("renew", "Refresh") { vm.refresh() } }
        Page(pull = { vm.refresh() }, busy = vm.loading, wide = 760.dp) {
            StaleNote(vm)
            val on = r?.state == "on"; val off = r?.state == "off"; var log by remember { mutableStateOf(false) }
            Card(pad = PaddingValues(18.dp, 15.dp), onClick = if (r != null) ({ log = true }) else null) { Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Badge(icon = "router", tone = if (on) 1 else if (off) 3 else 4, size = 50.dp)
                Column(Modifier.weight(1f)) { T(if (on) "Router online" else if (off) "Router offline" else "Router status unknown", size = 17, w = 800, color = if (on) pal.ok else if (off) pal.bad else pal.ink)
                    Sub(when { r == null -> "No answer yet"; off -> time(r.seen)?.let { "No signal since ${at(it)}" } ?: ""; r.fast && r.cpu.isNotEmpty() -> "CPU ${r.cpu}%, on for ${r.uptime}"; on && vm.live -> "Answering now"; on -> "Last signal ${durS(r.age)} ago"; else -> "Waiting for the first signal" }) }
                if (on) Column(horizontalAlignment = Alignment.End) { T("${r!!.connected}", size = 19, w = 800); Sub("connected") }
            } }
            if (d != null) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { listOf(Triple("Online", d.online, "online"), Triple("Offline", d.offline, "offline"), Triple("Suspended", d.active.count { it.suspended }, "suspended")).forEach { (t, n, k) -> Card(Modifier.weight(1f), 20.dp, onClick = { vm.filter = k; vm.goTab("customers") }, pad = PaddingValues(14.dp, 12.dp)) { T("$n", size = 23, w = 800, color = when (k) { "online" -> pal.ok; "offline" -> pal.bad; else -> pal.warn }, max = 1); Fit(t, 13, 500, pal.mut, Modifier.offset(x = (-3).dp)) } } }
            if (dev) {
                cuts(vm.onus, 12).forEach { Notice("${it.count} ONUs went offline together on PON ${it.pon} at ${clock(it.at)}. Possible fiber cut or no power there.", 3, "alert", "View") { vm.open("onus", "p${it.pon}") } }
                if (vm.onus.isNotEmpty()) Card { vm.onus.groupBy { it.pon }.toSortedMap().entries.forEachIndexed { i, (p, l) -> if (i > 0) Line(); val n = l.count { it.online }; val f = n.toFloat() / l.size; val bad = f < .75f
                    Column(Modifier.fillMaxWidth().clickable { vm.open("onus", "p$p") }.padding(horizontal = 18.dp, vertical = 14.dp), Arrangement.spacedBy(9.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { T("PON $p", Modifier.weight(1f), w = 700); T("$n online", w = 700, color = if (bad) pal.bad else pal.ok); Sub("of ${l.size}") }
                        Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(pal.sink)) { Box(Modifier.fillMaxHeight().fillMaxWidth(f).clip(CircleShape).background(if (bad) Color(0xFFF04452) else Color(0xFF2BB673))) }
                    } } }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Btn("All ONUs", Modifier.weight(1f), "onu") { vm.open("onus") }; if (vm.me?.can("devices") == true) Btn("Open OLT", Modifier.weight(1f), "router", 4) { vm.go(Scr("device", OLT_IP, "OLT management")) } }
                val low = vm.onus.filter { it.online && it.level == 2 }.sortedBy { it.rx }
                if (low.isNotEmpty()) { H2("Very low signal"); Card { low.take(6).forEachIndexed { i, o -> if (i > 0) Line(); OnuRow(vm, o) }; if (low.size > 6) { Line(); Box(Modifier.fillMaxWidth().clickable { vm.open("onus", "low") }.padding(15.dp), Alignment.Center) { T("Show all ${low.size}", w = 700, color = pal.btx) } } } }
            }
            if (log && r != null) Sheet("Router outages", { log = false }) { Card { if (r.events.isEmpty()) Empty("None recorded yet", "Outages show here with their time and length.") else r.events.forEachIndexed { i, (a, b) -> if (i > 0) Line(); val s = time(a); val e = time(b); if (s != null && e != null) Item(dur(s, e), span(s, e), "router", tone = 3) } } }
        }
    }
}
fun onuName(vm: Vm, o: Onu) = vm.customer(o.ppp)?.name ?: o.name.ifEmpty { o.ppp.ifEmpty { "Not linked" } }
@Composable fun OnuRow(vm: Vm, o: Onu) = Item(onuName(vm, o), "PON ${o.pon} / ${o.no}" + (o.dist?.let { ", ${nf(it)} m" } ?: "") + (if (!o.online) time(o.offSince)?.let { ", off since ${at(it)}" } ?: "" else ""), "onu", ppp = o.ppp, tone = if (!o.online) 3 else o.level.let { if (it == 2) 3 else if (it == 1) 2 else if (it == 0) 1 else 4 }, subMax = 3, onClick = if (o.ppp.isNotEmpty()) ({ vm.open("signal", o.ppp) }) else null) {
    if (!o.online) Tag("Offline", 3) else { T(o.rx?.let { db(it) } ?: "—", w = 800, color = when (o.level) { 2 -> pal.bad; 1 -> pal.warn; 0 -> pal.ok; else -> pal.mut }); Sub("dBm") } }
/** Every ONU with a search. [solo]: the only page of an "ONU signal only" account */
@Composable fun Onus(vm: Vm, arg: String, solo: Boolean = false) {
    var f by rememberSaveable { mutableStateOf(if (arg == "low") "low" else "all") }; var pon by rememberSaveable { mutableStateOf(if (arg.startsWith("p")) arg.drop(1).toIntOrNull() ?: 0 else 0) }; var q by rememberSaveable { mutableStateOf("") }; var out by remember { mutableStateOf(false) }
    val rev = vm.rev; val base = vm.onus.filter { (pon == 0 || it.pon == pon) && it.matches(q, onuName(vm, it)) }; val T1 = listOf("all" to "All", "off" to "Offline", "low" to "Low signal", "free" to "Not linked")
    val ok: (String, Onu) -> Boolean = { k, o -> when (k) { "off" -> !o.online; "low" -> o.online && o.level >= 1; "free" -> o.ppp.isEmpty(); else -> true } }
    val l = base.filter { ok(f, it) }.sortedWith(if (f == "low") compareBy { it.rx } else if (f == "off") compareByDescending { it.offSince } else compareBy<Onu> { it.pon }.thenBy { it.no })
    val st = androidx.compose.foundation.lazy.rememberLazyListState(); LaunchedEffect(f, pon, q) { st.scrollToItem(0) }
    Column {
        if (solo) Bar("ONU signal", vm.me?.name ?: "", beside = if (vm.live) ({ LiveTag() }) else null) { IcoBtn("gear", "Settings") { vm.open("settings") }; IcoBtn("out", "Log out") { out = true } }
        else Bar("ONUs", "${base.count { it.online }} of ${base.size} online" + if (pon > 0) ", PON $pon" else "", { vm.back() }) { IcoBtn("renew", "Refresh") { vm.refresh() } }
        Column(Modifier.widthIn(max = 760.dp).fillMaxWidth().align(Alignment.CenterHorizontally).then(if (solo) Modifier.imePadding() else Modifier)) {
            Box(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 11.dp)) { Search(q, "Full name or PPP name") { q = it } }
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), Arrangement.spacedBy(8.dp)) { T1.forEach { (k, t) -> val n = base.count { ok(k, it) }; if (n > 0 || k == "all" || k == f) Chip(t, f == k, n, when (k) { "off" -> 3; "low" -> 2; else -> 4 }) { f = k } } }
            val pons = vm.onus.map { it.pon }.distinct().sorted(); if (pons.size > 1) Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 9.dp), Arrangement.spacedBy(8.dp)) { Chip("All PONs", pon == 0) { pon = 0 }; pons.forEach { p -> Chip("PON $p", pon == p) { pon = p } } }
            Spacer(Modifier.height(11.dp))
            Pull(vm.loading, { vm.refresh() }, Modifier.weight(1f)) { LazyColumn(Modifier.fillMaxSize(), st, PaddingValues(start = 20.dp, end = 20.dp, bottom = 26.dp + endPad())) {
                if (solo) item { Column(Modifier.padding(bottom = if (vm.error.isNotEmpty() || Updater.waiting) 11.dp else 0.dp), Arrangement.spacedBy(9.dp)) { UpdateNote(vm); if (vm.error.isNotEmpty()) Notice(vm.error, if (vm.stale) 2 else 3, action = "Retry") { vm.refresh() } } }
                if (l.isEmpty()) item { if (vm.onus.isEmpty() && vm.loading) Loading("Loading the ONUs") else Card { Empty("No ONU found", if (q.isNotEmpty()) "Check the spelling, or search by the PPP name." else "Nothing matches this list.") } }
                itemsIndexed(l, { _, o -> o.mac }) { _, o -> Card(Modifier.padding(bottom = 9.dp), 16.dp) { OnuRow(vm, o) } }
                if (q.isNotEmpty() && l.isNotEmpty()) item { Sub("${plural(l.size, "ONU")} found", Modifier.fillMaxWidth().padding(6.dp), align = TextAlign.Center) }
            } }
        } }
    if (out) LogOut(vm) { out = false }
}

@Composable fun SignalScreen(vm: Vm, ppp: String) {
    val c = vm.customer(ppp); val d = vm.detail(ppp); var days by rememberSaveable { mutableStateOf("7") }; var all by rememberSaveable { mutableStateOf(false) }; val x = LocalContext.current
    LaunchedEffect(ppp) { if (d.onu == null) vm.loadDetail(ppp) }
    val j = d.onu; val o = j?.optJSONObject("onu")?.let { Onu(it) }
    Column { Bar(c?.name ?: o?.name?.ifEmpty { null } ?: vm.onus.firstOrNull { it.ppp.equals(ppp, true) }?.name?.ifEmpty { null } ?: ppp, ppp + (o?.let { ", PON ${it.pon} / ${it.no}" } ?: ""), { vm.back() }) { if (c != null && c.phone.isNotEmpty()) IcoBtn("phone", "Call customer") { dial(x, c.phone) } }
        Page(pull = { vm.loadDetail(ppp) }, busy = d.busy && j != null) {
            if (j == null) { if (d.busy) Loading("Loading the signal") else Card { Empty("No signal data", "The ONU could not be loaded. Pull down to try again.") }; return@Page }
            if (o == null) { Card { Empty("No ONU linked", "This customer is not linked to an ONU yet.") }; return@Page }
            val s = remember(j, days) { Signal(j, days.toLong()) }
            Row(verticalAlignment = Alignment.Bottom) { Column(Modifier.weight(1f)) { Sub(if (o.online) "Signal now" else "Last signal"); T((o.rx?.let { db(it) } ?: "—") + " dBm", size = 34, w = 800, max = 1, color = when { !o.online -> pal.mut; o.level == 2 -> pal.bad; o.level == 1 -> pal.warn; else -> pal.ok }) }
                Tag(if (!o.online) "Offline" else LVL.getOrElse(o.level) { "No reading" }, if (!o.online || o.level == 2) 3 else if (o.level == 1) 2 else 1) }
            Seg(listOf("1" to "24 hours", "7" to "7 days", "30" to "30 days"), days) { days = it; all = false }
            Card(pad = PaddingValues(12.dp, 12.dp)) { Chart(s) }
            H2("What happened and when")
            Card { if (s.events.isEmpty()) Empty("Steady", "No outage and no signal change of 2 dB or more.")
                (if (all) s.events else s.events.take(8)).forEachIndexed { i, e -> if (i > 0) Line(); when (e.kind) {
                    0 -> Item((if (e.open) "Offline now, " else "ONU offline, ") + dur(e.a, e.b), if (e.open) "Since ${at(e.a)}" else span(e.a, e.b), "onu", tone = 3)
                    1 -> Item("No reading, ${dur(e.a, e.b)}", span(e.a, e.b), "clock", tone = 4)
                    else -> { val bad = e.to < e.from; Item("${if (bad) "Dropped" else "Improved"} ${String.format(java.util.Locale.US, "%.1f", abs(e.to - e.from))} dB to ${db(e.to)}", at(e.a), if (bad) "down" else "up", tone = if (bad) 3 else 1) } } }
                if (!all && s.events.size > 8) { Line(); Box(Modifier.fillMaxWidth().clickable { all = true }.padding(15.dp), Alignment.Center) { T("Show all ${s.events.size}", w = 700, color = pal.btx) } } }
            Card { Facts(listOf("Distance" to (o.dist?.let { "${nf(it)} m" } ?: ""), "Temperature" to (o.temp?.let { "${db(it)} °C" } ?: ""), (if (o.online) "Online for" to o.onSince else "Offline for" to o.offSince).let { (k, v) -> k to (time(v)?.let { dur(it, nowPk()) } ?: "") }, "ONU MAC" to o.mac)) }
        } }
}
@Composable private fun Chart(s: Signal) {
    var pick by remember(s) { mutableStateOf<Float?>(null) }; val tm = rememberTextMeasurer(); val p = pal
    val total = Duration.between(s.start, s.now).seconds.toFloat().coerceAtLeast(1f)
    val pt = pick?.let { f -> val t = s.start.plusSeconds((total * f).toLong()); val sp = s.offs.firstOrNull { !t.isBefore(it.a) && !t.isAfter(it.b) }; val gp = s.gaps.firstOrNull { !t.isBefore(it.a) && !t.isAfter(it.b) }
        when { sp != null -> t to ("Offline ${dur(sp.a, sp.b)}" to if (sp.open) "Since ${at(sp.a)}" else span(sp.a, sp.b)); gp != null -> t to ("No reading" to span(gp.a, gp.b)); else -> s.points.minByOrNull { abs(Duration.between(it.t, t).seconds) }?.let { it.t to ("${db(it.v)} dBm, ${LVL[lvl(it.v)].lowercase()}" to at(it.t)) } } }
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(horizontal = 6.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) { if (pt != null) { Column { T(pt.second.first, w = 800); Sub(pt.second.second) } } else Sub("Touch the graph to see the signal at any time") }
    Canvas(Modifier.fillMaxWidth().height(210.dp).semantics { contentDescription = "Signal graph" }.pointerInput(s) { detectTapGestures { pick = ((it.x - 38.dp.toPx()) / (size.width - 44.dp.toPx())).coerceIn(0f, 1f) } }.pointerInput(s) { detectHorizontalDragGestures { ch, _ -> pick = ((ch.position.x - 38.dp.toPx()) / (size.width - 44.dp.toPx())).coerceIn(0f, 1f) } }) {
        val l = 38.dp.toPx(); val rr = size.width - 6.dp.toPx(); val t = 8.dp.toPx(); val b = size.height - 26.dp.toPx()
        val lo = kotlin.math.floor(minOf(-28.0, s.points.minOfOrNull { it.v } ?: -28.0) - 1).toInt(); val hi = kotlin.math.ceil(maxOf(-22.0, s.points.maxOfOrNull { it.v } ?: -22.0) + 1).toInt()
        fun x(d: LocalDateTime) = l + (rr - l) * (Duration.between(s.start, d).seconds / total).coerceIn(0f, 1f)
        fun y(v: Double) = (t + (b - t) * (hi - v) / (hi - lo)).toFloat()
        val st = TextStyle(fontFamily = Manrope, fontSize = 12.sp, color = p.mut, fontWeight = FontWeight.Medium)
        s.gaps.forEach { drawRect(Color(0x2E7887A5), Offset(x(it.a), t), Size(maxOf(2f, x(it.b) - x(it.a)), b - t)) }
        s.offs.forEach { drawRect(Color(0xFFE11D48).copy(alpha = if (p.dark) .28f else .16f), Offset(x(it.a), t), Size(maxOf(3f, x(it.b) - x(it.a)), b - t)) }
        val step = if (hi - lo > 16) 5 else if (hi - lo > 9) 3 else 2
        for (v in lo..hi) if (v % step == 0) { drawLine(p.line, Offset(l, y(v.toDouble())), Offset(rr, y(v.toDouble()))); val m = tm.measure("$v".replace("-", "−"), st); drawText(m, topLeft = Offset(l - m.size.width - 6.dp.toPx(), y(v.toDouble()) - m.size.height / 2)) }
        val hrs = listOf(1, 2, 3, 4, 6, 12, 24, 48, 72, 120, 168).firstOrNull { total / (it * 3600f) <= size.width / 78.dp.toPx() } ?: 168
        var k = s.start.toLocalDate().atStartOfDay(); var last = -999f
        while (k.isBefore(s.now)) { if (k.isAfter(s.start)) { val xx = x(k); val m = tm.measure(if (k.hour == 0) dShort(k.toString()) else clock(k).replace(":00", ""), st); val lx = xx - m.size.width / 2
            if (lx > last + 8.dp.toPx() && lx > l - 12.dp.toPx() && lx + m.size.width < size.width) { drawLine(p.line, Offset(xx, t), Offset(xx, b), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 8f))); drawText(m, topLeft = Offset(lx, b + 6.dp.toPx())); last = lx + m.size.width } }; k = k.plusHours(hrs.toLong()) }
        drawLine(Color(0xFFDC2626).copy(alpha = .8f), Offset(l, y(-27.0)), Offset(rr, y(-27.0)), 1.2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))
        val path = Path(); val br = s.offs + s.gaps
        s.points.forEachIndexed { i, q -> val o = Offset(x(q.t), y(q.v)); val cut = i == 0 || br.any { it.a < q.t && it.b > s.points[i - 1].t }; val alone = cut && (i == s.points.lastIndex || br.any { it.a < s.points[i + 1].t && it.b > q.t })
            if (cut) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y); if (alone || i == s.points.lastIndex) drawCircle(if (q.v < -27) Color(0xFFDC2626) else p.brand, 4.5.dp.toPx(), o) }
        drawPath(path, p.brand, style = Stroke(2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        pt?.let { (at, _) -> drawLine(p.mut, Offset(x(at), t), Offset(x(at), b), 1.5.dp.toPx()) }
    }
    FlowRow(Modifier.padding(start = 6.dp, top = 4.dp), Arrangement.spacedBy(14.dp)) {
        if (s.offs.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { Box(Modifier.size(14.dp, 10.dp).clip(RoundedCornerShape(3.dp)).background(Color(0x55E11D48))); Sub("ONU offline") }
        if (s.gaps.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { Box(Modifier.size(14.dp, 10.dp).clip(RoundedCornerShape(3.dp)).background(Color(0x557887A5))); Sub("No reading") }
        Sub("Below the red line is very low")
    }
}
