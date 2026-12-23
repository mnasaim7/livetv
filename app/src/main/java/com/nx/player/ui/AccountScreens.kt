package com.nx.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nx.player.Account
import com.nx.player.AppViewModel
import com.nx.player.Screen
import com.nx.player.Xtream

@Composable
fun Logo(size: Int = 30) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size((size * 1.3).dp).background(BrandRed, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) { Icon(NxIcons.Play, null, tint = Color.White, modifier = Modifier.size((size * 0.9).dp)) }
        Text("  NX ", fontSize = size.sp, fontWeight = FontWeight.Black, color = Color.White)
        Text("PLAYER", fontSize = size.sp, fontWeight = FontWeight.Black, color = BrandRed)
    }
}

@Composable
fun AccountsScreen(vm: AppViewModel) {
    Column(Modifier.fillMaxSize().background(DarkBg)) {
    if (vm.backStack.size > 1) TopBar("Manage Profile", onBack = { vm.back() })
    Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(16.dp))
        Logo()
        Spacer(Modifier.height(20.dp))
        Text("Apni playlist chunein", color = TextDim)
        Spacer(Modifier.height(12.dp))
        vm.loginError?.let { Text(it, color = Color(0xFFFF8A80), modifier = Modifier.padding(8.dp)) }
        if (vm.loggingIn) CircularProgressIndicator(color = BrandRed, modifier = Modifier.padding(8.dp))
        LazyColumn(
            Modifier.widthIn(max = 560.dp).fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(vm.accounts, key = { it.key }) { acc ->
                FocusCard(onClick = { vm.login(acc) }, modifier = Modifier.fillMaxWidth(), zoom = false) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(NxIcons.Person, null, tint = BrandRed, modifier = Modifier.size(34.dp))
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(acc.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${acc.username} · ${acc.server}", color = TextDim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconBtn(NxIcons.Delete, "Delete", tint = TextDim) { vm.deleteAccount(acc) }
                    }
                }
            }
        }
        RedButton("Nayi playlist add karein", icon = NxIcons.Add, modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
            vm.loginError = null
            vm.go(Screen.AddAccount)
        }
    }
    }
}

