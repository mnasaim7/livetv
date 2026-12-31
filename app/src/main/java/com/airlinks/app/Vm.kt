package com.airlinks.app

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

/** Asks for the customers of partial locations too */
val PARTS = mapOf("parts" to "1")
data class Scr(val id: String, val arg: String = "", val title: String = "")
class Toast(val text: String, val bad: Boolean)
class Detail {
    var ledger by mutableStateOf<JSONObject?>(null)
    var net by mutableStateOf<JSONObject?>(null)
    var onu by mutableStateOf<JSONObject?>(null)
    var error by mutableStateOf("")
    var busy by mutableStateOf(false)
}
class Plan(val id: String, val name: String, val price: Double)

class Vm(app: Application) : AndroidViewModel(app) {
    var me by mutableStateOf<Me?>(null); private set
    var allLocs by mutableStateOf<List<String>>(emptyList()); private set
    var permList by mutableStateOf<List<Pair<String, String>>>(emptyList()); private set
    var dash by mutableStateOf<Dash?>(null); private set
    var onus by mutableStateOf<List<Onu>>(emptyList()); private set
    var onuAt by mutableStateOf(""); private set
    var router by mutableStateOf<Router?>(null); private set
    var loading by mutableStateOf(false); private set
    var error by mutableStateOf(""); private set
    var stale by mutableStateOf(false); private set          // showing saved data without internet
    var plans by mutableStateOf<List<Plan>>(emptyList()); private set
    val details = mutableStateMapOf<String, Detail>()
    val usage = mutableStateMapOf<String, JSONObject>()

    var pushOn by mutableStateOf(Push.on); private set
    var tab by mutableStateOf("home")
    val stack = mutableStateListOf<Scr>()
    var sort by mutableStateOf("due"); var wantSearch by mutableStateOf(false)
    var filter by mutableStateOf("all"); var query by mutableStateOf(""); var place by mutableStateOf("")
    var theme by mutableStateOf(Store.theme); private set
    var hide by mutableStateOf(Store.hideMoney); private set
    var locked by mutableStateOf(Store.appLock && Store.user.isNotEmpty())
    var toast by mutableStateOf<Toast?>(null); private set
    var seen by mutableStateOf(Store.alertsSeen); private set
    private var tj: Job? = null

    init {
        Updater.clean(app); Updater.check(true)
        if (Store.user.isNotEmpty()) {
            Store.readData("me")?.let { runCatching { readMe(JSONObject(it)) } }
            Store.readData("dash")?.let { runCatching { dash = Dash(JSONObject(it)) } }
            Store.readData("onus")?.let { runCatching { readOnus(JSONObject(it)) } }
            if (me != null) { refresh(); loadMe(); Watch.start(app); viewModelScope.launch { Push.sync(app, true); pushOn = Push.on; follow = Push.follow } } else signOut()
        }
        viewModelScope.launch { while (true) { delay(60_000); if (me != null && visible && !loading) { runCatching { router = Router(Api.call("router")).also { Watch.onRouter(getApplication(), it) } }; if (++tick % 3 == 0) { refresh(false); loadMe() } } } }
    }
    @Volatile var visible = false; private var tick = 0

