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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.geometry.Offset

val FILTERS = listOf("all" to "All", "unpaid" to "Unpaid", "due" to "Due soon", "two" to "2+ bills", "offline" to "Offline", "suspended" to "Suspended", "online" to "Online", "paid" to "Paid", "blocked" to "Blocked", "off" to "Discontinued")
fun applies(k: String, c: Customer) = when (k) {
    "off" -> c.off
    else -> !c.off && when (k) { "unpaid" -> c.owes; "paid" -> !c.owes && !c.part; "due" -> c.owes && (c.daysLeft ?: 99) <= 3; "two" -> c.months >= 2; "offline" -> c.online == false; "online" -> c.online == true; "suspended" -> c.suspended; "blocked" -> c.blocked; else -> true }
}
fun chosen(vm: Vm): List<Customer> {
    val l = (vm.dash?.rows ?: emptyList()).filter { applies(vm.filter, it) && (vm.place.isEmpty() || it.loc == vm.place) && it.matches(vm.query) }
    if (vm.sort == "expiry") return l.sortedBy { it.due }
    if (vm.sort == "name") return l.sortedBy { it.name.lowercase() }
    return when (vm.filter) { "due" -> l.sortedBy { it.due }; "off" -> l.sortedByDescending { it.discAt }; "all", "online", "offline" -> if (vm.query.isNotEmpty() || vm.sort == "name") l.sortedBy { it.name.lowercase() } else l.sortedWith(compareByDescending<Customer> { it.total }.thenBy { it.name.lowercase() }); else -> l.sortedByDescending { it.total } }
}
fun stateTag(c: Customer): Pair<String, Int> = when { c.off -> "Discontinued" to 4; c.blocked -> "Blocked" to 3; c.suspended -> "Suspended" to 2; c.part -> "No access" to 4; c.months >= 2 -> "${c.months} bills" to 3; c.owes -> (if (c.status == "partial") "Partly paid" else "Unpaid") to 3; else -> "Paid" to 1 }
fun dueText(c: Customer): String { val d = c.daysLeft ?: return if (c.part) "" else c.pack; return (if (d < 0) "expired " else "due ") + dShort(c.due) }

@Composable fun CustomerRow(c: Customer, on: () -> Unit) { val (t, tone) = stateTag(c)
    Item(c.name, if (c.suspended && (c.daysLeft ?: 0) < 0) dueText(c).replaceFirstChar { it.uppercase() } else listOf(c.pack, dueText(c)).filter { it.isNotEmpty() }.joinToString(", ").ifEmpty { c.loc }, ppp = c.ppp, stop = !c.off && (c.suspended || c.blocked), text = initials(c.name), tone = if (c.part && !c.off && !c.suspended && !c.blocked) 0 else if (tone == 4) 4 else if (c.owes && c.months >= 2) 3 else if (c.owes || c.suspended) 2 else 1, dot = if (c.off) null else c.online, onClick = on, subMax = if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.2f) 2 else 1) { if (c.part) { Shut(); if (t != "No access") Tag(t, tone) } else { T(rs(if (c.off) c.frozen else c.total), w = 800, max = 1); Tag(t, tone) } } }