@Composable
fun AddAccountScreen(vm: AppViewModel) {
    var name by rememberSaveable { mutableStateOf("") }
    var server by rememberSaveable { mutableStateOf("") }
    var user by rememberSaveable { mutableStateOf("") }
    var pass by rememberSaveable { mutableStateOf("") }
    var m3u by rememberSaveable { mutableStateOf("") }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = BrandRed, focusedLabelColor = BrandRed, cursorColor = BrandRed,
    )

    Column(Modifier.fillMaxSize().background(DarkBg)) {
        TopBar("Playlist add karein", onBack = if (vm.accounts.isNotEmpty()) ({ vm.back(); Unit }) else null)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Logo(26)
            Spacer(Modifier.height(18.dp))
            Column(Modifier.widthIn(max = 560.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Xtream Codes login", fontWeight = FontWeight.Bold, color = Color.White)
                OutlinedTextField(name, { name = it }, label = { Text("Playlist ka naam (marzi ka)") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), colors = fieldColors,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next))
                OutlinedTextField(server, { server = it }, label = { Text("Server URL (masalan http://abc.com:8080)") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), colors = fieldColors,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next))
                OutlinedTextField(user, { user = it.trim() }, label = { Text("Username") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), colors = fieldColors,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next))
                OutlinedTextField(pass, { pass = it.trim() }, label = { Text("Password") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), colors = fieldColors,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done))

                Text("Ya M3U link paste karein (get.php?username=...&password=...)", color = TextDim, fontSize = 13.sp)
                OutlinedTextField(m3u, { v ->
                    m3u = v
                    Xtream.parseM3uLink(v)?.let { a ->
                        server = a.server; user = a.username; pass = a.password
                        if (name.isBlank()) name = a.name
                    }
                }, label = { Text("M3U link (optional)") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), colors = fieldColors)

                (localError ?: vm.loginError)?.let { Text(it, color = Color(0xFFFF8A80)) }

                Spacer(Modifier.height(6.dp))
                if (vm.loggingIn) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(color = BrandRed, modifier = Modifier.size(28.dp))
                        Text("  Login ho raha hai...", color = TextDim)
                    }
                } else {
                    RedButton("LOGIN", modifier = Modifier.fillMaxWidth()) {
                        val s = Xtream.normalizeServer(server)
                        when {
                            s.isBlank() -> localError = "Server URL likhein"
                            user.isBlank() || pass.isBlank() -> localError = "Username aur password likhein"
                            else -> {
                                localError = null
                                val n = name.ifBlank { android.net.Uri.parse(s).host ?: "Playlist" }
                                vm.login(Account(n, s, user, pass))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val store = vm.store
    var buffer by rememberSaveable { mutableStateOf(store.bufferMs) }
    var hw by rememberSaveable { mutableStateOf(store.hardwareDecoding) }
    var hls by rememberSaveable { mutableStateOf(store.liveHls) }
    var autoNext by rememberSaveable { mutableStateOf(store.autoPlayNext) }
    var ext by rememberSaveable { mutableStateOf(store.externalPlayer) }

    Column(Modifier.fillMaxSize().background(DarkBg)) {
        TopBar("Settings", onBack = { vm.back() })
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Section("Buffer (internet slow ho to zyada rakhein)") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1000 to "1 sec", 3000 to "3 sec", 5000 to "5 sec", 10000 to "10 sec").forEach { (v, label) ->
                        Chip(label, buffer == v) { buffer = v; store.bufferMs = v }
                    }
                }
            }
            Section("Video decoder") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Hardware (tez)", hw) { hw = true; store.hardwareDecoding = true }
                    Chip("Software", !hw) { hw = false; store.hardwareDecoding = false }
                }
            }
            Section("Live TV format") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("MPEG-TS (.ts)", !hls) { hls = false; store.liveHls = false }
                    Chip("HLS (.m3u8)", hls) { hls = true; store.liveHls = true }
                }
            }
            Section("Series mein agla episode khud chalayein") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("On", autoNext) { autoNext = true; store.autoPlayNext = true }
                    Chip("Off", !autoNext) { autoNext = false; store.autoPlayNext = false }
                }
            }
            Section("Player") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("NX Player (andar)", !ext) { ext = false; store.externalPlayer = false }
                    Chip("External player (VLC/MX)", ext) { ext = true; store.externalPlayer = true }
                }
            }
            vm.account?.let { acc ->
                Section("Account") {
                    val info = vm.userInfo
                    InfoLine("Playlist", acc.name)
                    InfoLine("Username", acc.username)
                    InfoLine("Server", acc.server)
                    if (info != null) {
                        InfoLine("Status", info.status + if (info.isTrial) " (Trial)" else "")
                        InfoLine("Expiry", formatDate(info.expDate))
                        InfoLine("Connections", "${info.activeConnections} / ${info.maxConnections}")
                    }
                }
            }
            InfoLine("App version", com.nx.player.BuildConfig.VERSION_NAME)
            RedButton("Logout / playlist badlein", icon = NxIcons.Logout, outlined = true) { vm.logout() }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, fontWeight = FontWeight.Bold, color = Color.White)
        content()
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    FocusCard(onClick = onClick, shape = RoundedCornerShape(20.dp), selected = selected, color = Panel2, zoom = false) {
        Text(text, Modifier.padding(horizontal = 14.dp, vertical = 9.dp), color = if (selected) Color.White else TextDim, fontSize = 14.sp)
    }
}

@Composable
fun InfoLine(label: String, value: String) {
    Row {
        Text("$label: ", color = TextDim, fontSize = 14.sp)
        Text(value, color = Color.White, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