    /* ---------- live ---------- */
    val link = Live(this); var live by mutableStateOf(false); private set; var rev by mutableIntStateOf(0); private set
    private var up: HashSet<String>? = null; private var rays: HashMap<String, Pair<Boolean, Double?>>? = null
    var follow by mutableStateOf(Push.follow); private set
    init { viewModelScope.launch { link.run() } }
    fun quiet() { live = false; up = null; rays = null }
    private fun lay(d: Dash?) { if (me?.onuOnly == true) { val on = onus.filter { it.online }.map { it.ppp.lowercase() }.toSet(); d?.rows?.forEach { it.online = it.ppp.lowercase() in on }; return }; val u = up ?: return; d?.active?.forEach { c -> val on = c.ppp.lowercase() in u; if (c.online != null || on) c.online = on } }
    private fun lay(l: List<Onu>) { val m = rays ?: return; l.forEach { o -> m[o.mac]?.let { (on, rx) -> if (o.online && !on) o.offSince = pkText(); o.online = on; if (rx != null) o.rx = rx } } }
    fun hear(j: JSONObject) {
        when (j.str("t")) {
            "all" -> {
                up = j.optJSONArray("ppp")?.let { a -> HashSet<String>().apply { for (i in 0 until a.length()) add(a.optString(i).lowercase()) } }
                rays = j.optJSONObject("onu")?.let { o -> HashMap<String, Pair<Boolean, Double?>>().apply { o.keys().forEach { k -> o.optJSONArray(k)?.let { put(k, (it.optInt(0) == 1) to (if (it.isNull(1)) null else it.optDouble(1))) } } } }
                live = up != null; lay(dash); lay(onus); j.optJSONObject("router")?.let { route(it) }
            }
            "ppp" -> { val k = j.str("n").lowercase(); val on = j.optInt("on") == 1; up?.let { if (on) it.add(k) else it.remove(k) }; customer(k)?.online = on
                if (stack.lastOrNull()?.let { it.id == "customer" && it.arg.equals(k, true) } == true) viewModelScope.launch { delay(2_500); runCatching { detail(k).net = Api.call("netinfo", mapOf("ppp" to (customer(k)?.ppp ?: k))) } } }
            "onu" -> { val m = j.str("m"); val on = j.optInt("on") == 1; val rx = j.numOrNull("rx") ?: rays?.get(m)?.second; rays?.put(m, on to rx); beam(m, on, rx) }
            "router" -> j.optJSONObject("r")?.let { route(it) }
        }
        rev++
    }
    private fun beam(m: String, on: Boolean, rx: Double?) { onus.firstOrNull { it.mac == m }?.let { if (it.online && !on) it.offSince = pkText(); it.online = on; if (rx != null) it.rx = rx } }
    private fun pkText() = nowPk().withNano(0).toString().replace('T', ' ')
    private fun route(n: JSONObject) {
        val s = n.str("state"); if (s != "on" && s != "off") return
        val o = JSONObject(router?.j?.toString() ?: "{}"); val seen = HashSet<String>()
        val ev = (n.list("events") + o.list("events")).filter { seen.add(it.str("down_at")) }.sortedByDescending { it.str("down_at") }.take(15)
        o.put("state", s).put("seen_at", n.str("seen_at")).put("age", 0).put("events", org.json.JSONArray(ev)); up?.let { if (me?.locations?.contains("all") == true) o.put("connected", it.size) }
        router = Router(o).also { Watch.onRouter(getApplication(), it) }
    }
    /** The open customer page asks for this ONU every few seconds */
    suspend fun look(mac: String) { if (!live || !visible) return; val j = link.onu(mac) ?: return; val on = j.optInt("on") == 1; val rx = j.numOrNull("rx"); rays?.put(mac, on to rx); beam(mac, on, rx) }
    fun setFollow(ppp: String, on: Boolean, fail: () -> Unit) = act("ppp_watch", JSONObject().put("ppp", ppp).put("on", on), fail = { fail(); say(it, true) }) { viewModelScope.launch { Push.sync(getApplication(), true); follow = Push.follow } }
    /** The opening screen stays a moment, and up to 2.5 seconds while fresh numbers come in */
    var starting by mutableStateOf(true); private set
    init { viewModelScope.launch { delay(1200); var n = 0; while (me != null && !locked && loading && n++ < 13) delay(100); starting = false } }

