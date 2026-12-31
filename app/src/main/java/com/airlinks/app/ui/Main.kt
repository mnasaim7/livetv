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
import com.airlinks.app.R
import androidx.compose.foundation.layout.WindowInsets
import org.json.JSONObject
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource

val TABS = listOf(Triple("home", "home", "Home"), Triple("customers", "users", "Customers"), Triple("collect", "cash", "Collect"), Triple("network", "air", "Network"), Triple("more", "more", "More"))

@Composable fun Root(vm: Vm, unlock: () -> Unit) {
    Box(Modifier.fillMaxSize().background(pal.bg)) {
        when {
            vm.starting -> { }
            vm.me == null -> { when (vm.stack.lastOrNull()?.id) { "portal" -> Web(vm, vm.stack.last()); "update" -> { BackHandler { vm.back() }; UpdateScreen(vm) }; else -> Login(vm) } }
            vm.locked -> Lock(vm, unlock)
            else -> Shell(vm)
        }
        AnimatedVisibility(vm.starting, enter = EnterTransition.None, exit = fadeOut(tween(320))) { Opening(if (vm.me == null) "Starting" else "Loading your customers") }
        AnimatedVisibility(vm.toast != null, Modifier.align(Alignment.BottomCenter), enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut()) {
            var t by remember { mutableStateOf(vm.toast) }; if (vm.toast != null) t = vm.toast
            t?.let { Box(Modifier.navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 96.dp).widthIn(max = 480.dp).clip(RoundedCornerShape(18.dp)).background(if (it.bad) Color(0xFFB91C34) else Color(0xFF0D1930)).padding(horizontal = 18.dp, vertical = 13.dp)) { T(it.text, w = 700, color = Color.White) } }
        }
    }
}

private val WITH_NAV = listOf("customer", "onus", "signal", "alerts")
@Composable private fun Shell(vm: Vm) {
    val w = LocalConfiguration.current.screenWidthDp; val rail = w >= 600; val two = w >= 900 && vm.tab == "customers"
    val holder = rememberSaveableStateHolder(); val top = vm.stack.lastOrNull()
    BackHandler(top != null || vm.tab != "home") { vm.back() }
    val nav = !rail && (top == null || top.id in WITH_NAV && LocalConfiguration.current.screenHeightDp >= 700) && !WindowInsets.isImeVisible
    Row(Modifier.fillMaxSize().imePadding()) {
        if (rail) Rail(vm)
        Box(Modifier.weight(1f)) {
            CompositionLocalProvider(LocalBottom provides if (nav) 104.dp else 0.dp) { Row(Modifier.fillMaxSize()) {
                if (two) Box(Modifier.weight(.8f)) { holder.SaveableStateProvider("t-customers") { Customers(vm) } }
                Box(Modifier.weight(1f)) {
                    if (two && top == null) Box(Modifier.fillMaxSize(), Alignment.Center) { Empty("Choose a customer", "The details open here.") }
                    else AnimatedContent(Pair(vm.tab, top), transitionSpec = {
                        val deeper = targetState.second != null
                        (fadeIn(tween(180)) + slideInHorizontally(tween(220)) { if (deeper) it / 10 else 0 }) togetherWith fadeOut(tween(110))
                    }, label = "page") { (tab, s) ->
                        holder.SaveableStateProvider(if (s == null) "t-$tab" else "s-${s.id}-${s.arg}") {
                            Box(Modifier.fillMaxSize().background(pal.bg)) { if (s != null) Screen(vm, s) else when (tab) { "customers" -> Customers(vm); "network" -> Network(vm); "more" -> More(vm); else -> Home(vm) } }
                        }
                    }
                }
            } }
            if (nav) Bottom(vm, Modifier.align(Alignment.BottomCenter))
        }
    }
}
/** May this page be opened? The page itself is always there, so the app looks the same for everybody */
private fun open(vm: Vm, s: Scr): Boolean { val me = vm.me ?: return false; val shut = me.onuOnly || s.arg.isNotEmpty() && vm.customer(s.arg)?.part == true
    return when (s.id) { "collect" -> me.can("pay") && !shut; "renew" -> me.can("renew") && !shut; "edit" -> me.can("edit_customer") && !shut; "new" -> me.can("add_customer"); "collections" -> me.can("collections"); "staff", "staffedit" -> me.can("users"); "cash" -> !me.onuOnly; "onus" -> me.onuSee; "device" -> s.arg != OLT_IP || me.can("devices"); else -> true } }
