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
import androidx.compose.ui.platform.LocalConfiguration

class Receipt(val c: Customer, val paid: Double, val discount: Double, val left: Double, val by: String, val note: String, val at: java.time.LocalDateTime, val renewed: String, val bad: Boolean)
fun receiptText(r: Receipt) = "*PAYMENT RECEIVED — Airlinks Network*\n\nDear ${r.c.name},\nWe have received *${rs(r.paid)}* on ${dLong(r.at.toLocalDate())}.\n\nPackage: ${r.c.pack}\n" + (if (r.left > 0.009) "Remaining balance: ${rs(r.left)}" else "Your account is fully clear.") + "\n\nThank you for choosing Airlinks."

@Composable fun Collect(vm: Vm, ppp: String) {
    val me = vm.me ?: return; val now = vm.customer(ppp); val c = remember(ppp) { now } ?: now
    if (c == null) { Column { Bar("Collect payment", onBack = { vm.back() }); Page { Card { Empty("Customer not found", "Refresh the list and try again.") } } }; return }
    var a by rememberSaveable { mutableStateOf(if (c.owes) nf(c.total).replace(",", "") else "") }; var fresh by rememberSaveable { mutableStateOf(true) }
    var disc by rememberSaveable { mutableStateOf("") }; var extra by rememberSaveable { mutableStateOf("") }; var note by rememberSaveable { mutableStateOf("") }; var ext by rememberSaveable { mutableStateOf(false) }
    val canRenew = me.can("renew") && vm.dash?.live == true
    var renew by rememberSaveable { mutableStateOf(canRenew) }; var months by rememberSaveable { mutableStateOf("1") }; var sms by rememberSaveable { mutableStateOf(c.phone.isNotEmpty()) }
    var busy by remember { mutableStateOf(false) }; var err by remember { mutableStateOf("") }; var more by remember { mutableStateOf(false) }; var done by remember { mutableStateOf<Receipt?>(null) }
    val paid = a.toDoubleOrNull() ?: 0.0; val dv = disc.toDoubleOrNull() ?: 0.0; val xv = extra.toDoubleOrNull() ?: 0.0; val left = c.total + xv - dv - paid
    done?.let { Done(vm, it) { done = null; vm.back() }; return }
    val key: (String) -> Unit = { k -> err = ""; a = when { k == "x" -> if (fresh) "" else a.dropLast(1); fresh -> k.trimStart('0'); a.length + k.length > 7 -> a; else -> (a + k).trimStart('0') }; fresh = false }
    val save = {
        if (paid <= 0 && dv <= 0 && xv <= 0) err = "Enter the amount received." else if (!busy) { busy = true; err = ""
            val b = JSONObject().put("ppp", c.ppp).put("name", c.name).put("price", c.price).put("paid", paid).put("discount", dv).put("outstanding", xv).put("extended", ext).put("comment", note).put("sms", sms)
            if (canRenew) { b.put("renew", renew && paid > 0); if (renew) b.put("months", months.toInt()) }
            vm.act("pay", b, c.ppp, quiet = true, fail = { busy = false; err = it }) { j -> busy = false; val n = j.optJSONObject("net")
                done = Receipt(c, paid, dv, maxOf(0.0, left), me.name, note, nowPk(), (n?.str("message") ?: "").replace("Zima", "network"), n?.str("status") == "failed") } }
    }
    val cf = LocalConfiguration.current; val side = cf.screenWidthDp >= 700
    val amount: @Composable ColumnScope.() -> Unit = {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Sub("Amount received")
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { T("Rs", size = 24, w = 800, color = pal.mut); T(if (a.isEmpty()) "0" else nf(paid), size = if (a.length > 6) 42 else 50, w = 800, max = 1, color = if (a.isEmpty()) pal.mut else pal.ink) }
            if (left <= 0.009 && paid > 0) Tag(if (left < -0.009) "Clears the bill, ${rs(-left)} in advance" else "Clears the full bill", 1, icon = "check") else Tag("${rs(maxOf(0.0, left))} will be left", if (paid > 0) 2 else 4)
        }
        val opts = buildList { if (c.owes) add(nf(c.total).replace(",", "") to "Full ${nf(c.total)}"); if (c.arrears > 0.009 && c.current > 0.009) add(nf(c.current).replace(",", "") to "This bill ${nf(c.current)}"); if (c.price > 0 && c.price != c.total && c.price != c.current) add(nf(c.price).replace(",", "") to "Monthly ${nf(c.price)}") }
        if (opts.size > 1) Seg(opts, a) { a = it; fresh = true; err = "" }
    }
    val options: @Composable ColumnScope.() -> Unit = {
        Card {
            if (canRenew) { Toggle("Renew connection", if (renew) "Expiry moves ahead by ${if (months == "12") "1 year" else plural(months.toInt(), "month")}" else "Expiry date stays the same", renew) { renew = it }
                if (renew) Box(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp)) { Seg(listOf("1" to "1 month", "3" to "3", "6" to "6", "12" to "1 year"), months) { months = it } }; Line() }
            Toggle("Send SMS receipt", c.phone.ifEmpty { "No phone number is saved" }, sms, c.phone.isNotEmpty()) { sms = it }; Line()
            Item(if (dv > 0 || xv > 0 || note.isNotEmpty()) listOf(if (dv > 0) "Discount ${rs(dv)}" else "", if (xv > 0) "Extra ${rs(xv)}" else "", note).filter { it.isNotEmpty() }.joinToString(", ") else "Discount, extra charge, remarks", arrow = true, onClick = { more = true })
        }
    }
    val pad: @Composable ColumnScope.() -> Unit = { listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("00", "0", "x")).forEach { r -> Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) { r.forEach { k -> val s = RoundedCornerShape(18.dp)
        Box(Modifier.weight(1f).lift(s, 3.dp).clip(s).background(pal.card).clickable(role = Role.Button) { key(k) }.height(if (cf.screenHeightDp < 700) 48.dp else 54.dp).semantics { contentDescription = if (k == "x") "Delete" else k }, Alignment.Center) { if (k == "x") Ic("del", size = 26.dp) else T(k, size = 23, w = 700) } } } } }
    Column { Bar("Collect payment", "${c.name}, ${c.ppp}", { vm.back() })
        Page(wide = if (side) 900.dp else 560.dp, bottom = { Err(err); if (err.isNotEmpty()) Spacer(Modifier.height(10.dp)); Btn(if (paid > 0) "Receive ${rs(paid)}" else "Receive", tone = 1, busy = busy, onClick = save) }) {
            if (side) Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) { Column(Modifier.weight(1f), Arrangement.spacedBy(14.dp)) { amount(); options() }; Column(Modifier.weight(1f), Arrangement.spacedBy(9.dp)) { pad() } }
            else { amount(); options(); Column(verticalArrangement = Arrangement.spacedBy(9.dp)) { pad() } }
        } }
    if (more) Sheet("More details", { more = false }) { val num: (String) -> String = { s -> s.filter { it.isDigit() }.take(7) }
        if (me.can("discount")) Field("One-time discount", disc, kb = KeyboardType.Number, prefix = "Rs ") { disc = num(it) }
        if (me.can("extra")) { Field("Extra charge added to the bill", extra, kb = KeyboardType.Number, prefix = "Rs ") { extra = num(it) }; Card { Toggle("Service extended by 20 days", "", ext) { ext = it } } }
        Field("Remarks", note, hint = "e.g. cash, JazzCash ref", last = true) { note = it }; Btn("Done") { more = false } }
}

