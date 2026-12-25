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
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as Sys
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import org.json.JSONArray
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/* ---------- app update ---------- */
private fun mb(b: Long) = String.format(Locale.US, "%.1f MB", b / 1e6)
@Composable fun UpdateNote(vm: Vm) { val v = Updater.next; if (v != null && Updater.waiting) Notice(when (Updater.step) { Step.DOWNLOADING -> "Downloading version ${v.name}"; Step.READY -> "Version ${v.name} is ready to install"; else -> "New version ${v.name} is available" }, 0, "down", if (Updater.step == Step.READY) "Install" else "Update") { vm.open("update") } }
@Composable fun UpdateScreen(vm: Vm) {
    val x = LocalContext.current; val u = Updater; val v = u.next
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { if (u.allowed(x)) u.install(x) else u.error = "Allow Airlinks to install apps, then press Install again." }
    val install = { if (u.allowed(x)) u.install(x) else if (Build.VERSION.SDK_INT >= 26) runCatching { ask.launch(Intent(Sys.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + x.packageName))) }.onFailure { u.error = "Open the phone's settings and allow Airlinks to install apps." } }
    LaunchedEffect(Unit) { u.check(false) }
    Column { Bar("App update", "Your version: ${BuildConfig.VERSION_NAME}", { vm.back() })
        Page(wide = 520.dp, bottom = {
            when (u.step) {
                Step.FOUND -> Btn("Download update", icon = "down") { u.download(x) }
                Step.DOWNLOADING -> Btn("Cancel", tone = 4) { u.cancel() }
                Step.READY -> Btn("Install", icon = "check", tone = 1) { install() }
                Step.INSTALLING -> Btn("Installing", tone = 1, busy = true) { }
                else -> Btn("Check again", icon = "renew", tone = 4, busy = u.step == Step.CHECKING) { u.check(false) }
            }
        }) {
            Column(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 6.dp), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
                Box(Modifier.size(84.dp).clip(RoundedCornerShape(29.dp)).background(if (u.step == Step.LATEST) GreenBrush else pal.hero), Alignment.Center) { Ic(if (u.step == Step.LATEST || u.step == Step.READY) "check" else "down", size = 42.dp, tint = Color.White) }
                Spacer(Modifier.height(6.dp))
                T(when (u.step) { Step.CHECKING -> "Checking for updates"; Step.LATEST -> "You have the latest version"; Step.FOUND -> "Version ${v?.name} is available"; Step.DOWNLOADING -> "Downloading version ${v?.name}"; Step.READY -> "Ready to install"; Step.INSTALLING -> "Installing version ${v?.name}"; else -> "App update" }, size = 21, w = 800, align = TextAlign.Center)
                Sub(when (u.step) { Step.FOUND -> "${mb(v?.size ?: 0)}. The download stays inside this app."; Step.READY -> "The file is complete and checked."; Step.INSTALLING -> "The app closes for a few seconds. Open it again when it is done."; Step.LATEST -> "New versions show here and on the home page."; else -> "" }, align = TextAlign.Center)
            }
            if (u.step == Step.DOWNLOADING && v != null) { val f = if (v.size > 0) (u.done.toFloat() / v.size).coerceIn(0f, 1f) else 0f
                Card(pad = PaddingValues(18.dp, 16.dp)) { Row(verticalAlignment = Alignment.Bottom) { T("${(f * 100).toInt()}%", Modifier.weight(1f), 26, 800); Sub("${mb(u.done)} of ${mb(v.size)}") }
                    Spacer(Modifier.height(10.dp)); Box(Modifier.fillMaxWidth().height(12.dp).clip(CircleShape).background(pal.sink)) { Box(Modifier.fillMaxHeight().fillMaxWidth(f).clip(CircleShape).background(pal.hero)) } } }
            Err(u.error)
            if (u.step == Step.READY && !u.allowed(x)) Notice("The first time, Android asks you to allow Airlinks to install apps. Switch it on, then come back.", 0, "lock")
            if (v != null && v.notes.isNotEmpty() && u.step != Step.LATEST) { H2("What is new"); Card(pad = PaddingValues(18.dp, 12.dp)) { v.notes.forEach { Row(Modifier.padding(vertical = 6.dp), Arrangement.spacedBy(10.dp)) { Ic("check", size = 19.dp, tint = pal.ok); T(it, Modifier.weight(1f), w = 600) } } } }
        } }
}

