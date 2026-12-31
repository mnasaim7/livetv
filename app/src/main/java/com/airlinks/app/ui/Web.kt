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
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.webkit.*
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.viewinterop.AndroidView

/** The network portal ("Sign in") and a customer's ONU page, inside the app */
@SuppressLint("SetJavaScriptEnabled")
@Composable fun Web(vm: Vm, s: Scr) {
    val dev = s.id == "device"; var home by remember { mutableStateOf(if (dev) "" else BuildConfig.PORTAL) }; val host = remember(home) { Uri.parse(home).host ?: "" }
    var err by remember { mutableStateOf("") }; var turn by remember { mutableIntStateOf(0) }; var auth by remember { mutableStateOf<HttpAuthHandler?>(null) }; var tries by remember { mutableIntStateOf(0) }
    var web by remember { mutableStateOf<WebView?>(null) }; var pct by remember { mutableIntStateOf(0) }; var fail by remember { mutableStateOf(false) }; var pick by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    val files = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r -> pick?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(r.resultCode, r.data)); pick = null }
    // a device opens with a link from the server that works for two hours
    LaunchedEffect(turn) { if (dev && home.isEmpty()) try { home = vm.ask("device_link", JSONObject().put("ip", s.arg)).str("url"); if (home.isEmpty()) err = "The server did not send a link." } catch (e: ApiError) { err = e.message ?: "The server did not answer." } }
    val again = { fail = false; err = ""; pct = 0; tries = 0; if (dev) { web = null; home = ""; turn++ } else web?.loadUrl(home) }
    val first = { val l = web?.copyBackForwardList(); l != null && l.currentIndex > 0 && Uri.parse(l.getItemAtIndex(l.currentIndex - 1).url).path.orEmpty().startsWith("/_") }      // never back to the connecting page
    BackHandler { if (web?.canGoBack() == true && !fail && !first()) web?.goBack() else vm.back() }
    Column(Modifier.fillMaxSize().imePadding()) {
        Bar(if (s.id == "portal") "Sign in" else s.title, if (dev) s.arg else "", { vm.back() }) { IcoBtn("renew", "Refresh") { if (fail || err.isNotEmpty() || web?.url.isNullOrEmpty()) again() else web?.reload() } }
        Box(Modifier.fillMaxWidth().height(3.dp)) { if (pct in 1..99) Box(Modifier.fillMaxHeight().fillMaxWidth(pct / 100f).background(pal.brand)) }
        Box(Modifier.weight(1f).fillMaxWidth().navigationBarsPadding()) {
            if (home.isNotEmpty()) key(home) { AndroidView({ c -> WebView(c).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                settings.apply { javaScriptEnabled = true; domStorageEnabled = true; useWideViewPort = true; loadWithOverviewMode = true; builtInZoomControls = true; displayZoomControls = false; allowFileAccess = false; allowContentAccess = false; mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW; setSupportMultipleWindows(false) }
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
                        val h = r.url.host ?: ""
                        if (dev && !BuildConfig.QA && (r.url.scheme == "http" && h == host || h == s.arg)) { v.loadUrl(r.url.buildUpon().scheme("https").encodedAuthority(host).build().toString()); return true }      // the device names itself by its own address
                        if ((r.url.scheme == "https" || BuildConfig.QA) && (h == host || h.endsWith("." + host.substringAfter('.')))) return false
                        try { c.startActivity(Intent(Intent.ACTION_VIEW, r.url)) } catch (_: ActivityNotFoundException) { }; return true
                    }
                    override fun onReceivedError(v: WebView, r: WebResourceRequest, e: WebResourceError) { if (r.isForMainFrame) fail = true }
                    override fun onReceivedHttpAuthRequest(v: WebView, h: HttpAuthHandler, host: String, realm: String) { if (dev) { auth?.cancel(); auth = h } else h.cancel() }
                    override fun onPageFinished(v: WebView, u: String) { pct = 100; CookieManager.getInstance().flush() }
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(v: WebView, p: Int) { pct = p }
                    override fun onShowFileChooser(v: WebView, cb: ValueCallback<Array<Uri>>, p: FileChooserParams): Boolean { pick?.onReceiveValue(null); pick = cb; return try { files.launch(p.createIntent()); true } catch (_: ActivityNotFoundException) { pick = null; false } }
                }
                setDownloadListener { u, _, _, _, _ -> if (u.startsWith("https")) runCatching { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) } }
                loadUrl(home); web = this
            } }, Modifier.fillMaxSize(), onRelease = { it.stopLoading(); it.destroy() }) }
            if (fail || err.isNotEmpty()) Column(Modifier.fillMaxSize().background(pal.bg).padding(28.dp), Arrangement.spacedBy(14.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) { Empty("The page did not open", err.ifEmpty { "Check the internet connection and try again." }); Btn("Try again", Modifier.widthIn(max = 320.dp), "renew") { again() } }
            else if (home.isEmpty() || pct < 30) Box(Modifier.fillMaxSize().background(pal.bg), Alignment.Center) { Wifi(if (dev) "Connecting to the device" else "Opening") }
        }
    }
    auth?.let { h -> var u by remember(h) { mutableStateOf("") }; var p by remember(h) { mutableStateOf("") }; var show by remember(h) { mutableStateOf(false) }; val send = { tries++; h.proceed(u.trim(), p); auth = null }
        Sheet("Device login", { h.cancel(); auth = null }, "The username and password of this device") {
            if (tries > 0) Err("The device did not accept that. Try again.")
            Field("Username", u, kb = KeyboardType.Ascii, lead = "user") { u = it }
            Field("Password", p, kb = KeyboardType.Password, last = true, lead = "lock", vt = if (show) VisualTransformation.None else PasswordVisualTransformation(), onDone = send, trail = { IconButton({ show = !show }) { Ic(if (show) "eyeoff" else "eye", tint = pal.mut, desc = if (show) "Hide password" else "Show password") } }) { p = it }
            Btn("Log in", onClick = send)
        } }
}