private val TITLES = mapOf("collect" to "Collect payment", "renew" to "Renew", "edit" to "Edit customer", "new" to "Add customer", "collections" to "Collections", "staff" to "Staff accounts", "staffedit" to "Staff accounts", "cash" to "Staff cash", "onus" to "ONUs", "device" to "OLT management")
@Composable private fun Closed(vm: Vm, title: String) = Column { Bar(title, onBack = { vm.back() }); Page { NoAccess() } }
@Composable private fun Screen(vm: Vm, s: Scr) = if (!open(vm, s)) Closed(vm, TITLES[s.id] ?: "Airlinks") else when (s.id) {
    "customer" -> Profile(vm, s.arg)
    "collect" -> if (s.arg.isEmpty()) PickCustomer(vm, "Collect payment", "collect") else Collect(vm, s.arg)
    "renew" -> if (s.arg.isEmpty()) PickCustomer(vm, "Renew", "renew") else Renew(vm, s.arg)
    "signal" -> SignalScreen(vm, s.arg)
    "alerts" -> Alerts(vm)
    "onus" -> Onus(vm, s.arg)
    "new" -> NewCustomer(vm)
    "edit" -> EditCustomer(vm, s.arg)
    "collections" -> Collections(vm)
    "cash" -> StaffCash(vm)
    "staff" -> Staff(vm)
    "staffedit" -> StaffEdit(vm, s.arg)
    "settings" -> Settings(vm)
    "update" -> UpdateScreen(vm)
    "portal", "device" -> Web(vm, s)
    "map" -> LiveMap(vm, s.arg)
    "splash" -> Opening("Loading your customers")
    else -> Home(vm)
}

/** The bottom menu: a bar with a dip, and the round Collect button sits in it */
@Composable private fun Bottom(vm: Vm, m: Modifier) = Box(m.fillMaxWidth()) {
    val fill = pal.card; val edge = pal.line; val under = pal.bg
    Canvas(Modifier.matchParentSize()) {
        val u = 1.dp.toPx(); val w = size.width; val c = w / 2; val y = 28 * u; val r = 24 * u; val h = size.height + 4 * u
        val p = Path().apply {
            moveTo(-2 * u, h); lineTo(-2 * u, y + r); quadraticTo(-2 * u, y, r, y); lineTo(c - 58 * u, y)
            cubicTo(c - 44 * u, y, c - 42 * u, y + 6 * u, c - 39 * u, y + 14 * u)
            cubicTo(c - 31 * u, y + 48 * u, c + 31 * u, y + 48 * u, c + 39 * u, y + 14 * u)
            cubicTo(c + 42 * u, y + 6 * u, c + 44 * u, y, c + 58 * u, y)
            lineTo(w - r, y); quadraticTo(w + 2 * u, y, w + 2 * u, y + r); lineTo(w + 2 * u, h); close()
        }
        drawRect(under, Offset(c - 46 * u, y), Size(92 * u, 44 * u)); drawCircle(under, 36 * u, Offset(c, 30 * u))       // nothing of the list shows around the button
        drawPath(p, fill); drawPath(p, edge, style = Stroke(1.2f * u))
    }
    Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 4.dp, end = 4.dp, top = 30.dp, bottom = 6.dp), verticalAlignment = Alignment.Bottom) {
        TABS.forEach { (id, ic, t) -> val on = vm.tab == id; val pay = id == "collect"
            Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Tab) { if (pay) vm.open("collect") else vm.goTab(id) }.heightIn(min = 62.dp).padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                if (!pay) { Ic(ic, size = 25.dp, tint = if (on) pal.btx else pal.mut); Spacer(Modifier.height(3.dp)) }
                Fit(t, 12, if (on || pay) 800 else 600, if (pay) pal.ink else if (on) pal.btx else pal.mut)
                Box(Modifier.padding(top = 2.dp, bottom = 3.dp).size(5.dp).clip(CircleShape).background(if (on && !pay) pal.btx else Color.Transparent))
            }
        }
    }
    Box(Modifier.align(Alignment.TopCenter).size(60.dp).lift(CircleShape, 8.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFF3B7BFF), Color(0xFF1D4FD8)))).clickable(role = Role.Button, onClickLabel = "Collect payment") { vm.open("collect") }, Alignment.Center) { Ic("cash", size = 28.dp, tint = Color.White) }
}
@Composable private fun Rail(vm: Vm) = Column(Modifier.fillMaxHeight().background(pal.card).statusBarsPadding().navigationBarsPadding().width(96.dp).verticalScroll(rememberScrollState()).padding(vertical = 16.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
    Box(Modifier.size(56.dp).clip(RoundedCornerShape(20.dp)).background(pal.hero), Alignment.Center) { Image(painterResource(R.drawable.ic_stat), null, Modifier.size(36.dp)) }
    Spacer(Modifier.height(4.dp))
    TABS.forEach { (id, ic, t) ->
        val pay = id == "collect"; val on = if (pay) vm.stack.lastOrNull()?.id == "collect" else vm.tab == id
        Column(Modifier.fillMaxWidth().clickable(role = Role.Tab) { if (pay) vm.open("collect") else vm.goTab(id) }.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.size(58.dp, 34.dp).clip(CircleShape).then(if (pay) Modifier.background(pal.hero) else Modifier.background(if (on) pal.soft else Color.Transparent)), Alignment.Center) { Ic(ic, tint = if (pay) Color.White else if (on) pal.btx else pal.mut) }
            T(t, size = 12, w = 700, color = if (on || pay) pal.btx else pal.mut, max = 1)
        }
    }
}

