package com.nx.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nx.player.AppViewModel
import com.nx.player.Kind
import com.nx.player.Screen
import com.nx.player.Stream

@Composable
fun HomeScreen(vm: AppViewModel, onPlayLive: () -> Unit) {
    val acc = vm.account
    val info = vm.userInfo
    Column(Modifier.fillMaxSize().background(DarkBg)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Logo(22)
            Spacer(Modifier.weight(1f))
            IconBtn(NxIcons.Refresh, "Refresh") { acc?.let { vm.login(it) } }
            IconBtn(NxIcons.Settings, "Settings") { vm.go(Screen.Settings) }
            IconBtn(NxIcons.Logout, "Logout") { vm.logout() }
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(NxIcons.Person, null, tint = BrandRed, modifier = Modifier.size(20.dp))
                Text(
                    "  ${acc?.name ?: ""}" + if (info != null) "   ·   Expiry: ${formatDate(info.expDate)}" else "",
                    color = TextDim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            if (vm.loggingIn) Text("Server se connect ho raha hai...", color = TextDim, fontSize = 13.sp)
            vm.loginError?.let { Text("⚠ $it", color = Color(0xFFFF8A80), fontSize = 13.sp) }

            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val wide = maxWidth > 600.dp
                val tiles = listOf(
                    Triple("LIVE TV", NxIcons.LiveTv, Kind.LIVE),
                    Triple("MOVIES", NxIcons.Movie, Kind.MOVIE),
                    Triple("SERIES", NxIcons.Series, Kind.SERIES),
                )
                if (wide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        tiles.forEach { (t, i, k) ->
                            HomeTile(t, i, Modifier.weight(1f).aspectRatio(1.25f)) { vm.go(Screen.Browse(k)) }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        tiles.forEach { (t, i, k) ->
                            HomeTile(t, i, Modifier.fillMaxWidth().height(110.dp)) { vm.go(Screen.Browse(k)) }
                        }
                    }
                }
            }

            val recent = vm.recent
            if (recent.isNotEmpty()) {
                Text("Haal hi mein dekha", fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(recent.take(20), key = { it.favKey }) { s ->
                        RecentCard(s) {
                            when (s.kind) {
                                Kind.LIVE -> { vm.playLive(listOf(s), 0); onPlayLive() }
                                Kind.MOVIE -> vm.openMovie(s)
                                Kind.SERIES -> vm.openSeries(s)
                            }
                        }
                    }
                }
            }
            val favs = vm.favorites
            if (favs.isNotEmpty()) {
                Text("Favorites", fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(favs.take(30), key = { it.favKey }) { s ->
                        RecentCard(s) {
                            when (s.kind) {
                                Kind.LIVE -> {
                                    val lives = favs.filter { it.kind == Kind.LIVE }
                                    vm.playLive(lives, lives.indexOfFirst { it.favKey == s.favKey }); onPlayLive()
                                }
                                Kind.MOVIE -> vm.openMovie(s)
                                Kind.SERIES -> vm.openSeries(s)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun HomeTile(title: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    FocusCard(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(16.dp), color = Panel) {
        androidx.compose.foundation.layout.Box(
            Modifier.fillMaxSize().background(
                Brush.linearGradient(listOf(BrandRed.copy(alpha = 0.85f), Color(0xFF5A0408))),
            ),
        )
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, title, tint = Color.White, modifier = Modifier.size(48.dp))
            Spacer(Modifier.height(8.dp))
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.Black, color = Color.White)
        }
    }
}

@Composable
private fun RecentCard(s: Stream, onClick: () -> Unit) {
    val live = s.kind == Kind.LIVE
    FocusCard(onClick = onClick, modifier = Modifier.width(if (live) 150.dp else 110.dp)) {
        Column {
            Poster(
                s.icon, s.name,
                Modifier.fillMaxWidth().aspectRatio(if (live) 16f / 10f else 2f / 3f),
                contentScale = if (live) androidx.compose.ui.layout.ContentScale.Fit else androidx.compose.ui.layout.ContentScale.Crop,
            )
            Text(s.name, Modifier.padding(6.dp), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