@Composable fun Customers(vm: Vm) {
    val d = vm.dash; val me = vm.me ?: return; val rows = remember(d, vm.filter, vm.query, vm.place, vm.rev, vm.sort) { chosen(vm) }; var places by remember { mutableStateOf(false) }
    val st = rememberLazyListState(); LaunchedEffect(vm.filter, vm.query, vm.place, vm.sort) { st.scrollToItem(0) }
    Column {
        var sorts by remember { mutableStateOf(false) }; val foc = remember { androidx.compose.ui.focus.FocusRequester() }; LaunchedEffect(vm.wantSearch) { if (vm.wantSearch) { vm.wantSearch = false; kotlinx.coroutines.delay(250); runCatching { foc.requestFocus() } } }
        if (sorts) Sheet("Order", { sorts = false }) { Card { listOf("due" to "Highest balance first", "name" to "Name, A to Z", "expiry" to "Expiry date, earliest first").forEachIndexed { i, (k, t) -> if (i > 0) Line(); Item(t, onClick = { vm.sort = k; sorts = false }) { if (vm.sort == k) Ic("check", tint = pal.btx) } } } }
        val wide = androidx.compose.ui.platform.LocalConfiguration.current.let { it.screenWidthDp / it.fontScale >= 372 }
        Bar("Customers", d?.let { "${it.active.size} active, ${it.online} online" } ?: "") {
            IcoBtn("pin", "Location", dot = vm.place.isNotEmpty()) { places = true }
            run { if (!wide) IcoBtn("plus", "Add customer", hero = true) { vm.open("new") } else { val b = RoundedCornerShape(14.dp); Row(Modifier.clip(b).background(pal.brand).clickable(role = Role.Button) { vm.open("new") }.heightIn(min = 46.dp).padding(horizontal = 13.dp), Arrangement.spacedBy(7.dp), Alignment.CenterVertically) { Ic("plus", tint = Color.White, size = 20.dp); T("Add customer", size = 14, w = 700, color = Color.White, max = 1) } } }
        }
        Column(Modifier.widthIn(max = 760.dp).fillMaxWidth().align(Alignment.CenterHorizontally)) {
            Box(Modifier.padding(horizontal = 20.dp)) { Search(vm.query, "Name, PPP, phone, MAC", foc, { IconButton({ sorts = true }) { Ic("sort", tint = if (vm.sort == "due") pal.mut else pal.btx, desc = "Change the order") } }) { vm.query = it } }
            val all = d?.rows ?: emptyList(); val fs = remember(d, vm.place, vm.rev) { val b = all.filter { vm.place.isEmpty() || it.loc == vm.place }; FILTERS.map { (k, t) -> Triple(k, t, b.count { applies(k, it) }) }.filter { it.third > 0 || it.first == "all" || it.first == vm.filter } }
            LazyRow(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(fs, { it.first }) { (k, t, n) -> Chip(t, vm.filter == k, n, when (k) { "unpaid", "two" -> 3; "due", "suspended" -> 2; else -> 4 }) { vm.filter = k } } }
        }
        Pull(vm.loading && d != null, { vm.refresh() }, Modifier.weight(1f)) {
            LazyColumn(Modifier.widthIn(max = 760.dp).fillMaxSize().align(Alignment.TopCenter), st, PaddingValues(start = 20.dp, end = 20.dp, bottom = 26.dp + endPad())) {
                item { Column(Modifier.padding(bottom = if (vm.error.isNotEmpty()) 12.dp else 0.dp)) { StaleNote(vm) } }
                if (d == null) item { if (vm.error.isEmpty()) Loading("Loading your customers") }
                else if (rows.isEmpty()) item { Card { Empty("No customer found", if (vm.query.isNotEmpty()) "Check the spelling, or search by phone or MAC." else "Nobody is in this list right now.") } }
                itemsIndexed(rows, { _, c -> c.ppp }) { i, c ->
                    Card(Modifier.padding(bottom = 9.dp), 16.dp) { CustomerRow(c) { vm.stack.clear(); vm.open("customer", c.ppp) } }
                }
            }
        }
    }
    if (places) Sheet("Location", { places = false }) { Card { (listOf("") + (d?.rows?.map { it.loc }?.distinct()?.sorted() ?: emptyList())).forEachIndexed { i, l -> if (i > 0) Line(); Item(l.ifEmpty { "All locations" }, plural(d?.active?.count { l.isEmpty() || it.loc == l } ?: 0, "customer"), "pin", tone = if (vm.place == l) 0 else 4, onClick = { vm.place = l; places = false }) { if (vm.place == l) Ic("check", tint = pal.brand) } } } }
}
/** Choose who pays or who is renewed */
@Composable fun PickCustomer(vm: Vm, title: String, next: String) {
    var q by rememberSaveable { mutableStateOf("") }; val d = vm.dash
    val rows = remember(d, q) { (d?.active ?: emptyList()).filter { !it.part && it.matches(q) }.sortedWith(if (q.isEmpty()) compareByDescending<Customer> { it.owes }.thenBy { it.due } else compareBy { it.name.lowercase() }).take(80) }
    Column { Bar(title, "Choose the customer", { vm.back() })
        Column(Modifier.widthIn(max = 640.dp).align(Alignment.CenterHorizontally)) {
            Box(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 14.dp)) { Search(q) { q = it } }
            LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 26.dp + endPad())) {
                if (rows.isEmpty()) item { Card { Empty("No customer found", "Check the spelling, or search by phone or MAC.") } }
                itemsIndexed(rows, { _, c -> c.ppp }) { i, c -> Card(Modifier.padding(bottom = 9.dp), 16.dp) { CustomerRow(c) { vm.back(); vm.open(next, c.ppp) } } }
            }
        }
    }
}

