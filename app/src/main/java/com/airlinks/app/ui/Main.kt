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
import androidx.compose.ui.res.painterResource

val TABS = listOf(Triple("home", "home", "Home"), Triple("customers", "users", "Customers"), Triple("collect", "cash", "Collect"), Triple("network", "onu", "Network"), Triple("more", "more", "More"))

@Composable fun Root(vm: Vm, unlock: () -> Unit) {
    Box(Modifier.fillMaxSize().background(pal.bg)) {
        when {
            vm.me == null -> { when (vm.stack.lastOrNull()?.id) { "portal" -> Web(vm, vm.stack.last()); "update" -> { BackHandler { vm.back() }; UpdateScreen(vm) }; else -> Login(vm) } }
            vm.locked -> Lock(vm, unlock)
            else -> Shell(vm)
        }
        AnimatedVisibility(vm.toast != null, Modifier.align(Alignment.BottomCenter), enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut()) {
            var t by remember { mutableStateOf(vm.toast) }; if (vm.toast != null) t = vm.toast
            t?.let { Box(Modifier.navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 96.dp).widthIn(max = 480.dp).clip(RoundedCornerShape(18.dp)).background(if (it.bad) Color(0xFFB91C34) else Color(0xFF0D1930)).padding(horizontal = 18.dp, vertical = 13.dp)) { T(it.text, w = 700, color = Color.White) } }
        }
    }
}