    fun say(t: String, bad: Boolean = false) { tj?.cancel(); toast = Toast(t, bad); tj = viewModelScope.launch { delay(if (t.length > 60) 5500 else 3200); toast = null } }
    fun go(s: Scr) { if (stack.lastOrNull() != s) stack.add(s) }
    fun open(id: String, arg: String = "") = go(Scr(id, arg))
    fun back() { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) else if (tab != "home") tab = "home" }
    fun goTab(t: String) { stack.clear(); tab = t }
    fun setTheme2(t: String) { theme = t; Store.theme = t }
    fun toggleMoney() { hide = !hide; Store.hideMoney = hide }
    fun markSeen(k: String) { seen = k; Store.alertsSeen = k }

    private fun readMe(j: JSONObject) {
        me = Me(j.optJSONObject("user") ?: j)
        j.optJSONArray("locations")?.takeIf { j.has("user") }?.let { a -> allLocs = (0 until a.length()).map { a.optString(it) } }
        j.optJSONObject("perm_list")?.let { p -> permList = p.keys().asSequence().map { it to p.optString(it) }.toList() }
    }
    /** Asks the server what this person may do. Without it a change of access would only show after the next login. */
    fun loadMe(then: () -> Unit = {}) = viewModelScope.launch {
        val before = me ?: return@launch
        val j = runCatching { Api.call("me") }.getOrNull()
        if (j != null && me?.username == before.username && j.optJSONObject("user") != null && j.toString() != Store.readData("me")) {
            Store.saveData("me", j.toString()); readMe(j); val now = me!!
            if (now.onuOnly != before.onuOnly) { stack.clear(); details.clear(); if (now.onuOnly) { dash = null; Store.saveData("dash", "") } }
            if (now.onuOnly != before.onuOnly || now.onuSee != before.onuSee || now.onuAll != before.onuAll || now.locations != before.locations || now.part != before.part) { if (!now.onuSee) { onus = emptyList(); Store.saveData("onus", "") }; link.stop(); quiet(); Push.sync(getApplication(), true); while (loading) delay(200); refresh(false) }
        }
        then()
    }
    private fun readOnus(j: JSONObject) { val l = j.list("onus").map { Onu(it) }; lay(l); onus = l; onuAt = j.str("at") }

    fun login(u: String, p: String, done: (String?) -> Unit) = viewModelScope.launch {
        try {
            Api.login(u, p)
            val j = Api.call("me"); Store.saveData("me", j.toString()); readMe(j)
            tab = "home"; stack.clear(); Watch.start(getApplication()); done(null); refresh(); Push.sync(getApplication(), true); pushOn = Push.on; follow = Push.follow
        } catch (e: ApiError) { done(e.message) }
    }
    fun signOut() {
        viewModelScope.launch { runCatching { Api.call("logout") } ; Store.signOut() }
        Store.pass = ""; Watch.stop(getApplication())
        me = null; dash = null; onus = emptyList(); router = null; details.clear(); usage.clear(); stack.clear(); tab = "home"; error = ""; locked = false; plans = emptyList()
        filter = "all"; query = ""; place = ""; sort = "due"; link.stop(); quiet(); follow = emptySet()
    }

    fun refresh(show: Boolean = true) = viewModelScope.launch {
        if (loading) return@launch
        if (show || dash == null) loading = true
        if (me?.onuOnly == true) {                                                   // no customers, bills or amounts for this account
            val r = launch { runCatching { router = Router(Api.call("router")).also { Watch.onRouter(getApplication(), it) } } }
            try { val j = Api.call("onus"); Store.saveData("onus", j.toString()); readOnus(j); dash = fromOnus(); rev++; error = ""; stale = false }
            catch (e: ApiError) { if (e.code == 401) { signOut(); say("Please sign in again.", true) } else { error = e.message ?: ""; stale = onus.isNotEmpty() } }
            catch (e: Exception) { error = "The answer from the server could not be read." }
            r.join(); loading = false; return@launch
        }
        val r = launch { runCatching { router = Router(Api.call("router")).also { Watch.onRouter(getApplication(), it) } } }
        val o = launch { if (me?.onuSee == true) runCatching { val j = Api.call("onus"); Store.saveData("onus", j.toString()); readOnus(j) } }
        try {
            val j = Api.call("dashboard", PARTS); val n = Dash(j); runCatching { Watch.onDash(getApplication(), n, me) }; lay(n); dash = n; rev++; Store.saveData("dash", j.toString()); error = ""; stale = false
        } catch (e: ApiError) {
            if (e.code == 401) { signOut(); say("Please sign in again.", true) } else { error = e.message ?: ""; stale = dash != null }
        } catch (e: Exception) { error = "The answer from the server could not be read." }
        r.join(); o.join(); loading = false
    }

    /** An "ONU signal only" account gets no customers from the server. The same pages are filled with the name, the place and the state of the ONUs. */
    private fun fromOnus(): Dash {
        val now = nowPk().toString().take(19).replace('T', ' '); val a = org.json.JSONArray()
        onus.filter { it.ppp.isNotEmpty() }.distinctBy { it.ppp.lowercase() }.forEach { a.put(JSONObject().put("part", true).put("ppp", it.ppp).put("name", it.name).put("loc", it.loc).put("online", it.online)) }
        return Dash(JSONObject().put("month", now.take(7)).put("today", now.take(10)).put("generated_at", now).put("rows", a))
    }
    fun deny() = say("No access. Ask the Administrator.", true)
    fun customer(ppp: String): Customer? = dash?.by?.get(ppp.lowercase())
    fun detail(ppp: String): Detail = details.getOrPut(ppp.lowercase()) { Detail() }
    fun loadDetail(ppp: String) = viewModelScope.launch {
        val d = detail(ppp); if (d.busy) return@launch
        usage.keys.filter { it.startsWith("$ppp|") }.forEach { usage.remove(it) }
        d.busy = true; d.error = ""
        val shut = customer(ppp)?.part == true; val far = me?.onuOnly == true || customer(ppp) == null && onus.any { it.ppp.equals(ppp, true) }        // an ONU of another location: only its signal
        val a = launch { if (!far && !shut) try { d.ledger = Api.call("ledger", mapOf("ppp" to ppp, "price" to "${customer(ppp)?.price ?: 0.0}")) } catch (e: ApiError) { d.error = e.message ?: "" } }
        val b = launch { if (!far) runCatching { d.net = Api.call("netinfo", mapOf("ppp" to ppp)) } }
        val c = launch { runCatching { d.onu = Api.call("onu", mapOf("ppp" to ppp)) } }
        a.join(); b.join(); c.join(); d.busy = false
    }

    /** Sends a change, then loads fresh numbers */
    fun act(action: String, body: JSONObject, ppp: String = "", quiet: Boolean = false, fail: (String) -> Unit = {}, done: (JSONObject) -> Unit = {}) = viewModelScope.launch {
        try {
            val j = Api.call(action, body = body)
            if (!quiet) say(j.str("message").replace("Zima", "network").replace("zima", "network").ifEmpty { "Saved" })
            done(j); refresh(false); if (ppp.isNotEmpty()) loadDetail(j.str("ppp").ifEmpty { ppp })
        } catch (e: ApiError) {
            if (e.code == 401) { signOut(); say("Please sign in again.", true) } else { val m = (e.message ?: "Something went wrong.").replace("Zima", "network"); fail(m); if (e.offline) refresh(false) }
        }
    }
    suspend fun ask(action: String, body: JSONObject? = null): JSONObject = Api.call(action, body = body)
    fun loadPlans() = viewModelScope.launch { if (plans.isEmpty()) runCatching { plans = Api.call("plans").list("plans").map { Plan(it.str("id"), it.str("name"), it.num("price")) } }.onFailure { say(it.message ?: "Packages could not be loaded", true) } }

    fun handle(go: String) {
        if (me == null || go.isEmpty()) return
        when {
            go.startsWith("c:") && customer(go.drop(2)) == null && onus.any { it.ppp.equals(go.drop(2), true) } -> { goTab("network"); open("signal", go.drop(2)) }
            go.startsWith("c:") -> { goTab("customers"); open("customer", go.drop(2)) }
            go == "network" -> goTab("network")
            go.startsWith("map:") -> { goTab("network"); open("map", go.drop(4)) }
            go == "update" -> open("update")
            go == "susp" -> { filter = "suspended"; goTab("customers") }
            go == "due" -> { filter = "due"; goTab("customers") }
            go.startsWith("s:") -> go.drop(2).split("|").let { goTab("home"); if (it[0] in listOf("home", "customers", "network", "more")) goTab(it[0]) else open(it[0], it.getOrElse(1) { "" }) }
        }
    }
}