@Composable private fun Done(vm: Vm, r: Receipt, close: () -> Unit) {
    val x = LocalContext.current; var print by remember { mutableStateOf(false) }
    androidx.activity.compose.BackHandler { close() }
    Column { Spacer(Modifier.statusBarsPadding()); Page(wide = 480.dp, bottom = { Btn("Done", onClick = close) }) {
        Column(Modifier.fillMaxWidth().padding(top = 34.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
            Box(Modifier.size(84.dp).clip(CircleShape).background(GreenBrush), Alignment.Center) { Ic("check", size = 46.dp, tint = Color.White) }
            Spacer(Modifier.height(4.dp)); T(rs(r.paid), size = 38, w = 800, max = 1); T("received from ${r.c.name}", w = 600, color = pal.mut, align = TextAlign.Center)
        }
        if (r.renewed.isNotEmpty()) Notice(r.renewed, if (r.bad) 3 else 0, if (r.bad) "alert" else "renew")
        Card { Facts(buildList { add("Remaining balance" to if (r.left > 0) rs(r.left) else "All clear"); if (r.discount > 0) add("Discount" to rs(r.discount)); add("Received by" to r.by); add("Time" to at(r.at)) }) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (waNumber(r.c.phone).isNotEmpty()) Btn("WhatsApp", Modifier.weight(1f), "whatsapp", 4) { whatsapp(x, r.c.phone, receiptText(r)) }
            Btn("Print", Modifier.weight(1f), "print", 4) { print = true }
            IcoBtn("share", "Share receipt", size = 54.dp) { x.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, receiptText(r)), "Share receipt")) }
        }
    } }
    if (print) PrintSheet(vm, r) { print = false }
}