@Composable private fun Shell(vm: Vm) {
    val w = LocalConfiguration.current.screenWidthDp; val rail = w >= 600; val two = w >= 900 && vm.tab == "customers"
    val holder = rememberSaveableStateHolder(); val top = vm.stack.lastOrNull()
    BackHandler(top != null || vm.tab != "home") { vm.back() }
    val nav = !rail && top == null && !WindowInsets.isImeVisible
    Row(Modifier.fillMaxSize().imePadding()) {
        if (rail) Rail(vm)
        Box(Modifier.weight(1f)) {
            CompositionLocalProvider(LocalBottom provides if (nav) 84.dp else 0.dp) { Row(Modifier.fillMaxSize()) {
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
@Composable private fun Screen(vm: Vm, s: Scr) = when (s.id) {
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
    else -> Home(vm)
}

@Composable private fun Bottom(vm: Vm, m: Modifier) = Box(m.fillMaxWidth()) {
    Box(Modifier.matchParentSize().padding(top = 20.dp).lift(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), 14.dp).clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(pal.card))
    Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 6.dp, end = 6.dp, bottom = 8.dp), verticalAlignment = Alignment.Bottom) {
        TABS.forEach { (id, ic, t) ->
            val on = vm.tab == id; val pay = id == "collect"
            Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable(role = Role.Tab) { if (pay) vm.open("collect") else vm.goTab(id) }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                if (pay) Box(Modifier.lift(RoundedCornerShape(21.dp), 9.dp).size(58.dp).clip(RoundedCornerShape(21.dp)).background(pal.hero), Alignment.Center) { Ic(ic, size = 27.dp, tint = Color.White) }
                else Box(Modifier.size(56.dp, 30.dp).clip(CircleShape).background(if (on) pal.soft else Color.Transparent), Alignment.Center) { Ic(ic, tint = if (on) pal.btx else pal.mut) }
                Fit(t, 12, 700, if (on || pay) pal.btx else pal.mut)
                Spacer(Modifier.height(2.dp))
            }
        }
    }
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
@Composable private fun Rings(m: Modifier) = Canvas(m) { for (i in 0..2) drawCircle(Color.White.copy(alpha = .08f), (110 + 80 * i).dp.toPx(), Offset(size.width / 2, size.height * .93f), style = Stroke(26.dp.toPx())) }
@Composable fun Login(vm: Vm) {
    var u by rememberSaveable { mutableStateOf(Store.user) }; var p by remember { mutableStateOf("") }; var show by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }; var err by remember { mutableStateOf("") }
    val go = { if (!busy) { if (u.isBlank() || p.isEmpty()) err = "Enter your username and password." else { busy = true; err = ""; vm.login(u.trim(), p) { e -> busy = false; err = e ?: "" } } } }
    val cf = LocalConfiguration.current; val side = cf.screenWidthDp >= 700 && cf.screenHeightDp < cf.screenWidthDp
    val form: @Composable ColumnScope.() -> Unit = {
        UpdateNote(vm)
        T("Sign in", size = 25, w = 800)
        Field("Username", u, kb = KeyboardType.Ascii) { u = it }
        Field("Password", p, kb = KeyboardType.Password, last = true, vt = if (show) VisualTransformation.None else PasswordVisualTransformation(), onDone = go,
            trail = { IconButton({ show = !show }) { Ic(if (show) "eyeoff" else "eye", tint = pal.mut, desc = if (show) "Hide password" else "Show password") } }) { p = it }
        Err(err)
        Btn("Log in", busy = busy, onClick = go)
        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { Box(Modifier.weight(1f).height(1.dp).background(pal.line)); Sub("or"); Box(Modifier.weight(1f).height(1.dp).background(pal.line)) }
        Btn("Sign in", icon = "globe", tone = 4) { vm.open("portal") }
    }
    if (side) Row(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxHeight().background(pal.hero), Alignment.Center) { Rings(Modifier.fillMaxSize()); Image(painterResource(R.drawable.logo), "Airlink Network", Modifier.fillMaxWidth(.7f).widthIn(max = 380.dp)) }
        Column(Modifier.weight(1f).fillMaxHeight().imePadding().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(28.dp), Arrangement.spacedBy(14.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) { Column(Modifier.widthIn(max = 420.dp), Arrangement.spacedBy(14.dp), content = form) }
    } else Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height((cf.screenHeightDp * .36f).coerceIn(170f, 380f).dp).clip(RoundedCornerShape(bottomStart = 42.dp, bottomEnd = 42.dp)).background(pal.hero).statusBarsPadding(), Alignment.Center) { Rings(Modifier.matchParentSize()); Image(painterResource(R.drawable.logo), "Airlink Network", Modifier.fillMaxWidth(.72f).widthIn(max = 330.dp)) }
        Column(Modifier.widthIn(max = 460.dp).padding(horizontal = 24.dp, vertical = 24.dp).navigationBarsPadding(), Arrangement.spacedBy(14.dp), content = form)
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
    val al = remember(d, vm.onus, r) { alerts(d, vm.onus, r, me) }; val newest = al.firstOrNull()?.at?.toString() ?: ""
    Column {
        Bar("Airlinks Network", fullToday()) { IcoBtn("bell", "Notifications", dot = newest.isNotEmpty() && newest > vm.seen) { vm.open("alerts") } }
        Page(pull = { vm.refresh() }, busy = vm.loading && d != null, wide = 760.dp) {
            UpdateNote(vm); StaleNote(vm)
            if (d == null) { if (vm.error.isEmpty()) Loading("Loading your customers") else Btn("Try again", icon = "renew") { vm.refresh() }; return@Page }
            Hero(d, r)
            if (me.can("see_amounts") && me.can("collections")) Card(pad = PaddingValues(18.dp, 14.dp), onClick = { vm.open("collections") }) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) { Sub("Collected today"); Box(Modifier.clip(CircleShape).clickable(onClickLabel = "Show or hide amounts") { vm.toggleMoney() }.padding(8.dp)) { Ic(if (vm.hide) "eyeoff" else "eye", size = 18.dp, tint = pal.mut, desc = "Show or hide amounts") } }
                        T(money(vm, d.gotToday.sumOf { it.p.amt }), size = 28, w = 800, max = 1)
                    }
                    Column(horizontalAlignment = Alignment.End) { Sub("This month"); T(money(vm, d.got.sumOf { it.p.amt }), size = 17, w = 800, color = pal.ok, max = 1) }
                }
            }
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                val q = buildList { if (me.can("pay")) add(Triple("cash", "Collect", 1)); if (me.can("renew")) add(Triple("renew", "Renew", 0)); if (me.can("add_customer")) add(Triple("plus", "Add new", 0)); if (me.can("devices")) add(Triple("onu", "ONU signal", 0)) }
                q.forEach { (ic, t, tone) -> Quick(ic, t, tone, Modifier.weight(1f)) { when (ic) { "cash" -> vm.open("collect"); "renew" -> vm.open("renew"); "plus" -> vm.open("new"); else -> vm.open("onus") } } }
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
@Composable private fun Quick(ic: String, t: String, tone: Int, m: Modifier, on: () -> Unit) = Column(m.clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = on).padding(vertical = 4.dp), Arrangement.spacedBy(7.dp), Alignment.CenterHorizontally) { Badge(icon = ic, tone = tone, size = 56.dp); Fit(t, 13, 700, pal.ink) }