/* ---------- data usage (same numbers and steps as the web panel) ---------- */
private class Use(val t: LocalDateTime, val up: Double, val down: Double) { val all = up + down }
private fun uses(a: JSONArray?): List<Use> = a?.arrs()?.mapNotNull { p -> val s = p.optString(0).replace(' ', 'T'); val f = when { s.length >= 16 -> s.take(16); s.length >= 13 -> s.take(13) + ":00"; s.length >= 10 -> s.take(10) + "T00:00"; s.length >= 7 -> s.take(7) + "-01T00:00"; else -> "" }
    runCatching { Use(LocalDateTime.parse(f), p.optDouble(1, 0.0), p.optDouble(2, 0.0)) }.getOrNull() } ?: emptyList()
private fun f(p: String) = DateTimeFormatter.ofPattern(p, Locale.ENGLISH)
private val MONTH = f("MMM yyyy"); private val MON = f("MMM"); private val HOUR = f("h a")
private fun hour(t: LocalDateTime) = t.format(HOUR).lowercase()

@Composable fun UsageCard(vm: Vm, c: Customer, net: JSONObject?, busy: Boolean) {
    var tab by rememberSaveable { mutableStateOf("history") }; var from by rememberSaveable { mutableStateOf("") }      // "", 2026-12, 2026-12-25 or 2026-12-25T14
    var err by remember { mutableStateOf("") }; var again by remember { mutableIntStateOf(0) }; var cal by remember { mutableStateOf(false) }
    val lvl = when (from.length) { 0 -> 0; 7 -> 1; 10 -> 2; else -> 3 }
    val range = remember(from) { val now = todayPk(); when (lvl) {
        0 -> { val min = now.minusYears(2).withDayOfMonth(1); val st = day(c.created)?.withDayOfMonth(1); "${if (st != null && st > min) st else min} 00:00" to "$now 23:59" }
        1 -> YearMonth.parse(from).let { "${it.atDay(1)} 00:00" to "${it.atEndOfMonth()} 23:59" }
        2 -> "$from 00:00" to "$from 23:59"
        else -> from.replace('T', ' ').let { "$it:00" to "$it:59" } } }
    val key = c.ppp + "|" + range.first + "|" + range.second; val got = vm.usage[key]
    LaunchedEffect(key, tab, again) { if (tab == "history" && got == null) { err = ""; try { vm.usage[key] = Api.call("usage_range", mapOf("ppp" to c.ppp, "from" to range.first, "to" to range.second)) } catch (e: ApiError) { err = e.message ?: "" } } }
    val pts = remember(tab, got, net) { if (tab == "history") uses(got?.optJSONArray("points")) else uses(net?.optJSONObject("usage")?.optJSONArray(if (tab == "live") "live" else tab)) }
    val total = if (tab == "history" && got != null) (got.num("up") + got.num("down")).takeIf { it > 0 } ?: pts.sumOf { it.all } else pts.sumOf { it.all }
    var sel by remember(key, tab) { mutableIntStateOf(-1) }; val p = pts.getOrNull(sel)
    H2("Data usage")
    Seg(listOf("history" to "History", "period" to "This period", "today" to "Today", "live" to "15 min"), tab) { tab = it }
    Card(Modifier.animateContentSize(), pad = PaddingValues(14.dp, 14.dp)) {
        val name: (LocalDateTime) -> String = { t -> when { tab == "period" -> dShort(t.toString()); tab != "history" -> clock(t); lvl == 0 -> t.format(MONTH); lvl == 1 -> dShort(t.toString()); lvl == 2 -> hour(t) + " to " + hour(t.plusHours(1)); else -> clock(t) } }
        if (tab == "history") Row(verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                val crumbs = buildList { add("" to "All time"); if (lvl >= 1) add(from.take(7) to YearMonth.parse(from.take(7)).format(MONTH)); if (lvl >= 2) add(from.take(10) to dShort(from)); if (lvl == 3) add(from to hour(LocalDateTime.parse("$from:00"))) }
                crumbs.forEachIndexed { i, (k, t) -> if (i > 0) Ic("next", size = 14.dp, tint = pal.mut); val on = k == from; Box(Modifier.clip(CircleShape).background(if (on) pal.soft else Color.Transparent).clickable { from = k }.heightIn(min = 36.dp).padding(horizontal = if (on) 12.dp else 6.dp), Alignment.Center) { T(t, size = 13, w = 700, color = pal.btx, max = 1) } }
            }
            Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClickLabel = "Choose a day") { cal = true }.semantics { contentDescription = "Choose a day" }, Alignment.Center) { Ic("date", tint = pal.mut) }
        }
        Row(Modifier.padding(horizontal = 4.dp, vertical = 6.dp).heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Sub(if (p == null) "Total" else name(p.t)); T(bytes(p?.all ?: total), size = 24, w = 800, max = 1) }
            Column(horizontalAlignment = Alignment.End) { Leg(Color(0xFF0EA5E9), "Download ${bytes(p?.down ?: pts.sumOf { it.down })}"); Leg(Color(0xFF8B5CF6), "Upload ${bytes(p?.up ?: pts.sumOf { it.up })}") }
        }
        when {
            tab == "history" && err.isNotEmpty() -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { Err(err); Btn("Try again", icon = "renew", tone = 4) { again++ } }
            (tab == "history" && got == null) || (tab != "history" && net == null && busy) -> Box(Modifier.fillMaxWidth().height(210.dp), Alignment.Center) { Wifi("Loading usage", size = 58.dp) }
            pts.none { it.all > 0 } -> Empty("No usage in this period", if (tab == "history") "Choose another month or day." else "Data shows here when the customer uses the internet.")
            else -> {
                Bars(pts, sel, { t, i -> when { tab == "period" -> dShort(t.toString()); tab != "history" -> clock(t).replace(":00", ""); lvl == 0 -> if (t.monthValue == 1 || i == 0) t.format(MON) + " " + (t.year % 100) else t.format(MON); lvl == 1 -> "${t.dayOfMonth}"; lvl == 2 -> hour(t); else -> clock(t) } }) { sel = it }
                val deeper = tab == "history" && lvl < 3 || tab == "period"
                if (p != null && deeper && p.all > 0) { Spacer(Modifier.height(8.dp)); val day = tab == "period"
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(pal.soft).clickable(role = Role.Button) { val t = p.t; if (day) { tab = "history"; from = t.toLocalDate().toString() } else from = when (lvl) { 0 -> t.toString().take(7); 1 -> t.toString().take(10); else -> t.toString().take(13) } }.padding(12.dp), Alignment.Center) { T(when { day || lvl == 1 -> "See the hours of ${dShort(p.t.toString())}"; lvl == 0 -> "See the days of ${p.t.format(MONTH)}"; else -> "See ${hour(p.t)} in 5-minute steps" }, w = 700, color = pal.btx, align = TextAlign.Center) } }
                else if (sel < 0) Sub(if (deeper) "Touch a bar for its data, then open it for details" else "Touch the graph to see the data at any time", Modifier.fillMaxWidth().padding(top = 6.dp), align = TextAlign.Center)
                if (tab == "history" || tab == "period") { val used = pts.filter { it.all > 0 }; val top = pts.maxBy { it.all }; val unit = if (tab == "period") "day" else listOf("month", "day", "hour", "5 minutes")[lvl]
                    Spacer(Modifier.height(10.dp)); Line(); Row(Modifier.padding(start = 4.dp, end = 4.dp, top = 10.dp), Arrangement.spacedBy(12.dp)) { Column(Modifier.weight(1f)) { Sub("Average per $unit"); T(bytes(total / used.size), w = 700) }; Column(Modifier.weight(1f)) { Sub("Highest $unit"); T("${bytes(top.all)}, ${name(top.t)}", w = 700) } } }
            }
        }
    }
    if (cal) { val st = rememberDatePickerState((from.takeIf { it.length >= 10 }?.let { day(it) } ?: todayPk()).toEpochDay() * 86400000L, selectableDates = object : SelectableDates { override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis / 86400000L <= todayPk().toEpochDay() })
        DatePickerDialog({ cal = false }, { TextButton({ st.selectedDateMillis?.let { from = LocalDate.ofEpochDay(it / 86400000L).toString() }; cal = false }) { T("Show this day", w = 800, color = pal.btx) } }, colors = DatePickerDefaults.colors(containerColor = pal.card)) { DatePicker(st, colors = DatePickerDefaults.colors(containerColor = pal.card)) } }
}
@Composable private fun Leg(c: Color, s: String) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { Box(Modifier.size(9.dp).clip(CircleShape).background(c)); Sub(s, max = 1) }
@Composable private fun Bars(l: List<Use>, sel: Int, label: (LocalDateTime, Int) -> String, on: (Int) -> Unit) {
    val tm = rememberTextMeasurer(); val p = pal; val bars = l.size <= 62; val max = (l.maxOf { if (bars) it.all else maxOf(it.up, it.down) } * 1.08).coerceAtLeast(1.0); val pick by rememberUpdatedState(on)
    Canvas(Modifier.fillMaxWidth().height(200.dp).semantics { contentDescription = "Data usage graph" }
        .pointerInput(l) { val a = 52.dp.toPx(); fun at(x: Float) = ((x - a) / (size.width - a - 4.dp.toPx()) * l.size).toInt().coerceIn(0, l.lastIndex); detectTapGestures { pick(at(it.x)) } }
        .pointerInput(l) { val a = 52.dp.toPx(); fun at(x: Float) = ((x - a) / (size.width - a - 4.dp.toPx()) * l.size).toInt().coerceIn(0, l.lastIndex); detectHorizontalDragGestures { ch, _ -> pick(at(ch.position.x)) } }) {
        val a = 52.dp.toPx(); val r = size.width - 4.dp.toPx(); val t = 8.dp.toPx(); val b = size.height - 24.dp.toPx(); val slot = (r - a) / l.size
        val st = TextStyle(fontFamily = Manrope, fontSize = 11.5.sp, color = p.mut, fontWeight = FontWeight.Medium)
        for (i in 0..2) { val y = b - (b - t) * i / 2; drawLine(p.line, Offset(a, y), Offset(r, y)); val m = tm.measure(bytes(max * i / 2), st, softWrap = false); drawText(m, topLeft = Offset((a - 6.dp.toPx() - m.size.width).coerceAtLeast(0f), y - m.size.height / 2f)) }
        var last = -999f
        l.forEachIndexed { i, u -> val m = tm.measure(label(u.t, i), st, softWrap = false); val x = a + slot * (i + .5f) - m.size.width / 2; if (x >= last + 8.dp.toPx() && x >= a - 14.dp.toPx() && x + m.size.width <= size.width) { drawText(m, topLeft = Offset(x, b + 6.dp.toPx())); last = x + m.size.width } }
        val down = Brush.verticalGradient(listOf(Color(0xFF38BDF8), Color(0xFF0284C7)), t, b)
        if (bars) { val w = (slot * .68f).coerceIn(2f, 30.dp.toPx()); val cr = CornerRadius(minOf(w / 3, 5.dp.toPx()))
            l.forEachIndexed { i, u -> val x = a + slot * (i + .5f) - w / 2; val hd = ((b - t) * u.down / max).toFloat(); val hu = ((b - t) * u.up / max).toFloat(); val al = if (sel < 0 || sel == i) 1f else .38f
                if (hd > 0) drawRoundRect(down, Offset(x, b - hd), Size(w, hd), cr, alpha = al); if (hu > 0) drawRoundRect(Color(0xFF8B5CF6), Offset(x, b - hd - hu), Size(w, hu), cr, alpha = al) }
        } else { fun line(f: (Use) -> Double) = Path().apply { l.forEachIndexed { i, u -> val x = a + slot * (i + .5f); val y = (b - (b - t) * f(u) / max).toFloat(); if (i == 0) moveTo(x, y) else lineTo(x, y) } }
            fun draw(pa: Path, c: Color) { val ar = Path().apply { addPath(pa); lineTo(a + slot * (l.size - .5f), b); lineTo(a + slot * .5f, b); close() }; drawPath(ar, Brush.verticalGradient(listOf(c.copy(alpha = .35f), c.copy(alpha = 0f)), t, b)); drawPath(pa, c, style = Stroke(2.dp.toPx(), join = StrokeJoin.Round)) }
            draw(line { it.down }, Color(0xFF0EA5E9)); draw(line { it.up }, Color(0xFF8B5CF6))
            if (sel in l.indices) { val x = a + slot * (sel + .5f); drawLine(p.mut, Offset(x, t), Offset(x, b), 1.5.dp.toPx()) } }
    }
}
