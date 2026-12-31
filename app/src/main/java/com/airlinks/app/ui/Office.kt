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
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager

@Composable fun More(vm: Vm) { val me = vm.me ?: return; var out by remember { mutableStateOf(false) }
    Column { Bar("More", " ")
        Page {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(58.dp).clip(CircleShape).background(pal.hero), Alignment.Center) { T(initials(me.name), size = 20, w = 800, color = Color.White) }; Column { T(me.name, size = 19, w = 800, max = 1, tight = true); Sub(me.roleName) } }
            val g: @Composable (List<List<Any>?>) -> Unit = { l -> val v = l.filterNotNull(); if (v.isNotEmpty()) Card { v.forEachIndexed { i, r -> if (i > 0) Line(); @Suppress("UNCHECKED_CAST") Item(r[0] as String, r[1] as String, r[2] as String, tone = if (r.size > 4) r[4] as Int else 0, arrow = r.size < 6, onClick = r[3] as () -> Unit, end = if (r.size > 5) ({ Shut() }) else null) } } }
            H2("Billing")
            val item: (Boolean, String, String, String, () -> Unit) -> List<Any> = { ok, t, s, ic, f -> if (ok) listOf(t, s, ic, f) else listOf(t, s, ic, f, 4, "shut") }
            g(listOf(item(me.can("collections"), "Collections", "Payments today and this month", "cash") { vm.open("collections") },
                listOf("Defaulters", "2 or more unpaid bills", "bill", { vm.filter = "two"; vm.goTab("customers") }),
                listOf("Due soon", "Expires within 3 days or already expired", "clock", { vm.filter = "due"; vm.goTab("customers") }),
                listOf("Discontinued", "Stopped customers and frozen balances", "off", { vm.filter = "off"; vm.goTab("customers") }),
                item(!me.onuOnly, if (me.can("staff_cash")) "Staff cash" else "My cash", "Collected and handed over", "users") { vm.open("cash") }))
            H2("Network and staff")
            g(listOf(item(true, "Live map", "Wires, boxes and homes, on and off", "pin") { vm.open("map") }, item(me.onuSee, "ONUs", "Signal, distance and port of every ONU", "onu") { vm.open("onus") },
                item(me.can("users"), "Staff and access", "Full or partial access for every location", "user") { vm.open("staff") },
                listOf("Sign in", "", "globe", { vm.open("portal") })))
            H2("App")
            g(listOf(listOf("Notifications", "Outages, suspended customers, payments", "bell", { vm.open("alerts") }), listOf("Settings", "Theme, fingerprint, alerts, password", "gear", { vm.open("settings") }), listOf("App update", if (Updater.waiting) "Version ${Updater.next?.name} is available" else "Version ${BuildConfig.VERSION_NAME}", "down", { vm.open("update") })))
            Btn("Log out", icon = "out", tone = 4) { out = true }
            Sub("Airlinks ${BuildConfig.VERSION_NAME}", Modifier.fillMaxWidth(), align = TextAlign.Center)
        } }
    if (out) LogOut(vm) { out = false }
}
@Composable fun LogOut(vm: Vm, close: () -> Unit) {
    Sheet("Log out?", close) { T("Saved data is removed from this phone. Notifications stop until you log in again.", color = pal.mut); Btn("Log out", tone = 3) { close(); vm.signOut() }; Btn("Cancel", tone = 4, onClick = close) }
}