@Composable private fun Hero(d: Dash, r: Router?) {
    val off = r?.state == "off"; val all = d.active.size; val s = RoundedCornerShape(28.dp)
    val br = if (off) Brush.linearGradient(listOf(Color(0xFFE0475E), Color(0xFFA5142C))) else pal.hero
    Row(Modifier.fillMaxWidth().lift(s, 12.dp).clip(s).background(br).padding(20.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
        Box(Modifier.size(108.dp).semantics { contentDescription = "${d.online} of $all customers online" }, Alignment.Center) {
            Canvas(Modifier.fillMaxSize().padding(6.dp)) { val st = Stroke(11.dp.toPx(), cap = StrokeCap.Round); drawCircle(Color.White.copy(alpha = .22f), style = st); if (all > 0 && d.online > 0) drawArc(Color.White, -90f, 360f * d.online / all, false, Offset.Zero, Size(size.width, size.height), style = st) }
            Column(horizontalAlignment = Alignment.CenterHorizontally) { T("${d.online}", size = 28, w = 800, color = Color.White, max = 1); T("online", size = 13, w = 600, color = Color.White, max = 1, tight = true) }
        }
        Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
            T(when (r?.state) { "on" -> "Internet is working"; "off" -> "Router is offline"; else -> "$all customers" }, size = 19, w = 800, color = Color.White, tight = true)
            if (r?.state == "on") T(if (r.fast && r.uptime.isNotEmpty()) "Router on for ${r.uptime}" else "Checked ${durS(r.age)} ago", size = 14, color = Color.White, max = 2)
            if (off) time(r!!.seen)?.let { T("No signal since ${at(it)}", size = 14, color = Color.White) }
            T("${plural(d.offline, "customer")} offline", size = 14, color = Color.White, max = 2)
        }
    }
}

/* ---------- notifications ---------- */
@Composable fun Alerts(vm: Vm) {
    val al = remember(vm.dash, vm.onus, vm.router) { alerts(vm.dash, vm.onus, vm.router, vm.me) }
    LaunchedEffect(al) { al.firstOrNull()?.let { vm.markSeen(it.at.toString()) } }
    Column {
        Bar("Notifications", onBack = { vm.back() }) { IcoBtn("gear", "Notification settings") { vm.open("settings") } }
        Page(pull = { vm.refresh() }, busy = vm.loading) {
            StaleNote(vm)
            if (al.isEmpty()) Card { Empty("Nothing new", "Outages, payments and expiries of the last two days show here.") }
            al.groupBy { it.at.toLocalDate() }.forEach { (day, l) ->
                H2(when (day) { todayPk() -> "Today"; todayPk().minusDays(1) -> "Yesterday"; else -> dLong(day) })
                Card { l.forEachIndexed { i, a -> if (i > 0) Line()
                    Item(a.title, a.text, a.icon, tone = a.tone, subMax = 3, onClick = { if (a.ppp.isNotEmpty()) vm.open("customer", a.ppp) else vm.handle(a.go) }) { if (a.go != "due") Sub(clock(a.at)) } } }
            }
        }
    }
}
