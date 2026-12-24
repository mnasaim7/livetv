package com.nx.player.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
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
fun fieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Accent, unfocusedBorderColor = GlassBorder,
    focusedLabelColor = Accent, unfocusedLabelColor = TextDim, cursorColor = Accent,
    focusedContainerColor = Glass, unfocusedContainerColor = Glass,
    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
)

// ======================= Profiles =======================

@Composable
fun AccountsScreen(vm: AppViewModel) {
    Column(Modifier.fillMaxSize()) {
        if (vm.backStack.size > 1) TopBar("Profiles", onBack = { vm.back() })
        Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (vm.backStack.size <= 1) {
                Spacer(Modifier.height(24.dp))
                Logo(28)
                Spacer(Modifier.height(10.dp))
                Text("Who's watching?", color = TextDim, fontSize = 15.sp)
                Spacer(Modifier.height(20.dp))
            }
            vm.loginError?.let { Text(it, color = ErrorText, modifier = Modifier.padding(8.dp)) }
            if (vm.loggingIn) CircularProgressIndicator(color = Accent, modifier = Modifier.padding(8.dp))
            LazyColumn(
                Modifier.widthIn(max = 560.dp).fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(vm.accounts, key = { it.key }) { acc ->
                    val active = vm.account?.key == acc.key
                    FocusCard(onClick = { vm.login(acc) }, modifier = Modifier.fillMaxWidth(), selected = active, zoom = false) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Avatar(acc.name, 46)
                            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                                Text(acc.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(acc.username, color = TextDim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(acc.server, color = TextDim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (active) Badge("ACTIVE")
                            IconBtn(NxIcons.Delete, "Delete", tint = TextDim) { vm.deleteAccount(acc) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            RedButton("Add playlist", icon = NxIcons.Add, modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                vm.loginError = null
                vm.go(Screen.AddAccount)
            }
        }
    }
}

@Composable
fun Avatar(name: String, sizeDp: Int) {
    Box(
        Modifier.size(sizeDp.dp).clip(CircleShape).background(AccentBrush),
        contentAlignment = Alignment.Center,
    ) {
        Text(name.trim().take(1).uppercase().ifEmpty { "?" }, fontSize = (sizeDp * 0.42).sp, fontWeight = FontWeight.Bold, color = Color.White)
    }
}

// ======================= Add playlist (login) =======================

@Composable
fun AddAccountScreen(vm: AppViewModel) {
    var name by rememberSaveable { mutableStateOf("") }
    var server by rememberSaveable { mutableStateOf("") }
    var user by rememberSaveable { mutableStateOf("") }
    var pass by rememberSaveable { mutableStateOf("") }
    var m3u by rememberSaveable { mutableStateOf("") }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }
    val colors = fieldColors()
    val shape = RoundedCornerShape(14.dp)

    Column(Modifier.fillMaxSize()) {
        TopBar("", onBack = if (vm.accounts.isNotEmpty()) ({ vm.back(); Unit }) else null)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Logo(26)
            Spacer(Modifier.height(6.dp))
            Text("Sign in with your Xtream Codes account", color = TextDim, fontSize = 14.sp)
            Spacer(Modifier.height(20.dp))
            GlassBox(Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Playlist name") }, singleLine = true, shape = shape,
                        modifier = Modifier.fillMaxWidth(), colors = colors,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next))
                    OutlinedTextField(server, { server = it }, label = { Text("Server URL (http://host:port)") }, singleLine = true, shape = shape,
                        modifier = Modifier.fillMaxWidth(), colors = colors,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next))
                    OutlinedTextField(user, { user = it.trim() }, label = { Text("Username") }, singleLine = true, shape = shape,
                        modifier = Modifier.fillMaxWidth(), colors = colors,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next))
                    OutlinedTextField(pass, { pass = it.trim() }, label = { Text("Password") }, singleLine = true, shape = shape,
                        modifier = Modifier.fillMaxWidth(), colors = colors,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        HorizontalDivider(Modifier.weight(1f), color = GlassBorder)
                        Text("  or paste an M3U link  ", color = TextDim, fontSize = 12.sp)
                        HorizontalDivider(Modifier.weight(1f), color = GlassBorder)
                    }
                    OutlinedTextField(m3u, { v ->
                        m3u = v
                        Xtream.parseM3uLink(v)?.let { a ->
                            server = a.server; user = a.username; pass = a.password
                            if (name.isBlank()) name = a.name
                        }
                    }, label = { Text("M3U link (optional)") }, singleLine = true, shape = shape,
                        modifier = Modifier.fillMaxWidth(), colors = colors)

                    (localError ?: vm.loginError)?.let { Text(it, color = ErrorText, fontSize = 14.sp) }

                    if (vm.loggingIn) {
                        Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(color = Accent, modifier = Modifier.size(26.dp), strokeWidth = 3.dp)
                            Text("   Signing in...", color = TextDim)
                        }
                    } else {
                        RedButton("Sign in", modifier = Modifier.fillMaxWidth()) {
                            val s = Xtream.normalizeServer(server)
                            when {
                                s.isBlank() -> localError = "Please enter the server URL"
                                user.isBlank() || pass.isBlank() -> localError = "Please enter username and password"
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
            Spacer(Modifier.height(24.dp))
        }
    }
}

// ======================= Settings =======================

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val ctx = LocalContext.current
    val store = vm.store
    var buffer by rememberSaveable { mutableStateOf(store.bufferMs) }
    var hw by rememberSaveable { mutableStateOf(store.hardwareDecoding) }
    var dataSaver by rememberSaveable { mutableStateOf(store.dataSaver) }
    var hls by rememberSaveable { mutableStateOf(store.liveHls) }
    var autoNext by rememberSaveable { mutableStateOf(store.autoPlayNext) }
    var ext by rememberSaveable { mutableStateOf(store.externalPlayer) }

    Column(Modifier.fillMaxSize()) {
        TopBar("Settings", onBack = { vm.back() })
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // ---- Account ----
            vm.account?.let { acc ->
                SettingsGroup("Account", NxIcons.Person) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(acc.name, 52)
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            Text(acc.name, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(acc.username, color = TextDim, fontSize = 13.sp)
                        }
                        vm.userInfo?.let { Badge(it.status.uppercase()) }
                    }
                    Divider()
                    InfoRow("Server", acc.server)
                    vm.userInfo?.let { info ->
                        InfoRow("Expires", formatDate(info.expDate))
                        InfoRow("Connections", "${info.activeConnections} of ${info.maxConnections} in use")
                        if (info.isTrial) InfoRow("Plan", "Trial")
                    }
                    Divider()
                    Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        RedButton("Switch profile", modifier = Modifier.weight(1f), outlined = true) { vm.go(Screen.Accounts) }
                        RedButton("Log out", modifier = Modifier.weight(1f), icon = NxIcons.Logout) { vm.logout() }
                    }
                }
            }

            // ---- Playback ----
            SettingsGroup("Playback", NxIcons.Play) {
                OptionRow("Buffer size", "Auto grows the buffer by itself when your internet is slow") {
                    listOf(0 to "Auto", 3000 to "3s", 5000 to "5s", 10000 to "10s", 20000 to "20s").forEach { (v, l) ->
                        Chip(l, buffer == v) { buffer = v; store.bufferMs = v }
                    }
                }
                Divider()
                SwitchRow("Data saver", "Plays adaptive streams at up to 480p to save data and avoid buffering", dataSaver) {
                    dataSaver = it; store.dataSaver = it
                }
                Divider()
                OptionRow("Video decoder", "Switch to Software if a channel shows a black screen") {
                    Chip("Hardware", hw) { hw = true; store.hardwareDecoding = true }
                    Chip("Software", !hw) { hw = false; store.hardwareDecoding = false }
                }
                Divider()
                OptionRow("Live stream format", "Try HLS if live channels keep buffering") {
                    Chip("MPEG-TS", !hls) { hls = false; store.liveHls = false }
                    Chip("HLS", hls) { hls = true; store.liveHls = true }
                }
                Divider()
                SwitchRow("Auto-play next episode", "Start the next episode when one ends", autoNext) {
                    autoNext = it; store.autoPlayNext = it
                }
            }

            // ---- Player ----
            SettingsGroup("Player", NxIcons.LiveTv) {
                OptionRow("Default player", "External opens VLC, MX Player or another installed app") {
                    Chip("Built-in", !ext) { ext = false; store.externalPlayer = false }
                    Chip("External", ext) { ext = true; store.externalPlayer = true }
                }
            }

            // ---- Data ----
            SettingsGroup("Data", NxIcons.Refresh) {
                ActionRow(NxIcons.Refresh, "Refresh content", "Download the latest channels, movies and series") {
                    vm.refreshAll()
                    Toast.makeText(ctx, "Refreshing content...", Toast.LENGTH_SHORT).show()
                }
                Divider()
                ActionRow(NxIcons.History, "Clear watch history", "Removes recently watched and resume points") {
                    vm.clearHistory()
                    Toast.makeText(ctx, "Watch history cleared", Toast.LENGTH_SHORT).show()
                }
            }

            // ---- About ----
            SettingsGroup("About", NxIcons.Info) {
                InfoRow("App", "NX Player")
                InfoRow("Version", com.nx.player.BuildConfig.VERSION_NAME)
                Divider()
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Made with ", color = TextDim, fontSize = 14.sp)
                    Icon(NxIcons.Heart, "love", tint = Accent, modifier = Modifier.size(18.dp))
                    Text(" by ", color = TextDim, fontSize = 14.sp)
                    Text("Naveed Saim", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SettingsGroup(title: String, icon: ImageVector, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp)) {
            Icon(icon, null, tint = Accent, modifier = Modifier.size(18.dp))
            Text("  $title", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextDim)
        }
        GlassBox(Modifier.fillMaxWidth()) { content() }
    }
}

@Composable
private fun Divider() = HorizontalDivider(color = GlassBorder)

@Composable
private fun OptionRow(title: String, subtitle: String, chips: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        Text(subtitle, color = TextDim, fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { chips() }
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    FocusCard(onClick = { onChange(!checked) }, color = Color.Transparent, shape = RoundedCornerShape(0.dp), zoom = false, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text(subtitle, color = TextDim, fontSize = 12.sp)
            }
            Switch(
                checked = checked, onCheckedChange = onChange,
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Accent, uncheckedTrackColor = GlassStrong),
            )
        }
    }
}

@Composable
private fun ActionRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    FocusCard(onClick = onClick, color = Color.Transparent, shape = RoundedCornerShape(0.dp), zoom = false, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text(subtitle, color = TextDim, fontSize = 12.sp)
            }
            Icon(NxIcons.Chevron, null, tint = TextDim, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(label, color = TextDim, fontSize = 14.sp, modifier = Modifier.width(110.dp))
        Text(value, color = Color.White, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
