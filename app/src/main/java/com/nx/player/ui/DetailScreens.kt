package com.nx.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.nx.player.AppViewModel
import com.nx.player.Episode
import com.nx.player.Stream

@Composable
private fun Backdrop(url: String) {
    if (url.isBlank()) return
    Box(Modifier.fillMaxWidth().height(260.dp)) {
        AsyncImage(url, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().alpha(0.45f))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, DarkBg))))
    }
}

@Composable
private fun Meta(vararg parts: String) {
    val t = parts.filter { it.isNotBlank() }.joinToString("   ·   ")
    if (t.isNotBlank()) Text(t, color = TextDim, fontSize = 13.sp)
}

@Composable
private fun Field(label: String, value: String) {
    if (value.isBlank()) return
    Text(
        "$label: $value", color = Color(0xFFCCCCCC), fontSize = 13.sp,
        maxLines = 3, overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun MovieDetailScreen(vm: AppViewModel, s: Stream, onPlay: () -> Unit) {
    val info = vm.movieInfo
    val fav = vm.isFavorite(s)
    val resumeKey = "movie_${s.id}"
    @Suppress("UNUSED_VARIABLE") val tick = vm.resumeTick
    val pos = vm.store.resumePosition(resumeKey)
    val len = vm.store.resumeLength(resumeKey)

    Box(Modifier.fillMaxSize().background(DarkBg)) {
        Backdrop(info?.backdrop ?: "")
        Column(Modifier.fillMaxSize()) {
            TopBar("", onBack = { vm.back() })
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item {
                    Row {
                        Poster(info?.poster ?: s.icon, s.name, Modifier.width(140.dp).aspectRatio(2f / 3f))
                        Column(Modifier.padding(start = 16.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(info?.name ?: s.name, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            Meta(
                                info?.release?.take(4) ?: "",
                                info?.duration ?: "",
                                (info?.rating ?: s.rating).let { r -> if (r.isNotBlank() && r != "0") "★ $r" else "" },
                            )
                            Field("Genre", info?.genre ?: "")
                            Field("Director", info?.director ?: "")
                            if (vm.detailLoading) Text("Details load ho rahi hain...", color = TextDim, fontSize = 12.sp)
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val ext = info?.ext ?: s.ext.ifBlank { "mp4" }
                        if (pos > 0) {
                            RedButton("Resume ${formatTime(pos)}", icon = NxIcons.Play) {
                                vm.playMovie(s, ext); onPlay()
                            }
                            RedButton("Shuru se", outlined = true) {
                                vm.store.saveResume(resumeKey, 0, 0)
                                vm.playMovie(s, ext); onPlay()
                            }
                        } else {
                            RedButton("Play", icon = NxIcons.Play) { vm.playMovie(s, ext); onPlay() }
                        }
                        RedButton(if (fav) "Favorite ✓" else "Favorite", icon = if (fav) NxIcons.Heart else NxIcons.HeartOutline, outlined = true) {
                            vm.toggleFavorite(s)
                        }
                    }
                    if (pos > 0 && len > 0) {
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { (pos.toFloat() / len).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(3.dp), color = BrandRed, trackColor = Panel2,
                        )
                    }
                }
                item {
                    if (!info?.plot.isNullOrBlank()) Text(info!!.plot, color = Color(0xFFDDDDDD), fontSize = 14.sp, lineHeight = 20.sp)
                }
                item { Field("Cast", info?.cast ?: "") }
                vm.detailError?.let { e -> item { Text("⚠ $e", color = Color(0xFFFF8A80)) } }
            }
        }
    }
}

@Composable
fun SeriesDetailScreen(vm: AppViewModel, s: Stream, onPlay: () -> Unit) {
    val info = vm.seriesInfo
    val fav = vm.isFavorite(s)
    val seasons = info?.seasons?.keys?.toList() ?: emptyList()
    var seasonIdx by rememberSaveable(s.id) { mutableIntStateOf(0) }
    val season = seasons.getOrNull(seasonIdx)
    val episodes: List<Episode> = season?.let { info?.seasons?.get(it) } ?: emptyList()

    Box(Modifier.fillMaxSize().background(DarkBg)) {
        Backdrop(info?.backdrop ?: "")
        Column(Modifier.fillMaxSize()) {
            TopBar("", onBack = { vm.back() })
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val wide = maxWidth > 700.dp
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        Row {
                            Poster(info?.cover ?: s.icon, s.name, Modifier.width(if (wide) 160.dp else 120.dp).aspectRatio(2f / 3f))
                            Column(Modifier.padding(start = 16.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(info?.name ?: s.name, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                Meta(
                                    info?.release?.take(4) ?: "",
                                    if (seasons.isNotEmpty()) "${seasons.size} Season" else "",
                                    (info?.rating ?: s.rating).let { r -> if (r.isNotBlank() && r != "0") "★ $r" else "" },
                                )
                                Field("Genre", info?.genre ?: "")
                                Field("Cast", info?.cast ?: "")
                                if (vm.detailLoading) Text("Episodes load ho rahi hain...", color = TextDim, fontSize = 12.sp)
                                Spacer(Modifier.height(4.dp))
                                RedButton(if (fav) "Favorite ✓" else "Favorite", icon = if (fav) NxIcons.Heart else NxIcons.HeartOutline, outlined = true) {
                                    vm.toggleFavorite(s)
                                }
                            }
                        }
                    }
                    if (!info?.plot.isNullOrBlank()) item {
                        Text(info!!.plot, color = Color(0xFFDDDDDD), fontSize = 14.sp, lineHeight = 20.sp, maxLines = 6, overflow = TextOverflow.Ellipsis)
                    }
                    if (seasons.isNotEmpty()) item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(seasons) { i, n -> Chip("Season $n", i == seasonIdx) { seasonIdx = i } }
                        }
                    }
                    itemsIndexed(episodes, key = { i, e -> "$i-${e.id}" }) { i, e ->
                        EpisodeRow(vm, e) {
                            vm.playEpisodes(s, episodes, i); onPlay()
                        }
                    }
                    if (info != null && seasons.isEmpty()) item { Text("Is series mein abhi episodes nahi hain", color = TextDim) }
                    vm.detailError?.let { err -> item { Text("⚠ $err", color = Color(0xFFFF8A80)) } }
                }
            }
        }
    }
}

@Composable
private fun EpisodeRow(vm: AppViewModel, e: Episode, onClick: () -> Unit) {
    @Suppress("UNUSED_VARIABLE") val tick = vm.resumeTick
    val pos = vm.store.resumePosition("ep_${e.id}")
    val len = vm.store.resumeLength("ep_${e.id}")
    FocusCard(onClick = onClick, modifier = Modifier.fillMaxWidth(), zoom = false) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box {
                Poster(e.image, "${e.number}", Modifier.width(128.dp).aspectRatio(16f / 9f))
                if (pos > 0 && len > 0) {
                    LinearProgressIndicator(
                        progress = { (pos.toFloat() / len).coerceIn(0f, 1f) },
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp),
                        color = BrandRed, trackColor = Color.Black.copy(alpha = 0.5f),
                    )
                }
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    "E${e.number}" + if (e.title.isNotBlank()) "  ${e.title}" else "",
                    fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 14.sp,
                )
                if (e.duration.isNotBlank()) Text(e.duration, color = TextDim, fontSize = 12.sp)
                if (e.plot.isNotBlank()) Text(e.plot, color = TextDim, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            androidx.compose.material3.Icon(NxIcons.Play, null, tint = BrandRed, modifier = Modifier.size(28.dp))
        }
    }
}