/* ---------- one customer ---------- */
fun dial(x: android.content.Context, p: String) = runCatching { x.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + p.filter { it.isDigit() || it == '+' }))) }
fun whatsapp(x: android.content.Context, p: String, m: String) = runCatching { x.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/${waNumber(p)}?text=${Uri.encode(m)}"))) }
fun reminder(c: Customer) = buildString {
    append("Dear ${c.name},\n\n*PAYMENT REMINDER — Airlinks Network*\n\nPackage: ${c.pack}\nMonthly charges: ${rs(c.price)}\nConnection expiry: ${dLong(c.due)}\n")
    if (c.arrears > 0) { val n = c.months - if (c.current > 0) 1 else 0; append("\nThis month: ${rs(c.current)}\nPrevious unpaid (${plural(n, "month")}): ${rs(c.arrears)}") }
    append("\n*Total due: ${rs(c.total)}*\n\nPlease clear your dues to avoid service interruption. Thank you.")
}
@Composable private fun Act(ic: String, t: String, tone: Int, m: Modifier, on: () -> Unit) { val d = pal.dark
    val (bg, fg, ln) = if (tone == 5) Triple(if (d) Color(0xFF103F4B) else Color(0xFFD3F1F4), if (d) Color(0xFF54D3DC) else Color(0xFF0B6672), if (d) Color(0xFF1D6B78) else Color(0xFFA2DBE1)) else Triple(toneBg(tone), if (ic == "whatsapp") (if (d) Color(0xFF25D366) else Color(0xFF0E9F4A)) else toneFg(tone), toneFg(tone).copy(alpha = .22f))
    Tile(ic, t, bg, fg, m, ln, on) }

@Composable fun Profile(vm: Vm, ppp: String) {
    val c = vm.customer(ppp); val me = vm.me ?: return; val x = LocalContext.current; val d = vm.detail(ppp)
    LaunchedEffect(ppp) { vm.loadDetail(ppp) }
    var menu by remember { mutableStateOf(false) }; var dlg by remember { mutableStateOf("") }; var pay by remember { mutableStateOf<JSONObject?>(null) }
    Column {
        Bar("Customer profile", onBack = { vm.back() }) { if (c != null) IcoBtn("dots", "More options") { menu = true } }
        if (c == null) { Page { if (vm.loading) Loading() else Card { Empty("Customer not found", "Refresh the list and try again.") } }; return@Column }
        Page(pull = { vm.refresh(false); vm.loadDetail(ppp) }, busy = d.busy && d.ledger != null, bottom = if (c.off) ({ Btn("Reactivate connection", icon = "renew") { if (me.can("discontinue") && !c.part) dlg = "reactivate" else vm.deny() } }) else ({ Btn("Collect payment", icon = "cash", tone = 1) { vm.open("collect", c.ppp) } }) else null) {
            Row(horizontalArrangement = Arrangement.spacedBy(15.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(72.dp).clip(RoundedCornerShape(20.dp)).background(Teal), Alignment.Center) { T(initials(c.name), size = 25, w = 800, color = Color.White) }
                Column(Modifier.weight(1f)) { T(c.name, size = 21, w = 800)
                    Row(Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClickLabel = "Copy the PPPoE name") { (x.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("PPPoE name", c.ppp)); vm.say("PPPoE name copied") }.padding(vertical = 4.dp), Arrangement.spacedBy(7.dp), Alignment.CenterVertically) { T(c.ppp, Modifier.weight(1f, false), 14, 600, pal.btx); Ic("copy", tint = pal.btx, size = 16.dp, desc = "Copy the PPPoE name") }
                    FlowRow(Modifier.padding(top = 3.dp), Arrangement.spacedBy(6.dp), Arrangement.spacedBy(6.dp)) {
                        val on = if (vm.live && c.online != null) c.online else d.net?.optJSONObject("info")?.let { it.optBoolean("online") } ?: c.online
                        if (!c.off && on != null) LiveTag(if (on) "Online" else "Offline", if (on) 1 else 3)
                        if (c.off) Tag("Discontinued", 4) else if (c.blocked) Tag("Blocked", 3) else if (c.suspended) Tag("Suspended", 2)
                    } }
            }
            val shut = c.part; val solo = me.onuOnly
            val ip = d.net?.optJSONObject("info")?.str("ip") ?: ""
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Act("phone", "Call", 0, Modifier.weight(1f)) { if (solo) vm.deny() else if (c.phone.isEmpty()) vm.say("No phone number is saved.", true) else dial(x, c.phone) }
                Act("whatsapp", "WhatsApp", 1, Modifier.weight(1f)) { if (solo) vm.deny() else if (waNumber(c.phone).isEmpty()) vm.say("No phone number is saved.", true) else if (shut) whatsapp(x, c.phone, "") else dlg = "wa" }
                if (!c.off) Act("renew", "Renew", 0, Modifier.weight(1f)) { vm.open("renew", c.ppp) }
                Act("onu", "Open ONU", 5, Modifier.weight(1f)) { if (solo || !me.can("devices") && !shut) vm.deny() else if (ip.isEmpty()) vm.say(if (d.busy) "Still loading the IP address. Try again in a moment." else "No IP address: the customer is not connected.", true) else vm.go(Scr("device", ip, c.name)) }
            }
            Err(d.error)
            if (shut) Card(pad = PaddingValues(18.dp, 15.dp)) { Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Sub("Total due"); T("Bills and payments", w = 700) }; Shut() } }
            else if (c.off) Card(pad = PaddingValues(18.dp, 14.dp)) { Sub("Discontinued ${at(c.discAt)} by ${c.discBy}"); T(rs(c.frozen), size = 26, w = 800); Sub("Frozen balance. ${c.discWhy}") }
            else Card(pad = PaddingValues(18.dp, 14.dp)) { Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Sub("Total due"); T(rs(c.total), size = 28, w = 800, color = if (c.owes) pal.bad else pal.ok, max = 1) }
                Column(horizontalAlignment = Alignment.End) { Sub("${dShort(c.from)} to ${dShort(c.to)}"); T(if (!c.owes) "All clear" else plural(maxOf(1, c.months), "bill") + " unpaid", w = 700); if (c.advance > 0) Sub("Advance ${rs(c.advance)}", color = pal.ok) }
            } }
            if (c.note.isNotEmpty() || c.noteDate.isNotEmpty()) Notice(listOf(c.note, if (c.noteDate.isNotEmpty()) "Promised ${dLong(c.noteDate)}" else "").filter { it.isNotEmpty() }.joinToString(". "), 2, "note", "Edit") { dlg = "note" }

            val o0 = d.onu?.optJSONObject("onu")?.let { Onu(it) }; val o = if (vm.live && o0 != null) vm.onus.firstOrNull { it.mac == o0.mac } ?: o0 else o0
            if (o0 != null) LaunchedEffect(o0.mac, vm.live) { while (vm.live) { vm.look(o0.mac); kotlinx.coroutines.delay(3_000) } }
            if (o != null) Card(onClick = { vm.open("signal", c.ppp) }, pad = PaddingValues(18.dp, 13.dp)) { Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column { Sub(if (vm.live) "Signal, live" else "Signal"); T(o.rx.let { if (it == null) "No reading" else db(it) + " dBm" }, size = 19, w = 800, max = 1); Sub(if (!o.online) "ONU offline" else LVL.getOrElse(o.level) { "" }, color = if (!o.online || o.level == 2) pal.bad else if (o.level == 1) pal.warn else pal.ok) }
                Spark(d.onu!!, Modifier.weight(1f).height(52.dp)); Ic("next", tint = pal.mut, size = 20.dp)
            } }
            val i = d.net?.optJSONObject("info"); val q = i?.optJSONObject("q")
            Card { Facts(buildList {
                add("PPPoE name" to c.ppp); add("Location" to c.loc)
                add("Package" to listOf(i?.str("plan")?.ifEmpty { c.pack } ?: c.pack, if (shut) "" else rs(c.price)).filter { it.isNotEmpty() }.joinToString(", ").ifEmpty { "No access" }); add((if ((c.daysLeft ?: 0) < 0) "Expired" else "Expires") to dLong(c.due))
                add("Data this period" to (if (solo) "No access" else q?.let { bytes(it.num("month_total")) } ?: c.useMonth)); add("Data today" to (if (solo) "No access" else q?.let { bytes(it.num("day_total")) } ?: c.useDay))
                add("Phone" to if (solo) "No access" else c.phone); add("Customer since" to dLong(c.created))
                add("IP address" to ip.ifEmpty { if (d.busy) "…" else "—" }); add("Router MAC" to (i?.str("mac")?.ifEmpty { c.mac } ?: c.mac))
                add("ONU" to (o?.let { "PON ${it.pon} / ${it.no}" + (it.dist?.let { m -> ", ${nf(m)} m" } ?: "") } ?: if (d.busy) "…" else "Not linked"))
                if (i != null) { if (i.optBoolean("online") && i.str("uptime").isNotEmpty()) add("Connected for" to i.str("uptime")); add("Last disconnected" to at(i.str("disconnected_at"))) }
            }) }
            if (solo) { H2("Data usage"); NoAccess() } else UsageCard(vm, c, d.net, d.busy)
            if (!c.off && c.hasSms && !shut) Card { var sms by remember(c) { mutableStateOf(c.billSms) }
                Toggle("Monthly bill SMS", if (sms) "Sent 5 days before the due date and on expiry" else "Off: no reminder and no expiry message", sms, me.can("edit_customer")) { n -> sms = n; vm.act("bill_sms", JSONObject().put("ppp", c.ppp).put("on", n), fail = { sms = !n; vm.say(it, true) }) } }

            if (!c.off && vm.pushOn && !solo) Card { var f by remember(c.ppp, vm.follow) { mutableStateOf(c.ppp.lowercase() in vm.follow) }
                Toggle("Tell me when online or offline", if (f) "This phone hears about it within seconds" else "Off", f, true) { n -> f = n; vm.setFollow(c.ppp, n) { f = !n } } }

            val L = d.ledger
            if (c.bills.isNotEmpty()) { H2("Unpaid bills"); Card { c.bills.forEachIndexed { k, b -> if (k > 0) Line(); Item("${dShort(b.from)} to ${dLong(b.to)}", "", "bill", tone = 3) { T(rs(b.amt), w = 800) } } } }
            if (L != null) {
                val tx = L.list("transactions"); H2("Payments")
                var all by rememberSaveable { mutableStateOf(false) }
                Card { if (tx.isEmpty()) Empty("No payment yet", "Payments show here as soon as they are recorded.")
                    (if (all) tx else tx.take(5)).forEachIndexed { k, t -> if (k > 0) Line()
                        val by = t.str("submitted_by"); val extra = buildList { if (t.num("discount") > 0) add("Discount ${rs(t.num("discount"))}"); if (t.num("outstanding") > 0) add("Extra charge ${rs(t.num("outstanding"))}"); if (t.str("comment").isNotEmpty()) add(t.str("comment")) }
                        Item(at(t.str("date")), (listOf(by) + extra).filter { it.isNotEmpty() }.joinToString(", "), "cash", tone = 1, subMax = 3, onClick = if (me.can("edit_payment") && !t.optBoolean("archived")) ({ pay = t }) else null) { T(rs(t.num("paid_amount")), w = 800, max = 1) } }
                    if (tx.size > 5) { Line(); Box(Modifier.fillMaxWidth().clickable { all = !all }.padding(15.dp), Alignment.Center) { T(if (all) "Show less" else "Show all ${tx.size}", w = 700, color = pal.btx) } } }
                val log = L.list("log"); if (log.isNotEmpty()) { H2("History"); var allL by rememberSaveable { mutableStateOf(false) }
                    Card { (if (allL) log else log.take(3)).forEachIndexed { k, l -> if (k > 0) Line(); Item(logName(l.str("action")), listOf(at(l.str("created_at")), l.str("done_by"), l.str("note").replace("Zima", "network")).filter { it.isNotEmpty() }.joinToString(", "), subMax = 4) }
                        if (log.size > 3) { Line(); Box(Modifier.fillMaxWidth().clickable { allL = !allL }.padding(15.dp), Alignment.Center) { T(if (allL) "Show less" else "Show all ${log.size}", w = 700, color = pal.btx) } } } }
            } else if (shut) { H2("Payments"); NoAccess("Bills and payments of this location are closed for you.") } else if (d.busy) Loading("Loading bills and payments")
        }
    }
    if (c == null) return
    if (menu) Sheet(c.name, { menu = false }, c.ppp) { Card {
        var n = 0; val add: @Composable (Boolean, Boolean, String, String, String, Int, () -> Unit) -> Unit = { ok, may, ic, t, s, tone, f -> if (ok) { if (n++ > 0) Line(); Item(t, if (may) s else "No access", ic, tone = if (may) tone else 4, onClick = { menu = false; if (may) f() else vm.deny() }, titleColor = if (tone == 3 && may) pal.bad else Color.Unspecified) } }
        val on = !c.off; val full = !c.part && !me.onuOnly
        add(on, full && me.can("edit_customer"), "edit", "Edit customer", "Name, phone, PPP, password, package", 0) { vm.open("edit", c.ppp) }
        add(on, full, "note", "Follow-up note", "Write a note or a promised date", 0) { dlg = "note" }
        add(on, full && me.can("reset_mac"), "undo", "Reset MAC", "Let a new router connect", 0) { dlg = "mac" }
        add(on, full && me.can("renew_reverse"), "undo", "Undo last renewal", "Put the old expiry date back", 0) { dlg = "undo" }
        add(me.top && on, true, "bill", "Opening balance", d.ledger?.optJSONObject("account")?.num("opening_balance")?.takeIf { it > 0 }?.let { rs(it) } ?: "Old unpaid amount", 0) { dlg = "opening" }
        add(on, full && me.can("block"), "off", if (c.blocked) "Unblock connection" else "Block connection", if (c.blocked) "Internet starts again" else "Internet stops, billing continues", if (c.blocked) 1 else 3) { dlg = "block" }
        add(on, full && me.can("discontinue"), "x", "Discontinue customer", "Billing stops and the balance is frozen", 3) { dlg = "disc" }
    } }
    val body = { JSONObject().put("ppp", c.ppp) }; val close = { dlg = "" }
    when (dlg) {
        "wa" -> Sheet("WhatsApp", close, c.name) { Card { Item("Payment reminder", if (c.owes) "Total due ${rs(c.total)}" else "Nothing is due", "bill", tone = 1, onClick = { whatsapp(x, c.phone, reminder(c)); close() }); Line(); Item("Open chat", "Without a message", "whatsapp", tone = 1, onClick = { whatsapp(x, c.phone, ""); close() }) } }
        "note" -> Form(vm, "Follow-up note", "Save note", close) { f -> var n by remember { mutableStateOf(c.note) }; var dt by remember { mutableStateOf(c.noteDate) }
            Field("Note", n, lines = 2) { n = it }; DateField("Promised date", dt) { dt = it }
            f("followup") { body().put("note", n).put("date", dt).put("clear", n.isBlank() && dt.isEmpty()) } }
        "mac" -> Ask(vm, "Reset MAC?", "The saved router is cleared. ${c.name} can then connect from a new router.", "Reset MAC", 0, close, c.ppp, "reset_mac") { body().put("old_mac", c.mac) }
        "block" -> Ask(vm, if (c.blocked) "Unblock ${c.name}?" else "Block ${c.name}?", if (c.blocked) "The internet starts again right away." else "The internet stops right away. Billing continues.", if (c.blocked) "Unblock" else "Block", if (c.blocked) 1 else 3, close, c.ppp, if (c.blocked) "unblock" else "block", body)
        "reactivate" -> Ask(vm, "Reactivate ${c.name}?", "Billing starts fresh from now. The frozen balance stays in history and is not added back.", "Reactivate", 0, close, c.ppp, "reactivate", body)
        "disc" -> Form(vm, "Discontinue ${c.name}?", "Discontinue", close, 3) { f -> var w by remember { mutableStateOf("") }
            T("Billing and the internet stop now. The balance of ${rs(c.total)} is frozen and is not collected.", color = pal.mut); Field("Reason", w, hint = "e.g. Moved house", last = true) { w = it }
            f("discontinue") { body().put("reason", w).put("price", c.price) } }
        "opening" -> Form(vm, "Opening balance", "Save", close) { f -> var a by remember { mutableStateOf(nf(d.ledger?.optJSONObject("account")?.num("opening_balance") ?: 0.0).replace(",", "")) }
            T("Unpaid amount from before this system. Payments clear it first.", color = pal.mut); Field("Amount", a, kb = KeyboardType.Number, prefix = "Rs ", last = true) { a = it.filter { ch -> ch.isDigit() } }
            f("set_opening") { body().put("amount", a.toDoubleOrNull() ?: 0.0) } }
        "undo" -> UndoRenew(vm, c, close)
    }
    pay?.let { t -> Form(vm, "Edit payment", "Save", { pay = null }) { f ->
        var a by remember { mutableStateOf(nf(t.num("paid_amount")).replace(",", "")) }; var ds by remember { mutableStateOf(nf(t.num("discount")).replace(",", "")) }; var ex by remember { mutableStateOf(nf(t.num("outstanding")).replace(",", "")) }; var cm by remember { mutableStateOf(t.str("comment")) }
        Sub("${at(t.str("date"))}, ${t.str("submitted_by")}. To cancel a payment, set the amount to 0.")
        val num: (String) -> String = { s -> s.filter { it.isDigit() } }
        Field("Amount received", a, kb = KeyboardType.Number, prefix = "Rs ") { a = num(it) }; Field("Discount", ds, kb = KeyboardType.Number, prefix = "Rs ") { ds = num(it) }; Field("Extra charge", ex, kb = KeyboardType.Number, prefix = "Rs ") { ex = num(it) }; Field("Remarks", cm, last = true) { cm = it }
        f("edit_payment") { JSONObject().put("id", t.optInt("id")).put("ppp", c.ppp).put("paid_amount", a.toDoubleOrNull() ?: 0.0).put("discount", ds.toDoubleOrNull() ?: 0.0).put("outstanding", ex.toDoubleOrNull() ?: 0.0).put("comment", cm) }
    } }
}
private fun logName(a: String) = when (a) { "discontinued" -> "Discontinued"; "reactivated" -> "Reactivated"; "followup" -> "Follow-up note"; "renewed", "zima_renew" -> "Connection renewed"; "renew_reversed" -> "Renewal undone"; "blocked" -> "Connection blocked"; "unblocked" -> "Connection unblocked"; "mac_reset" -> "MAC address reset"; "created" -> "Connection created"; "edited" -> "Details edited"; "bill_sms_on" -> "Monthly bill SMS switched on"; "bill_sms_off" -> "Monthly bill SMS switched off"; else -> "Opening balance changed" }