/* ---------- sign in ---------- */
@Composable fun Login(vm: Vm) {
    var u by rememberSaveable { mutableStateOf(Store.user) }; var p by remember { mutableStateOf("") }; var show by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }; var err by remember { mutableStateOf("") }
    val go = { if (!busy) { if (u.isBlank() || p.isEmpty()) err = "Enter your username and password." else { busy = true; err = ""; vm.login(u.trim(), p) { e -> busy = false; err = e ?: "" } } } }
    val cf = LocalConfiguration.current; val side = cf.screenWidthDp >= 700 && cf.screenHeightDp < cf.screenWidthDp
    val form: @Composable ColumnScope.() -> Unit = {
        UpdateNote(vm)
        T("Log in to billing", size = 25, w = 800)
        Field("Username", u, kb = KeyboardType.Ascii, lead = "user") { u = it }
        Field("Password", p, kb = KeyboardType.Password, last = true, lead = "lock", vt = if (show) VisualTransformation.None else PasswordVisualTransformation(), onDone = go,
            trail = { IconButton({ show = !show }) { Ic(if (show) "eyeoff" else "eye", tint = pal.mut, desc = if (show) "Hide password" else "Show password") } }) { p = it }
        Err(err)
        Btn("Log in", busy = busy, onClick = go)
        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { Box(Modifier.weight(1f).height(1.dp).background(pal.line)); Sub("or"); Box(Modifier.weight(1f).height(1.dp).background(pal.line)) }
        Btn("Sign in", icon = "globe", tone = 4) { vm.open("portal") }
    }
    if (side) Row(Modifier.fillMaxSize()) {
        Opening("", Modifier.weight(1f))
        Column(Modifier.weight(1f).fillMaxHeight().imePadding().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(28.dp), Arrangement.spacedBy(14.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) { Column(Modifier.widthIn(max = 420.dp), Arrangement.spacedBy(14.dp), content = form) }
    } else Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        LoginTop((cf.screenHeightDp * .41f).coerceIn(180f, 400f))
        Column(Modifier.fillMaxWidth().offset(y = (-30).dp).clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)).background(pal.bg), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 460.dp).padding(start = 24.dp, end = 24.dp, top = 26.dp).navigationBarsPadding(), Arrangement.spacedBy(14.dp), content = form)
        }
    }
}
@Composable private fun Lock(vm: Vm, unlock: () -> Unit) {
    LaunchedEffect(Unit) { unlock() }
    Column(Modifier.fillMaxSize().background(pal.hero).statusBarsPadding().navigationBarsPadding().padding(28.dp), Arrangement.spacedBy(26.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        Image(painterResource(R.drawable.logo), "Airlink Network", Modifier.fillMaxWidth(.7f).widthIn(max = 330.dp)); Spacer(Modifier.height(20.dp))
        Column(Modifier.clip(RoundedCornerShape(24.dp)).clickable(role = Role.Button, onClick = unlock).padding(16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
            Box(Modifier.size(76.dp).clip(RoundedCornerShape(27.dp)).background(Color.White.copy(alpha = .18f)), Alignment.Center) { Ic("finger", size = 40.dp, tint = Color.White) }
            T("Unlock", size = 17, w = 800, color = Color.White)
        }
        Box(Modifier.clip(CircleShape).clickable { vm.signOut() }.padding(14.dp)) { T("Use your password", w = 700, color = Color.White) }
    }
}

/* ---------- home ---------- */
@Composable fun Home(vm: Vm) {
    val d = vm.dash; val me = vm.me ?: return; val r = vm.router
    val al = remember(d, vm.onus, r, vm.rev) { alerts(d, vm.onus, r, me) }; val newest = al.firstOrNull()?.at?.toString() ?: ""
    Column {
        val w = LocalConfiguration.current; Bar("Airlinks Network", fullToday(), beside = if (vm.live && w.screenWidthDp * 1f / w.fontScale >= 385) ({ LiveTag() }) else null) {
            IcoBtn("bell", "Notifications", dot = newest.isNotEmpty() && newest > vm.seen) { vm.open("alerts") }
            if (w.screenWidthDp >= 350) IcoBtn("search", "Search customers") { vm.wantSearch = true; vm.goTab("customers") }
        }
        Page(pull = { vm.refresh() }, busy = vm.loading && d != null, wide = 760.dp) {
            UpdateNote(vm); StaleNote(vm)
            if (d == null) { if (vm.error.isEmpty()) Loading("Loading your customers") else Btn("Try again", icon = "renew") { vm.refresh() }; return@Page }
            Hero(vm, d, r)
            if (!me.can("see_amounts") || !me.can("collections")) Card(onClick = { vm.open("collections") }) { Row(Modifier.height(IntrinsicSize.Min).padding(16.dp, 14.dp)) {
                listOf("Collected today", "This month").forEachIndexed { i, t -> if (i > 0) Box(Modifier.padding(horizontal = 10.dp).width(1.dp).fillMaxHeight().background(pal.line)); Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) { Sub(t, max = 1); Shut() } }
            } } else Card(onClick = { vm.open("collections") }) {
                Row(Modifier.height(IntrinsicSize.Min).padding(16.dp, 12.dp)) {
                    val note: @Composable (Int?, String, String) -> Unit = { up, than, other -> if (up == null) Sub(other, max = 1) else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) { val c = if (up < 0) pal.warn else pal.ok; Ic(if (up < 0) "fall" else "trend", tint = c, size = 16.dp); Fit((if (up < 0) "−" else "+") + "${kotlin.math.abs(up)}% $than", 13, 700, c) } }
                    Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
                        Row(Modifier.height(24.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.weight(1f)) { Fit("Collected today", 13, 500, pal.mut, Modifier.offset(x = (-3).dp)) }; Box(Modifier.requiredSize(40.dp).clip(CircleShape).clickable(onClickLabel = "Show or hide amounts") { vm.toggleMoney() }, Alignment.Center) { Ic(if (vm.hide) "eyeoff" else "eye", size = 19.dp, tint = pal.mut, desc = "Show or hide amounts") } }
                        Fit(money(vm, d.gotToday.sumOf { it.p.amt }), 23, 800, pal.ink, Modifier.offset(x = (-3).dp)); note(d.dayUp, "vs yesterday", plural(d.gotToday.size, "payment"))
                    }
                    Box(Modifier.padding(horizontal = 10.dp).width(1.dp).fillMaxHeight().background(pal.line))
                    Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) { Row(Modifier.height(24.dp), verticalAlignment = Alignment.CenterVertically) { Sub("This month", max = 1) }; Fit(money(vm, d.got.sumOf { it.p.amt }), 23, 800, pal.ink, Modifier.offset(x = (-3).dp)); note(d.monthUp, "vs last month", plural(d.got.size, "payment")) }
                }
            }
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
                val q = listOf(Triple("cash", "Collect", Color(0xFF17693F)), Triple("renew", "Renew", pal.brand), Triple("plus", "Add customer", pal.brand), Triple("onu", "ONU signal", Teal))
                q.forEach { (ic, t, c) -> Tile(ic, t, c, Color.White, Modifier.weight(1f), Color.White.copy(alpha = .16f)) { when (ic) { "cash" -> vm.open("collect"); "renew" -> vm.open("renew"); "plus" -> vm.open("new"); else -> vm.open("onus") } } }
            }
            H2("Needs attention")
            Card {
                val def = d.active.filter { it.months >= 2 }; val cut = cuts(vm.onus, 12); val exp = d.active.filter { it.owes && it.daysLeft == 0L }; val low = vm.onus.count { it.online && it.level == 2 }
                var n = 0; val sep: @Composable () -> Unit = { if (n++ > 0) Line() }
                cut.take(2).forEach { sep(); Item("${it.count} ONUs offline on PON ${it.pon}", "Together at ${clock(it.at)}", "onu", tone = 3, arrow = true, onClick = { vm.goTab("network") }) }
                if (def.isNotEmpty()) { sep(); Item(plural(def.size, "customer has", "customers have") + " 2 or more unpaid bills", if (me.can("see_amounts")) money(vm, def.sumOf { it.total }) + " pending" else "", "bill", tone = 3, arrow = true, onClick = { vm.filter = "two"; vm.goTab("customers") }) }
                if (exp.isNotEmpty()) { sep(); Item(plural(exp.size, "unpaid connection") + if (exp.size == 1) " expires today" else " expire today", "Collect before they are cut", "clock", arrow = true, onClick = { vm.filter = "due"; vm.goTab("customers") }) }
                if (low > 0) { sep(); Item(plural(low, "ONU has", "ONUs have") + " very low signal", "Below −27 dBm", "onu", tone = 2, arrow = true, onClick = { vm.open("onus", "low") }) }
                if (n == 0) Empty("All good", "Nothing needs your attention right now.")
            }
        }
    }
}
@Composable fun money(vm: Vm, v: Double) = if (vm.hide) "Rs ••••" else rs(v)
@Composable fun StaleNote(vm: Vm) { if (vm.error.isNotEmpty()) Notice(if (vm.stale) "${vm.error}. Showing the data from ${at(vm.dash?.at ?: "")}." else vm.error, if (vm.stale) 2 else 3, action = "Retry") { vm.refresh() } else if (vm.dash?.warning?.isNotEmpty() == true) Notice("The network did not answer, so names and expiry dates are from the last check. Balances are correct.", 2) }
@Composable private fun Hero(vm: Vm, d: Dash, r: Router?) {
    val off = r?.state == "off"; val all = d.active.size; val s = RoundedCornerShape(20.dp); val part = if (all > 0) d.online.toFloat() / all else 0f
    val cut = if (off) null else cuts(vm.onus, 12).firstOrNull(); val weak = !off && (cut != null || all > 0 && d.live && part < .6f)
    val br = if (off) Brush.linearGradient(listOf(Color(0xFFC93247), Color(0xFF96122A))) else pal.hero; val soft = Color(0xFFE3EBFF); val big = LocalDensity.current.fontScale > 1.25f
    Row(Modifier.fillMaxWidth().lift(s, 10.dp).clip(s).background(br).border(1.dp, Color.White.copy(alpha = .2f), s).clickable(onClickLabel = "Open network") { vm.goTab("network") }.padding(16.dp), Arrangement.spacedBy(15.dp), Alignment.CenterVertically) {
        Box(Modifier.size(if (LocalConfiguration.current.screenWidthDp < 350) 96.dp else if (big) 124.dp else 112.dp).semantics { contentDescription = "${d.online} of $all customers online" }, Alignment.Center) {
            val c = if (off) Color.White else if (weak) Color(0xFFFFA033) else Color(0xFF6BE3A4)
            Canvas(Modifier.fillMaxSize().padding(5.dp)) { val st = Stroke(9.dp.toPx(), cap = StrokeCap.Round); drawCircle(Color.White.copy(alpha = .2f), style = st); if (part > 0f) drawArc(c, -90f, 360f * part, false, Offset.Zero, Size(size.width, size.height), style = st) }
            Column(horizontalAlignment = Alignment.CenterHorizontally) { T("${d.online}", size = 27, w = 800, color = Color.White, max = 1); T("of $all", size = 12, w = 600, color = soft, max = 1, tight = true); if (!big) T("${(part * 100).toInt()}%", size = 12, w = 600, color = soft, max = 1, tight = true) }
        }
        Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
            T("Network status", size = 13, color = soft, max = 1)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Fit(if (off) "Router offline" else if (weak) "Degraded" else if (r?.state == "on") "Online" else "Not known", 21, 800, Color.White, Modifier.weight(1f, false).offset(x = (-3).dp)); Ic(if (off || weak) "alert" else if (r?.state == "on") "check" else "clock", tint = if (weak) Color(0xFFFFB45C) else Color.White) }
            T("${d.online} online, ${d.offline} offline", size = 14, color = Color.White, max = 2)
            if (off) time(r!!.seen)?.let { T("No signal since ${at(it)}", size = 13, color = Color.White) }
            else { T(if (vm.live) "Live, updating now" else time(d.at)?.let { "Checked at ${clock(it)}" } ?: "", size = 13, color = soft, max = 1); if (cut == null && r?.state == "on" && r.fast && r.uptime.isNotEmpty()) T("Router on for ${r.uptime}", size = 13, color = soft, max = 2) }
            if (cut != null) { val q = RoundedCornerShape(9.dp); Row(Modifier.padding(top = 4.dp).clip(q).background(Color(0xFF3D2B12)).border(1.dp, Color(0xFFB8752B), q).padding(horizontal = 9.dp, vertical = 5.dp), Arrangement.spacedBy(5.dp), Alignment.CenterVertically) { Ic("alert", tint = Color(0xFFFFC883), size = 15.dp); Fit("Possible fiber cut, PON ${cut.pon}", 13, 700, Color(0xFFFFC883)) } }
        }
    }
}