@Composable fun Renew(vm: Vm, ppp: String) {
    val now = vm.customer(ppp); val c = remember(ppp) { now } ?: now
    if (c == null) { Column { Bar("Renew", onBack = { vm.back() }); Page { Card { Empty("Customer not found", "Refresh the list and try again.") } } }; return }
    LaunchedEffect(Unit) { vm.loadPlans() }
    var months by rememberSaveable { mutableStateOf("1") }; var plan by remember { mutableStateOf<Plan?>(null) }; var paid by rememberSaveable { mutableStateOf("") }; var note by rememberSaveable { mutableStateOf("") }; var sms by rememberSaveable { mutableStateOf(c.phone.isNotEmpty()) }
    var busy by remember { mutableStateOf(false) }; var err by remember { mutableStateOf("") }; val price = plan?.price?.takeIf { it > 0 } ?: c.price
    Column { Bar("Renew", "${c.name}, ${c.ppp}", { vm.back() })
        Page(bottom = { Err(err); if (err.isNotEmpty()) Spacer(Modifier.height(10.dp)); Btn("Renew for ${if (months == "12") "1 year" else plural(months.toInt(), "month")}", icon = "renew", busy = busy) { busy = true; err = ""
            vm.act("renew", JSONObject().put("ppp", c.ppp).put("price", price).put("paid", paid.toDoubleOrNull() ?: 0.0).put("sms", sms).put("note", note).put("plan_id", plan?.id ?: "").put("months", months.toInt()), c.ppp, fail = { busy = false; err = it }) { vm.back() } } }) {
            Card { Facts(listOf((if ((c.daysLeft ?: 0) < 0) "Expired" else "Expires") to dLong(c.due), "Total due" to if (c.owes) rs(c.total) else "All clear")) }
            T("Period", size = 14, w = 700); Seg(listOf("1" to "1 month", "3" to "3", "6" to "6", "12" to "1 year"), months) { months = it }
            Pick("Package", plan?.let { "${it.name}, ${rs(it.price)}" } ?: "${c.pack} (current)", listOf<Plan?>(null) + vm.plans, { p -> p?.let { "${it.name}, ${rs(it.price)}" } ?: "${c.pack} (current)" }) { plan = it }
            Field("Amount received now", paid, hint = "0", note = "Leave empty to renew without a payment. ${rs(price * months.toInt())} for this period.", kb = KeyboardType.Number, prefix = "Rs ") { paid = it.filter { ch -> ch.isDigit() }.take(7) }
            Field("Remarks", note, last = true) { note = it }
            Card { Toggle("Send SMS", c.phone.ifEmpty { "No phone number is saved" }, sms, c.phone.isNotEmpty()) { sms = it } }
        } }
}