/** A small form in a sheet: the content calls f(action){ body } to place the save button */
@Composable fun Form(vm: Vm, title: String, save: String, close: () -> Unit, tone: Int = 0, content: @Composable ColumnScope.(f: @Composable (String, () -> JSONObject) -> Unit) -> Unit) {
    var busy by remember { mutableStateOf(false) }; var err by remember { mutableStateOf("") }
    Sheet(title, { if (!busy) close() }) { content { action, body -> Err(err); Btn(save, tone = tone, busy = busy) { busy = true; err = ""; val b = body(); vm.act(action, b, b.optString("ppp"), fail = { busy = false; err = it }) { busy = false; close() } } } }
}
@Composable fun Ask(vm: Vm, title: String, text: String, yes: String, tone: Int, close: () -> Unit, ppp: String, action: String, body: () -> JSONObject) {
    var busy by remember { mutableStateOf(false) }; var err by remember { mutableStateOf("") }
    Sheet(title, { if (!busy) close() }) { T(text, color = pal.mut); Err(err); Btn(yes, tone = tone, busy = busy) { busy = true; err = ""; vm.act(action, body(), ppp, fail = { busy = false; err = it }) { busy = false; close() } }; if (!busy) Btn("Cancel", tone = 4, onClick = close) }
}
@Composable private fun UndoRenew(vm: Vm, c: Customer, close: () -> Unit) {
    var last by remember { mutableStateOf<JSONObject?>(null) }; var err by remember { mutableStateOf("") }; var ready by remember { mutableStateOf(false) }; var alsoPay by remember { mutableStateOf(true) }; var busy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { try { last = vm.ask("renew_last", JSONObject().put("ppp", c.ppp)).optJSONObject("last") } catch (e: ApiError) { err = e.message ?: "" }; ready = true }
    Sheet("Undo last renewal", { if (!busy) close() }, c.name) { val l = last
        if (!ready) Loading("Checking") else if (l == null) { if (err.isNotEmpty()) Err(err) else T("There is no renewal to undo.", color = pal.mut) } else {
            Card { Facts(listOf("Renewed" to at(l.str("created_at")), "By" to l.str("done_by"), "Period" to plural(l.optInt("months"), "month"), "Expiry goes back to" to dLong(l.str("old_end")))); if (l.num("paid") > 0) { Line(); Toggle("Remove the payment too", "${rs(l.num("paid"))} was saved with this renewal", alsoPay) { alsoPay = it } } }
            Err(err); Btn("Undo renewal", tone = 3, busy = busy) { busy = true; err = ""; vm.act("renew_reverse", JSONObject().put("ppp", c.ppp).put("id", l.optInt("id")).put("undo_payment", alsoPay && l.num("paid") > 0), c.ppp, fail = { busy = false; err = it }) { close() } }
        }
    }
}
@Composable fun DateField(label: String, v: String, on: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) { T(label, size = 14, w = 700); val s = RoundedCornerShape(17.dp)
        Row(Modifier.fillMaxWidth().clip(s).background(pal.card).border(1.dp, pal.line, s).clickable { open = true }.heightIn(min = 56.dp).padding(start = 16.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) { T(if (v.isEmpty()) "Choose a date" else dLong(v), Modifier.weight(1f), 16, 600, if (v.isEmpty()) pal.mut else pal.ink); if (v.isNotEmpty()) IconButton({ on("") }) { Ic("x", size = 18.dp, tint = pal.mut, desc = "Clear date") } } }
    if (open) { val st = rememberDatePickerState(day(v)?.toEpochDay()?.times(86400000L)); DatePickerDialog({ open = false }, { TextButton({ st.selectedDateMillis?.let { on(java.time.LocalDate.ofEpochDay(it / 86400000L).toString()) }; open = false }) { T("Choose", w = 800, color = pal.btx) } }, colors = DatePickerDefaults.colors(containerColor = pal.card)) { DatePicker(st, colors = DatePickerDefaults.colors(containerColor = pal.card)) } }
}
@Composable private fun Spark(j: JSONObject, m: Modifier) { val s = remember(j) { Signal(j, 7) }; val col = Color(0xFF2FA8C8)
    Canvas(m) { if (s.points.size < 2) return@Canvas; val lo = s.points.minOf { it.v } - 1; val hi = s.points.maxOf { it.v } + 1; val t0 = s.start; val all = java.time.Duration.between(t0, s.now).seconds.toFloat().coerceAtLeast(1f)
        fun pt(p: SigPoint) = Offset(4f + (size.width - 14f) * java.time.Duration.between(t0, p.t).seconds / all, (size.height * (hi - p.v) / (hi - lo)).toFloat())
        val path = Path(); s.points.forEachIndexed { i, p -> val o = pt(p); if (i == 0 || (s.offs + s.gaps).any { it.a < p.t && it.b > s.points[i - 1].t }) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y) }
        drawPath(path, col, style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)); drawCircle(col, 4.5.dp.toPx(), pt(s.points.last())) }
}