@Composable fun Collections(vm: Vm) {
    val d = vm.dash; var mode by rememberSaveable { mutableStateOf("today") }; var by by rememberSaveable { mutableStateOf("") }; var n by rememberSaveable { mutableStateOf(40) }; val see = vm.me?.can("see_amounts") == true
    Column { Bar("Collections", d?.let { monthName(it.month) } ?: "", { vm.back() }) { if (see) IcoBtn(if (vm.hide) "eyeoff" else "eye", "Show or hide amounts") { vm.toggleMoney() } }
        Page(pull = { vm.refresh() }, busy = vm.loading) { StaleNote(vm); if (d == null) { Loading(); return@Page }
            Seg(listOf("today" to "Today", "month" to "This month"), mode) { mode = it; n = 40 }
            val base = if (mode == "today") d.gotToday else d.got; val l = base.filter { by.isEmpty() || it.p.by == by }; val hidden: (Double) -> String = { if (see && !vm.hide) rs(it) else "Rs ••••" }
            Card(pad = PaddingValues(18.dp, 14.dp)) { Row(verticalAlignment = Alignment.Bottom) { Column(Modifier.weight(1f)) { Sub("Collected"); T(hidden(l.sumOf { it.p.amt }), size = 30, w = 800, max = 1) }; Column(horizontalAlignment = Alignment.End) { Sub(plural(l.size, "payment")); T(plural(l.map { it.c.ppp }.distinct().size, "customer"), w = 700) } } }
            val who = base.groupBy { it.p.by }.mapValues { e -> e.value.sumOf { it.p.amt } }.entries.sortedByDescending { it.value }
            if (who.size > 1) { H2("By staff"); Card { who.forEachIndexed { i, (u, s) -> if (i > 0) Line(); Item(d.userName(u).ifEmpty { "Unknown" }, plural(base.count { it.p.by == u }, "payment"), text = initials(d.userName(u)), tone = if (by == u) 0 else 4, onClick = { by = if (by == u) "" else u }) { T(hidden(s), w = 800); if (by == u) Tag("Filtered", 0) } } } }
            H2("Payments"); Card { if (l.isEmpty()) Empty("No payment yet", if (mode == "today") "Payments recorded today show here." else "Payments of this month show here.")
                l.take(n).forEachIndexed { i, g -> if (i > 0) Line(); Item(g.c.name, listOf(if (mode == "today") clock(time(g.p.at) ?: nowPk()) else at(g.p.at), d.userName(g.p.by), g.p.note).filter { it.isNotEmpty() }.joinToString(", "), text = initials(g.c.name), tone = 1, onClick = { vm.open("customer", g.c.ppp) }) { T(rs(g.p.amt), w = 800, max = 1) } }
                if (l.size > n) { Line(); Box(Modifier.fillMaxWidth().clickable { n += 100 }.padding(15.dp), Alignment.Center) { T("Show more", w = 700, color = pal.btx) } } }
        } }
}
private fun monthName(m: String) = runCatching { java.time.YearMonth.parse(m).format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", java.util.Locale.ENGLISH)) }.getOrDefault("")

@Composable fun StaffCash(vm: Vm) {
    var j by remember { mutableStateOf<JSONObject?>(null) }; var err by remember { mutableStateOf("") }; var n by remember { mutableIntStateOf(0) }; var who by remember { mutableStateOf<JSONObject?>(null) }; var del by remember { mutableStateOf<JSONObject?>(null) }; var busy by remember { mutableStateOf(true) }
    LaunchedEffect(n) { busy = true; try { j = vm.ask("staff_cash"); err = "" } catch (e: ApiError) { err = e.message ?: "" }; busy = false }
    Column { Bar("Staff cash", "Collected and handed over", { vm.back() })
        Page(pull = { n++ }, busy = busy && j != null) { Err(err); val x = j; if (x == null) { if (busy) Loading(); return@Page }; val can = x.optBoolean("can_receive"); val st = x.list("staff")
            Card { if (st.isEmpty()) Empty("No staff yet", "Staff who collect money show here."); st.forEachIndexed { i, s -> if (i > 0) Line(); Item(s.str("name"), "${rs(s.num("month"))} this month" + (s.str("last_handover").takeIf { it.isNotEmpty() }?.let { ", last hand-over ${dShort(it)}" } ?: ""), text = initials(s.str("name")), onClick = if (can) ({ who = s }) else null) { T(rs(s.num("in_hand")), w = 800, color = if (s.num("in_hand") > 0) pal.warn else pal.ok); Sub("in hand") } } }
            val h = x.list("history"); if (h.isNotEmpty()) { H2("Hand-overs"); Card { h.take(30).forEachIndexed { i, e -> if (i > 0) Line(); Item("${rs(e.num("amount"))} from ${st.firstOrNull { it.str("username") == e.str("username") }?.str("name") ?: e.str("username")}", listOf(at(e.str("created_at")), "received by ${e.str("received_by")}", e.str("note")).filter { it.isNotEmpty() }.joinToString(", "), "cash", tone = 1, onClick = if (can) ({ del = e }) else null) } } }
        } }
    who?.let { s -> Form(vm, "Receive cash from ${s.str("name")}", "Receive", { who = null; n++ }, 1) { f -> var a by remember { mutableStateOf(nf(maxOf(0.0, s.num("in_hand"))).replace(",", "")) }; var t by remember { mutableStateOf("") }
        Field("Amount", a, note = "${rs(s.num("in_hand"))} in hand", kb = KeyboardType.Number, prefix = "Rs ") { a = it.filter { c -> c.isDigit() } }; Field("Note", t, last = true) { t = it }
        f("handover") { JSONObject().put("username", s.str("username")).put("amount", a.toDoubleOrNull() ?: 0.0).put("note", t) } } }
    del?.let { e -> Ask(vm, "Remove this hand-over?", "${rs(e.num("amount"))} goes back to cash in hand.", "Remove", 3, { del = null; n++ }, "", "handover_undo") { JSONObject().put("id", e.optInt("id")) } }
}

@Composable fun Staff(vm: Vm) {
    var l by remember { mutableStateOf<List<JSONObject>?>(null) }; var err by remember { mutableStateOf("") }; var n by remember { mutableIntStateOf(0) }
    LaunchedEffect(n) { try { l = vm.ask("users").list("users"); err = "" } catch (e: ApiError) { err = e.message ?: "" } }
    Column { Bar("Staff accounts", l?.let { plural(it.size, "account") } ?: "", { vm.back() }) { IcoBtn("plus", "Add staff member", hero = true) { vm.open("staffedit") } }
        Page(pull = { n++ }) { Err(err); val x = l; if (x == null) { if (err.isEmpty()) Loading(); return@Page }
            Card { x.forEachIndexed { i, u -> if (i > 0) Line(); val m = Me(u); Item(m.name, if ("all" in m.locations) "All locations" else if (m.onuOnly) (if (m.onuAll) "ONUs of all locations" else "ONUs of " + m.locations.joinToString(", ")) else listOf(m.locations.joinToString(", "), if (m.part.isNullOrEmpty()) "" else "Partial: " + m.part.joinToString(", "), if (m.onuAll) "ONUs of all locations" else "").filter { it.isNotEmpty() }.joinToString(". "), subMax = 4, ppp = m.username, text = initials(m.name), arrow = !m.top, onClick = if (m.top || (m.role == "admin" && vm.me?.top != true)) null else ({ vm.open("staffedit", u.toString()) })) { Tag(m.roleName, if (m.top) 0 else if (m.admin) 2 else 4) } } } } }
}
@Composable fun StaffEdit(vm: Vm, arg: String) {
    val old = remember { if (arg.isEmpty()) null else JSONObject(arg) }; val o = old?.let { Me(it) }
    var name by rememberSaveable { mutableStateOf(o?.name ?: "") }; var user by rememberSaveable { mutableStateOf(o?.username ?: "") }; var pass by rememberSaveable { mutableStateOf("") }; var role by rememberSaveable { mutableStateOf(if (o?.role == "admin") "admin" else if (o?.onuOnly == true) "onu" else "standard") }
    val knows = vm.permList.any { it.first == "onu_view" }; LaunchedEffect(Unit) { vm.loadMe() }                                         // the billing files on the server know the ONU access
    var see by rememberSaveable { mutableStateOf(if (o == null) "none" else if (o.can("onu_all")) "all" else if (o.can("devices") || o.can("onu_view")) "own" else "none") }
    val lv = remember { mutableStateMapOf<String, String>().apply { o?.part?.forEach { put(it, "part") }; o?.locations?.forEach { if (it != "all") put(it, "full") } } }; val locs = { k: String -> vm.allLocs.filter { lv[it] == k } }
    val pv = remember { mutableStateMapOf<String, Boolean>().apply { vm.permList.forEach { (k, _) -> put(k, o?.can(k) ?: (k in listOf("pay", "see_amounts", "collections"))) } } }
    var busy by remember { mutableStateOf(false) }; var err by remember { mutableStateOf("") }; var del by remember { mutableStateOf(false) }
    Column { Bar(if (o == null) "Add staff member" else "Edit staff member", o?.username ?: "", { vm.back() })
        val send = {
            val p = JSONObject(pv.toMap()); val every = role == "admin" || role == "onu" && see == "all"
            if (knows) { if (role == "onu") vm.permList.forEach { (k, _) -> p.put(k, false) }; if (role == "onu") p.put("onu_view", true).put("onu_all", see == "all") else vm.permList.forEach { (k, _) -> if (!p.has(k)) p.put(k, o?.can(k) == true) } }
            JSONObject().put("username", user).put("name", name).put("password", pass).put("role", if (role == "admin") "admin" else "standard").put("onu_only", role == "onu").put("locations", org.json.JSONArray(if (role == "admin") listOf("all") else if (every) vm.allLocs else if (role == "onu") vm.allLocs.filter { (lv[it] ?: "none") != "none" } else locs("full"))).put("part", org.json.JSONArray(if (role == "standard") locs("part") else emptyList<String>())).put("perms", p)
        }
        Page(bottom = { Btn("Save", busy = busy) { if (role == "onu" && !knows || role == "standard" && vm.me?.part == null && locs("part").isNotEmpty()) { busy = true; err = ""; vm.loadMe { busy = false; err = if (vm.permList.any { it.first == "onu_view" } && vm.me?.part != null) "Please press Save once more." else "The server still has the old billing files. Upload api.php, lib_onu.php and lib_push.php, then try again." } } else { busy = true; err = ""; vm.act("user_save", send(), fail = { busy = false; err = it }) { vm.back() } } } }) {
            Err(err); Field("Full name", name) { name = it }
            if (o == null) Field("Username", user, note = "3 to 40 letters, numbers, dot, dash or underscore", kb = KeyboardType.Ascii) { user = it.lowercase().filter { c -> c.isLetterOrDigit() || c in "._-" } }
            Field(if (o == null) "Password" else "New password", pass, hint = if (o == null) "" else "Leave empty to keep", kb = KeyboardType.Password, last = true) { pass = it }
            T("Access", size = 14, w = 700); Seg(listOf("standard" to "Collector") + (if (vm.me?.top == true) listOf("admin" to "Admin") else emptyList()) + ("onu" to "ONU signal only"), role) { role = it; if (it == "onu" && see == "none") see = "all" }
            if (role == "onu") {
                Card(pad = PaddingValues(16.dp, 14.dp)) { val row: @Composable (String, Boolean) -> Unit = { t, y -> Row(Modifier.padding(vertical = 4.dp), Arrangement.spacedBy(9.dp)) { Ic(if (y) "check" else "x", tint = if (y) pal.ok else pal.bad, size = 19.dp); T(t, size = 14) } }
                    T("Can see", size = 14, w = 800); row("Signal, online or offline, PON and distance", true); row("Signal history of these ONUs", true); row("Search by full name or PPP name", true)
                    Spacer(Modifier.height(8.dp)); T("Hidden", size = 14, w = 800); row("Payments, bills and all amounts", false); row("Phone numbers, packages and passwords", false); row("Open ONU, renew, block and other changes", false) }
                H2("ONUs of"); Seg(listOf("all" to "All locations", "own" to "Chosen locations"), see) { see = it }
            }
            if (role == "onu" && see != "all") { H2("Locations"); Card { vm.allLocs.forEachIndexed { i, l -> if (i > 0) Line(); Toggle(l, "", (lv[l] ?: "none") != "none") { on -> lv[l] = if (on) "part" else "none" } } } }
            if (role == "standard") { H2("Locations")
                Card(pad = PaddingValues(16.dp, 13.dp)) { T("Full", size = 14, w = 800); Sub("Everything, with bills and payments, as far as the switches below allow it."); Spacer(Modifier.height(8.dp)); T("Partial", size = 14, w = 800); Sub("Customer, phone, package, expiry, data usage, ONU signal and Open ONU. Bills, payments and changes show \"No access\"."); Spacer(Modifier.height(8.dp)); T("None", size = 14, w = 800); Sub("The location does not show at all.") }
                Card { vm.allLocs.forEachIndexed { i, l -> if (i > 0) Line(); Column(Modifier.padding(16.dp, 12.dp), Arrangement.spacedBy(8.dp)) { T(l, w = 700); Seg(listOf("full" to "Full", "part" to "Partial", "none" to "None"), lv[l] ?: "none") { lv[l] = it } } } } }
            if (role != "onu") { H2(if (role == "standard") "In Full locations they can" else "What they can do"); Card { vm.permList.forEachIndexed { i, (k, t) -> if (i > 0) Line(); val can = vm.me?.can(k) == true; Toggle(t, if (can) "" else "You do not have this access yourself", (pv[k] ?: (o?.can(k) == true)) && can, can) { pv[k] = it } } } }
            if (o != null) Btn("Delete account", icon = "x", tone = 4) { del = true }
        } }
    if (del && o != null) Ask(vm, "Delete ${o.name}?", "They can no longer sign in. Payments they recorded stay in the ledger.", "Delete", 3, { del = false }, "", "user_delete") { JSONObject().put("username", o.username) }.also { }
}

private val PFX = mapOf("Noul Hithar" to "noul-", "Jora Basti" to "jora-", "Hari Ke Noul" to "hkn-", "Joian Hithar" to "joian-", "Olakh Hithar" to "olakh-")
private fun slug(s: String) = s.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').take(40)
private fun newPass(): String { val r = java.security.SecureRandom(); val c = "abcdefghjkmnpqrstuvwxyz23456789"; return (1..6).map { c[r.nextInt(c.length)] }.joinToString("") }
@Composable fun NewCustomer(vm: Vm) {
    val me = vm.me ?: return; LaunchedEffect(Unit) { vm.loadPlans() }; val places = if (me.admin || "all" in me.locations) vm.allLocs else me.locations
    var name by rememberSaveable { mutableStateOf("") }; var mob by rememberSaveable { mutableStateOf("") }; var loc by rememberSaveable { mutableStateOf(vm.place.ifEmpty { places.firstOrNull() ?: "" }) }; var plan by remember { mutableStateOf<Plan?>(null) }
    var ppp by rememberSaveable { mutableStateOf("") }; var own by rememberSaveable { mutableStateOf(false) }; var pass by rememberSaveable { mutableStateOf(newPass()) }; var ip by rememberSaveable { mutableStateOf("") }; var note by rememberSaveable { mutableStateOf("") }
    var act by rememberSaveable { mutableStateOf(true) }; var lock by rememberSaveable { mutableStateOf(true) }; var bill by rememberSaveable { mutableStateOf(true) }; var wel by rememberSaveable { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }; var err by remember { mutableStateOf("") }; val pre = PFX[loc] ?: ""; val raw = (if (own) ppp else slug(name)).trimStart('-'); val full = if (raw.isEmpty()) "" else if (raw.startsWith(pre)) raw else pre + raw
    val save = { err = when { name.isBlank() -> "Enter the customer name."; mob.count { it.isDigit() } < 10 -> "Enter a valid mobile number."; plan == null -> "Choose a package."; full.isEmpty() -> "Enter the PPPoE username."; pass.isEmpty() -> "Enter a password."; else -> "" }
        if (err.isEmpty() && !busy) { busy = true; vm.act("net_create", JSONObject().put("name", name.trim()).put("mobile", mob.trim()).put("location", loc).put("plan_id", plan!!.id).put("ppp", full).put("password", pass).put("ip", ip.trim()).put("note", note.trim()).put("lock_mac", lock).put("activate", act).put("welcome", wel).put("bill_sms", bill), fail = { busy = false; err = it }) { j -> vm.back(); vm.goTab("customers"); vm.filter = "all"; vm.query = j.str("ppp") } } }
    Column { Bar("Add customer", "New connection and billing account", { vm.back() })
        Page(bottom = { Err(err); if (err.isNotEmpty()) Spacer(Modifier.height(10.dp)); Btn("Create customer", icon = "plus", busy = busy, onClick = save) }) {
            Field("Full name", name) { name = it }; Field("Mobile number", mob, hint = "03XX XXXXXXX", kb = KeyboardType.Phone) { mob = it }
            Pick("Location", loc, places, { it }) { loc = it }
            Pick("Package", plan?.let { "${it.name}, ${rs(it.price)}" } ?: if (vm.plans.isEmpty()) "Loading packages" else "Choose a package", vm.plans, { "${it.name}, ${rs(it.price)}" }) { plan = it }
            Field("PPPoE username", if (own) ppp else slug(name), prefix = pre, note = "Filled from the name. You can change it.", kb = KeyboardType.Ascii) { own = true; ppp = it.lowercase().replace(Regex("\\s+"), "-") }
            Field("Password", pass, kb = KeyboardType.Ascii, trail = { IconButton({ pass = newPass() }) { Ic("renew", tint = pal.mut, desc = "New password") } }) { pass = it.trim() }
            Field("Static IP", ip, hint = "Automatic", kb = KeyboardType.Ascii) { ip = it }; Field("Note", note, hint = "e.g. fibre, ONU number", last = true) { note = it }
            Card { Toggle("Activate now", "Start the first month right away", act) { act = it }; Line(); Toggle("Lock to first device", "Bind the MAC of the first router", lock) { lock = it }; Line(); Toggle("Monthly bill SMS", "5 days before the due date and on expiry", bill) { bill = it }; Line(); Toggle("Send welcome SMS", "Username, password, package and bill", wel) { wel = it } }
        } }
}
@Composable fun EditCustomer(vm: Vm, id: String) {
    val now = vm.customer(id); val c = remember(id) { now } ?: return; LaunchedEffect(Unit) { vm.loadPlans() }
    var name by rememberSaveable { mutableStateOf(c.name) }; var mob by rememberSaveable { mutableStateOf(c.phone) }; var ppp by rememberSaveable { mutableStateOf(c.ppp) }; var pass by rememberSaveable { mutableStateOf("") }; var plan by remember { mutableStateOf<Plan?>(null) }
    var busy by remember { mutableStateOf(false) }; var err by remember { mutableStateOf("") }
    Column { Bar("Edit customer", c.ppp, { vm.back() })
        Page(bottom = { Err(err); if (err.isNotEmpty()) Spacer(Modifier.height(10.dp)); Btn("Save changes", busy = busy) { if (name.isBlank() || ppp.isBlank()) { err = "The name and the PPP username cannot be empty."; return@Btn }; busy = true; err = ""
            val b = JSONObject().put("ppp", c.ppp).put("new_ppp", ppp.trim()).put("password", pass.trim()).put("plan_id", plan?.id ?: ""); if (name.trim() != c.name) b.put("name", name.trim()); if (mob.trim() != c.phone) b.put("mobile", mob.trim())
            vm.act("net_edit", b, c.ppp, fail = { busy = false; err = it }) { j -> vm.back(); val k = j.str("ppp"); if (k.isNotEmpty() && k != c.ppp) { vm.stack.clear(); vm.query = k; vm.goTab("customers") } } } }) {
            Field("Full name", name) { name = it }; Field("Mobile number", mob, kb = KeyboardType.Phone) { mob = it }
            Pick("Package", plan?.let { "${it.name}, ${rs(it.price)}" } ?: "${c.pack} (current)", listOf<Plan?>(null) + vm.plans, { p -> p?.let { "${it.name}, ${rs(it.price)}" } ?: "${c.pack} (current)" }) { plan = it }
            Field("PPP username", ppp, kb = KeyboardType.Ascii) { ppp = it.lowercase().replace(Regex("\\s+"), "-") }
            if (ppp != c.ppp) Notice("Changing the PPP username disconnects the customer until their router has the new one. Billing history moves with it.", 2)
            Field("New password", pass, hint = "Leave empty to keep", kb = KeyboardType.Ascii, last = true, trail = { IconButton({ pass = newPass() }) { Ic("renew", tint = pal.mut, desc = "New password") } }) { pass = it }
        } }
}

@Composable fun Settings(vm: Vm) {
    val x = LocalContext.current; var n by remember { mutableIntStateOf(0) }; var lock by remember { mutableStateOf(Store.appLock) }; var pw by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (!ok) vm.say("Notifications are switched off for this app in the phone's settings.", true); n++ }
    val canLock = remember { BiometricManager.from(x).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL) == BiometricManager.BIOMETRIC_SUCCESS }
    Column { Bar("Settings", onBack = { vm.back() })
        Page {
            H2("Theme"); Seg(listOf("system" to "Phone", "light" to "Light", "dark" to "Dark"), vm.theme) { vm.setTheme2(it) }
            H2("App"); Card { Item("App update", if (Updater.waiting) "Version ${Updater.next?.name} is available" else "Version ${BuildConfig.VERSION_NAME}", "down", arrow = true, onClick = { vm.open("update") }) }
            H2("Security"); Card { Toggle("Fingerprint lock", if (canLock) "Ask for fingerprint or phone PIN when the app opens" else "First set a fingerprint or PIN in the phone's settings", lock && canLock, canLock) { lock = it; Store.appLock = it }; Line(); Item("Change password", "", "lock", arrow = true, onClick = { pw = true }) }
            H2("Notifications"); val free = remember(n) { (x.getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager).isIgnoringBatteryOptimizations(x.packageName) }
            if (!free) Card { Item("Get alerts on time", "Phones hold back closed apps to save battery. Choose All apps, Airlinks, then Don't optimize.", "bell", tone = 2, subMax = 5, arrow = true, onClick = { runCatching { x.startActivity(android.content.Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } }) }
            Card { key(n) { val can = vm.me?.onuSee == true; val solo = vm.me?.onuOnly == true
                (listOf(Triple("router", "Router offline or back", if (vm.pushOn) "Within a minute, also when the app is closed" else "Checked every 5 minutes, also when the app is closed"), Triple("susp", "Customer suspended", "One notification for every customer"), Triple("ppp", "Customers you follow", "Online or offline. Choose them on the customer's page")).filter { !solo || it.first == "router" } + (if (can) listOf(Triple("cut", "Many ONUs offline together", "A cut line or a power failure"), Triple("signal", "Signal drops", "3 dB or more, to a weak level")) else emptyList()) + (if (vm.me?.can("collections") == true) listOf(Triple("pay", "Payments", "When someone else records a payment")) else emptyList()) + (if (solo) emptyList() else listOf(Triple("expiry", "Expires today", "Unpaid customers, every morning")))).forEachIndexed { i, (k, t, s) -> if (i > 0) Line()
                    Toggle(t, s, Store.notify(k)) { on -> Store.setNotify(k, on); Push.topics(x.applicationContext); if (on && Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS); n++ } } } }
        } }
    if (pw) Form(vm, "Change password", "Save password", { pw = false }) { f -> var a by remember { mutableStateOf("") }; var b by remember { mutableStateOf("") }
        Field("Current password", a, kb = KeyboardType.Password, vt = PasswordVisualTransformation()) { a = it }; Field("New password", b, note = "At least 4 characters", kb = KeyboardType.Password, last = true, vt = PasswordVisualTransformation()) { b = it }
        f("change_password") { JSONObject().put("old", a).put("new", b) } }
}
