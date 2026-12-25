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