/** The live map of the network: the page of the billing server, with the login of this app */
@SuppressLint("SetJavaScriptEnabled")
@Composable fun LiveMap(vm: Vm, cut: String) {
    var web by remember { mutableStateOf<WebView?>(null) }; var turn by remember { mutableIntStateOf(0) }; var ready by remember { mutableStateOf(false) }; var shown by remember { mutableStateOf(false) }; var err by remember { mutableStateOf("") }
    val dark = pal.dark; val home = remember { BuildConfig.BASE + "livemap.php?app=1&theme=" + (if (dark) "dark" else "light") + if (cut.isNotEmpty()) "&cut=" + Uri.encode(cut) else "" }; val host = Uri.parse(home).host
    var ask by remember { mutableStateOf<Pair<String, GeolocationPermissions.Callback>?>(null) }
    val place = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r -> ask?.let { (o, cb) -> cb.invoke(o, r.values.any { it }, false) }; ask = null }
    LaunchedEffect(turn) { ready = false; err = ""; try { vm.ask("me"); CookieManager.getInstance().run { setAcceptCookie(true); setCookie(BuildConfig.BASE, Store.cookie + "; path=/" + if (BuildConfig.QA) "" else "; Secure; HttpOnly"); flush() }; ready = true } catch (e: ApiError) { err = e.message ?: "The server did not answer." } }
    BackHandler { val w = web; if (w == null || !shown || err.isNotEmpty()) vm.back() else w.evaluateJavascript("!!(window.goBack&&window.goBack())") { if (it != "true") vm.back() } }
    Box(Modifier.fillMaxSize().background(pal.bg).statusBarsPadding().navigationBarsPadding()) {
        if (ready) key(turn) { AndroidView({ c -> WebView(c).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT); setBackgroundColor(android.graphics.Color.TRANSPARENT)
            settings.apply { javaScriptEnabled = true; domStorageEnabled = true; allowFileAccess = false; allowContentAccess = false; mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW; setGeolocationEnabled(true); setSupportMultipleWindows(false); textZoom = 100 }
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
                    val u = r.url
                    if (u.scheme == "airlinks") { when (u.host) { "back" -> vm.back(); "login" -> turn++; "customer" -> u.getQueryParameter("ppp")?.let { p -> if (vm.customer(p) != null) vm.open("customer", p) else vm.open("signal", p) } }; return true }
                    if (u.host == host && u.path.orEmpty().endsWith("livemap.php")) return false
                    if (u.scheme in listOf("https", "tel")) try { c.startActivity(Intent(if (u.scheme == "tel") Intent.ACTION_DIAL else Intent.ACTION_VIEW, u)) } catch (_: ActivityNotFoundException) { }
                    return true
                }
                override fun onReceivedError(v: WebView, r: WebResourceRequest, e: WebResourceError) { if (r.isForMainFrame) err = "Check the internet connection and try again." }
                override fun onReceivedHttpError(v: WebView, r: WebResourceRequest, e: WebResourceResponse) { if (r.isForMainFrame) err = if (e.statusCode == 404) "The Administrator has to put the new billing files on the server first." else "The server did not answer properly (code ${e.statusCode})." }
                override fun onPageFinished(v: WebView, u: String) { shown = true }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onGeolocationPermissionsShowPrompt(origin: String, cb: GeolocationPermissions.Callback) {
                    if (Uri.parse(origin).host != host) { cb.invoke(origin, false, false); return }
                    val p = arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION)
                    if (p.any { c.checkSelfPermission(it) == android.content.pm.PackageManager.PERMISSION_GRANTED }) cb.invoke(origin, true, false) else { ask = origin to cb; place.launch(p) }
                }
            }
            loadUrl(home); web = this
        } }, Modifier.fillMaxSize(), onRelease = { web = null; it.stopLoading(); it.destroy() }) }
        if (err.isNotEmpty()) Column(Modifier.fillMaxSize().background(pal.bg)) { Bar("Live map", onBack = { vm.back() }); Column(Modifier.fillMaxSize().padding(28.dp), Arrangement.spacedBy(14.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) { Empty("The map did not open", err); Btn("Try again", Modifier.widthIn(max = 320.dp), "renew") { shown = false; turn++ } } }
        else if (!shown) Box(Modifier.fillMaxSize().background(pal.bg), Alignment.Center) { Wifi("Opening the live map") }
    }
}