/* ---------- notifications ---------- */
@Composable fun Alerts(vm: Vm) {
    val al = remember(vm.dash, vm.onus, vm.router, vm.rev) { alerts(vm.dash, vm.onus, vm.router, vm.me) }
    LaunchedEffect(al) { al.firstOrNull()?.let { vm.markSeen(it.at.toString()) } }
    Column {
        Bar("Notifications", onBack = { vm.back() }) { IcoBtn("gear", "Notification settings") { vm.open("settings") } }
        Page(pull = { vm.refresh() }, busy = vm.loading) {
            StaleNote(vm)
            if (al.isEmpty()) Card { Empty("Nothing new", "Outages, suspended customers, payments and expiries of the last two days show here.") }
            al.groupBy { it.at.toLocalDate() }.forEach { (day, l) ->
                H2(when (day) { todayPk() -> "Today"; todayPk().minusDays(1) -> "Yesterday"; else -> dLong(day) })
                Card { l.forEachIndexed { i, a -> if (i > 0) Line()
                    Item(a.title, a.text, a.icon, tone = a.tone, subMax = 3, onClick = { if (a.ppp.isNotEmpty()) vm.open("customer", a.ppp) else vm.handle(a.go) }) { if (a.go != "due") Sub(clock(a.at)) } } }
            }
        }
    }
}
