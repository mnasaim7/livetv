package com.nx.player.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.nx.player.AppViewModel
import com.nx.player.CAT_ALL
import com.nx.player.CAT_FAV
import com.nx.player.CAT_RECENT
import com.nx.player.CAT_UNCAT
import com.nx.player.Kind
import com.nx.player.Screen
import com.nx.player.SortMode
import com.nx.player.Stream
import com.nx.player.Tab
import kotlinx.coroutines.delay
import java.text.NumberFormat

private fun fmt(n: Int): String = NumberFormat.getIntegerInstance().format(n)

// ======================= Splash =======================

@Composable
fun SplashScreen() {
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            LogoMark(96.dp)
            Spacer(Modifier.height(20.dp))
            Row {
                Text("NX", fontSize = 36.sp, fontWeight = FontWeight.Black, color = Color.White)
                Text(" Player", fontSize = 36.sp, fontWeight = FontWeight.Light, color = Color.White)
            }
            Text("Live TV · Movies · Series", color = TextDim, fontSize = 14.sp)
        }
        LinearProgressIndicator(
            color = Accent, trackColor = GlassStrong,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 64.dp).width(140.dp).clip(RoundedCornerShape(4.dp)),
        )
    }
}

// ======================= Main (tabs) =======================

@Composable
fun MainScreen(vm: AppViewModel, onPlay: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        when (vm.tab) {
            Tab.HOME -> HomeTab(vm, onPlay)
            Tab.MOVIES -> VodTab(vm, Kind.MOVIE)
            Tab.SERIES -> VodTab(vm, Kind.SERIES)
            Tab.LIVE -> LiveTab(vm)
        }
        BottomNav(vm, Modifier.align(Alignment.BottomCenter))
    }
}

private val navItems = listOf(
    Triple(Tab.HOME, NxIcons.Home, "Home"),
    Triple(Tab.LIVE, NxIcons.LiveTv, "Live TV"),
    Triple(Tab.MOVIES, NxIcons.Reel, "Movies"),
    Triple(Tab.SERIES, NxIcons.Clapper, "Series"),
)

/** Footer ka shape: upar gol kone aur beech mein gol khancha (notch). */
private class NotchShape(private val notchRadius: Dp, private val corner: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = with(density) { notchRadius.toPx() }
        val c = with(density) { corner.toPx() }
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val p = Path().apply {
            moveTo(0f, c)
            quadraticBezierTo(0f, 0f, c, 0f)
            lineTo(cx - r * 1.7f, 0f)
            cubicTo(cx - r * 0.95f, 0f, cx - r * 1.1f, r * 1.02f, cx, r * 1.02f)
            cubicTo(cx + r * 1.1f, r * 1.02f, cx + r * 0.95f, 0f, cx + r * 1.7f, 0f)
            lineTo(w - c, 0f)
            quadraticBezierTo(w, 0f, w, c)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        return Outline.Generic(p)
    }
}

/** Neeche ka menu: 4 tabs + beech mein utha hua gol Live TV button. */
@Composable
private fun BottomNav(vm: AppViewModel, modifier: Modifier) {
    val notch = NotchShape(40.dp, 26.dp)
    Box(modifier.fillMaxWidth().height(104.dp)) {
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(74.dp)
                .clip(notch).background(Sheet).border(1.dp, GlassBorder, notch),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NavItem(vm, Tab.HOME, NxIcons.Home, "Home", Modifier.weight(1f))
            NavItem(vm, Tab.MOVIES, NxIcons.Reel, "Movies", Modifier.weight(1f))
            Spacer(Modifier.width(92.dp))
            NavItem(vm, Tab.SERIES, NxIcons.Clapper, "Series", Modifier.weight(1f))
            FocusCard(
                onClick = { vm.go(Screen.Accounts) }, color = Color.Transparent, outlined = false, zoom = false,
                shape = RoundedCornerShape(16.dp), modifier = Modifier.weight(1f).height(60.dp),
            ) {
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Avatar(vm.account?.name ?: "N", 26)
                    Spacer(Modifier.height(4.dp))
                    Text("Profile", fontSize = 11.sp, color = TextDim)
                }
            }
        }
        // Beech ka utha hua gol button
        val liveSel = vm.tab == Tab.LIVE
        FocusCard(
            onClick = { vm.tab = Tab.LIVE }, shape = CircleShape, color = Color.Transparent, outlined = false,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 2.dp).size(74.dp),
        ) {
            Box(Modifier.matchParentSize().background(AccentBrush))
            if (liveSel) Box(Modifier.matchParentSize().border(3.dp, Color.White, CircleShape))
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(NxIcons.LiveTv, "Live TV", tint = Color.White, modifier = Modifier.size(28.dp))
                Text("Live TV", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

@Composable
private fun NavItem(vm: AppViewModel, tab: Tab, icon: ImageVector, label: String, modifier: Modifier) {
    val sel = vm.tab == tab
    FocusCard(
        onClick = { vm.tab = tab }, color = Color.Transparent, outlined = false, zoom = false,
        shape = RoundedCornerShape(16.dp), modifier = modifier.height(60.dp),
    ) {
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, label, tint = if (sel) Color.White else TextDim, modifier = Modifier.size(24.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, fontSize = 11.sp, color = if (sel) Color.White else TextDim, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
            Box(Modifier.padding(top = 3.dp).size(width = 16.dp, height = 3.dp).clip(CircleShape).background(if (sel) AccentBrush else androidx.compose.ui.graphics.SolidColor(Color.Transparent)))
        }
    }
}

/** Har tab ka header. */
@Composable
private fun Header(vm: AppViewModel, title: String, subtitle: String?, onSearch: () -> Unit, actions: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 14.dp, top = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 26.sp, fontWeight = FontWeight.Black, color = Color.White, maxLines = 1)
            if (subtitle != null) Text(subtitle, fontSize = 13.sp, color = TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            actions()
            GlassIcon(NxIcons.Search, "Search", onClick = onSearch)
            GlassIcon(NxIcons.Settings, "Settings") { vm.go(Screen.Settings) }
        }
    }
}

private val navBarSpace = 112.dp

// ======================= Home =======================

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeTab(vm: AppViewModel, onPlay: () -> Unit) {
    val movies = vm.data[Kind.MOVIE]
    val series = vm.data[Kind.SERIES]
    val live = vm.data[Kind.LIVE]
    val newMovies = remember(movies) { movies?.newest?.take(20) ?: emptyList() }
    val newSeries = remember(series) { series?.newest?.take(20) ?: emptyList() }
    val featured = remember(newMovies, newSeries) {
        val out = mutableListOf<Stream>()
        for (i in 0 until 5) {
            newMovies.getOrNull(i)?.let { out.add(it) }
            newSeries.getOrNull(i)?.let { out.add(it) }
        }
        out.filter { it.icon.isNotBlank() }.take(6)
    }

    // Header aur slideshow apni jagah ruke rehte hain; sirf neeche ka hissa scroll hota hai
    Column(Modifier.fillMaxSize()) {
        Header(vm, "NX Player", vm.account?.let { "Welcome back, ${it.name}" }, onSearch = { vm.go(Screen.Category(Kind.MOVIE, CAT_ALL, search = true)) })
        vm.loginError?.let { e ->
            Text("Offline: $e. Showing saved content.", color = ErrorText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
        }
        if (featured.isNotEmpty()) Hero(vm, featured, onPlay)
    LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(top = 4.dp, bottom = navBarSpace)) {

        if (movies == null && series == null) {
            item {
                Column(Modifier.fillMaxWidth().padding(36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (vm.loading[Kind.MOVIE] == true || vm.loading[Kind.SERIES] == true) {
                        LinearProgressIndicator(color = Accent, trackColor = GlassStrong, modifier = Modifier.width(160.dp))
                        Text("\nDownloading your library...\nThis only takes long the first time.", color = TextDim, textAlign = TextAlign.Center)
                    } else {
                        Text(vm.errors[Kind.MOVIE] ?: "No content found", color = TextDim)
                        Spacer(Modifier.height(12.dp))
                        RedButton("Try again") { vm.refreshAll() }
                    }
                }
            }
        }
        val cont = vm.recent.filter { it.kind != Kind.LIVE }.take(15)
        if (cont.isNotEmpty()) item { ContinueRow(vm, cont, onPlay) }
        val liveNow = vm.liveNow
        if (liveNow.isNotEmpty()) item { LiveNowRow(vm, liveNow, onPlay) }
        if (newMovies.isNotEmpty()) item {
            SectionRow("New Movies", null, { vm.tab = Tab.MOVIES }, newMovies) { vm.open(it, onPlay) }
        }
        if (newSeries.isNotEmpty()) item {
            SectionRow("New Series", null, { vm.tab = Tab.SERIES }, newSeries) { vm.open(it, onPlay) }
        }
        if (vm.favorites.isNotEmpty()) item {
            SectionRow("My Favorites", null, null, vm.favorites.take(30)) { s ->
                if (s.kind == Kind.LIVE) {
                    val lives = vm.favorites.filter { it.kind == Kind.LIVE }
                    vm.playLive(lives, lives.indexOfFirst { it.favKey == s.favKey }); onPlay()
                } else vm.open(s, onPlay)
            }
        }
    }
    }
}

@Composable
private fun QuickTile(icon: ImageVector, label: String, count: Int?, modifier: Modifier, onClick: () -> Unit) {
    FocusCard(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(12.dp)) {
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(AccentBrush), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(label, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
            Text(if (count != null) fmt(count) else "—", color = TextDim, fontSize = 12.sp)
        }
    }
}


// ---------- Continue Watching ----------
@Composable
private fun ContinueRow(vm: AppViewModel, items: List<Stream>, onPlay: () -> Unit) {
    @Suppress("UNUSED_VARIABLE") val tick = vm.resumeTick
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            SectionTitle("Continue Watching", Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(items, key = { i, s -> "$i-${s.favKey}" }) { _, s ->
                val key = "movie_${s.id}"
                val pos = if (s.kind == Kind.MOVIE) vm.store.resumePosition(key) else 0L
                val len = if (s.kind == Kind.MOVIE) vm.store.resumeLength(key) else 0L
                val sub = when {
                    s.kind == Kind.SERIES -> "Series · continue watching"
                    len > 0 -> "${formatTime(len - pos)} left"
                    else -> "Movie"
                }
                FocusCard(onClick = {
                    if (s.kind == Kind.MOVIE && pos > 0) { vm.playMovie(s, s.ext.ifBlank { "mp4" }); onPlay() } else vm.open(s, onPlay)
                }, modifier = Modifier.width(210.dp), shape = RoundedCornerShape(16.dp)) {
                    Column {
                        Box(Modifier.fillMaxWidth().height(96.dp)) {
                            Poster(s.icon, s.name, Modifier.fillMaxSize(), corner = 0.dp)
                            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)))))
                            Box(
                                Modifier.align(Alignment.BottomStart).padding(10.dp).size(32.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.6f)),
                                contentAlignment = Alignment.Center,
                            ) { Icon(NxIcons.Play, null, tint = Color.White, modifier = Modifier.size(18.dp)) }
                            if (len > 0) {
                                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Color.White.copy(alpha = 0.2f)))
                                Box(
                                    Modifier.align(Alignment.BottomStart).fillMaxWidth((pos.toFloat() / len).coerceIn(0.02f, 1f)).height(4.dp)
                                        .background(AccentBrush),
                                )
                            }
                        }
                        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                            Text(s.name, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(sub, fontSize = 11.sp, color = TextDim, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

// ---------- Live Now ----------
@Composable
private fun LiveNowRow(vm: AppViewModel, items: List<Pair<Stream, String>>, onPlay: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            SectionTitle("Live Now", Modifier.weight(1f))
            PillButton("Shuffle", leading = NxIcons.Refresh) { vm.shuffleLiveNow() }
            Spacer(Modifier.width(8.dp))
            PillButton("See all", trailing = NxIcons.Chevron) { vm.tab = Tab.LIVE }
        }
        Spacer(Modifier.height(12.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            itemsIndexed(items, key = { i, p -> "$i-${p.first.favKey}" }) { i, (s, cat) ->
                FocusCard(
                    onClick = { vm.playLive(items.map { it.first }, i); onPlay() },
                    color = Color.Transparent, outlined = false, shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.width(84.dp),
                ) {
                    Column(Modifier.padding(vertical = 4.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(72.dp)) {
                            Box(Modifier.size(70.dp).clip(CircleShape).background(AccentBrush).padding(2.5.dp)) {
                                Box(
                                    Modifier.fillMaxSize().clip(CircleShape).background(Sheet).padding(9.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Poster(s.icon, s.name, Modifier.fillMaxSize(), contentScale = ContentScale.Fit, corner = 30.dp)
                                }
                            }
                            Badge("LIVE", Modifier.align(Alignment.BottomCenter))
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(s.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                        Text(cat, fontSize = 10.sp, color = TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Hero(vm: AppViewModel, featured: List<Stream>, onPlay: () -> Unit) {
    val pager = rememberPagerState { featured.size }
    LaunchedEffect(featured.size) {
        while (true) {
            delay(6000)
            if (featured.isNotEmpty()) pager.animateScrollToPage((pager.currentPage + 1) % featured.size)
        }
    }
    Column(Modifier.padding(top = 8.dp)) {
        HorizontalPager(
            state = pager, contentPadding = PaddingValues(horizontal = 16.dp), pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth().height(210.dp),
        ) { page ->
            val s = featured[page]
            val shape = RoundedCornerShape(22.dp)
            Box(Modifier.fillMaxSize().clip(shape).border(1.dp, GlassBorder, shape).background(Glass)) {
                AsyncImage(s.icon, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().alpha(0.35f))
                Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(DarkBg.copy(alpha = 0.9f), Color.Transparent))))
                Row(Modifier.fillMaxSize().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Poster(s.icon, s.name, Modifier.fillMaxHeight().aspectRatio(0.68f), corner = 14.dp)
                    Column(Modifier.weight(1f).padding(start = 16.dp)) {
                        Badge(if (s.kind == Kind.MOVIE) "NEW MOVIE" else "NEW SERIES")
                        Spacer(Modifier.height(8.dp))
                        Text(s.name, fontSize = 20.sp, fontWeight = FontWeight.Black, maxLines = 3, overflow = TextOverflow.Ellipsis, lineHeight = 24.sp)
                        val r = s.rating.toDoubleOrNull()
                        if (r != null && r > 0) Text("★ ${"%.1f".format(r)}", color = Color(0xFFFFC94D), fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RedButton(if (s.kind == Kind.MOVIE) "Play" else "Episodes", icon = NxIcons.Play) {
                                if (s.kind == Kind.MOVIE) { vm.playMovie(s, s.ext.ifBlank { "mp4" }); onPlay() } else vm.open(s, onPlay)
                            }
                            Spacer(Modifier.width(8.dp))
                            val fav = vm.isFavorite(s)
                            GlassIcon(if (fav) NxIcons.Heart else NxIcons.HeartOutline, "Favorite", 46.dp) { vm.toggleFavorite(s) }
                        }
                    }
                }
            }
        }
        Row(Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            featured.indices.forEach { i ->
                val sel = i == pager.currentPage
                Box(
                    Modifier.height(6.dp).width(if (sel) 22.dp else 6.dp).clip(CircleShape)
                        .then(if (sel) Modifier.background(AccentBrush) else Modifier.background(GlassStrong)),
                )
            }
        }
    }
}

// ======================= Rows & tiles =======================

@Composable
fun SectionRow(title: String, count: Int?, onMore: (() -> Unit)?, items: List<Stream>, onClick: (Stream) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            SectionTitle(title, Modifier.weight(1f))
            if (count != null) Text(fmt(count), color = TextDim, fontSize = 13.sp, modifier = Modifier.padding(end = 8.dp))
            if (onMore != null) PillButton("See all", trailing = NxIcons.Chevron, onClick = onMore)
        }
        Spacer(Modifier.height(10.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(items, key = { i, s -> "$i-${s.favKey}" }) { _, s ->
                PosterTile(s, Modifier.width(if (s.kind == Kind.LIVE) 130.dp else 116.dp)) { onClick(s) }
            }
        }
    }
}

@Composable
fun PosterTile(s: Stream, modifier: Modifier, fav: Boolean = false, onClick: () -> Unit) {
    val live = s.kind == Kind.LIVE
    Column(modifier) {
        FocusCard(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
            Poster(
                s.icon, s.name,
                Modifier.fillMaxWidth().aspectRatio(if (live) 1.3f else 0.68f).then(if (live) Modifier.padding(10.dp) else Modifier),
                contentScale = if (live) ContentScale.Fit else ContentScale.Crop, corner = 14.dp,
            )
            if (fav) Icon(NxIcons.Heart, null, tint = Accent, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(16.dp))
            val r = s.rating.toDoubleOrNull()
            if (!live && r != null && r > 0) {
                Badge("★ ${"%.1f".format(r)}", Modifier.align(Alignment.TopStart).padding(6.dp))
            }
        }
        Text(
            s.name, Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 6.dp),
            fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 15.sp, color = Color(0xFFE6E9F2),
        )
    }
}

// ======================= Movies / Series tab =======================

private data class RowData(val id: String, val name: String, val count: Int, val preview: List<Stream>)

@Composable
private fun VodTab(vm: AppViewModel, kind: Kind) {
    val d = vm.data[kind]
    var showSort by remember { mutableStateOf(false) }
    val title = if (kind == Kind.MOVIE) "Movies" else "Series"
    val sort = vm.sort
    val fav = vm.favorites
    val rec = vm.recent

    val rows = remember(d, sort, fav, rec) {
        if (d == null) emptyList() else buildList {
            val r = rec.filter { it.kind == kind }
            if (r.isNotEmpty()) add(RowData(CAT_RECENT, "Continue Watching", r.size, r.take(15)))
            val f = fav.filter { it.kind == kind }
            if (f.isNotEmpty()) add(RowData(CAT_FAV, "Favorites", f.size, vm.sorted(f).take(15)))
            add(RowData(CAT_ALL, "All $title", d.all.size, d.newest.take(15)))
            d.categories.forEach { c ->
                val list = d.byCat[c.id] ?: return@forEach
                if (list.isNotEmpty()) add(RowData(c.id, c.name, list.size, vm.sorted(list).take(15)))
            }
            if (d.uncategorized.isNotEmpty()) add(RowData(CAT_UNCAT, "Other", d.uncategorized.size, d.uncategorized.take(15)))
        }
    }

    Column(Modifier.fillMaxSize()) {
        Header(vm, title, d?.let { "${fmt(it.all.size)} titles · ${it.categories.size} categories" },
            onSearch = { vm.go(Screen.Category(kind, CAT_ALL, search = true)) }) {
            GlassIcon(NxIcons.Sort, "Sort") { showSort = true }
        }
        when {
            d == null && vm.errors[kind] != null -> Message("${vm.errors[kind]}", "Try again") { vm.ensure(kind, force = true) }
            d == null -> Loading("Loading $title...")
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = navBarSpace)) {
                itemsIndexed(rows, key = { i, r -> "$i-${r.id}" }) { _, row ->
                    SectionRow(row.name, row.count, { vm.go(Screen.Category(kind, row.id)) }, row.preview) {
                        if (kind == Kind.MOVIE) vm.openMovie(it) else vm.openSeries(it)
                    }
                }
            }
        }
    }
    if (showSort) SortDialog(vm) { showSort = false }
}

// ======================= Live TV tab =======================

@Composable
private fun LiveTab(vm: AppViewModel) {
    val d = vm.data[Kind.LIVE]
    var showSort by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Header(vm, "Live TV", d?.let { "${fmt(it.all.size)} channels" },
            onSearch = { vm.go(Screen.Category(Kind.LIVE, CAT_ALL, search = true)) }) {
            GlassIcon(NxIcons.Sort, "Sort") { showSort = true }
        }
        when {
            d == null && vm.errors[Kind.LIVE] != null -> Message("${vm.errors[Kind.LIVE]}", "Try again") { vm.ensure(Kind.LIVE, force = true) }
            d == null -> Loading("Loading channels...")
            else -> {
                val folders = remember(d) {
                    buildList {
                        d.categories.forEach { c -> add(Triple(c.id, c.name, d.byCat[c.id]?.size ?: 0)) }
                        if (d.uncategorized.isNotEmpty()) add(Triple(CAT_UNCAT, "Other", d.uncategorized.size))
                    }
                }
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = navBarSpace),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                            PinTile(NxIcons.LiveTv, "All", d.all.size, Modifier.weight(1f)) { vm.go(Screen.Category(Kind.LIVE, CAT_ALL)) }
                            PinTile(NxIcons.Heart, "Favorites", vm.favorites.count { it.kind == Kind.LIVE }, Modifier.weight(1f)) {
                                vm.go(Screen.Category(Kind.LIVE, CAT_FAV))
                            }
                            PinTile(NxIcons.History, "Recent", vm.recent.count { it.kind == Kind.LIVE }, Modifier.weight(1f)) {
                                vm.go(Screen.Category(Kind.LIVE, CAT_RECENT))
                            }
                        }
                    }
                    item { SectionTitle("Categories", Modifier.padding(vertical = 4.dp)) }
                    itemsIndexed(folders, key = { i, f -> "$i-${f.first}" }) { _, (id, name, count) ->
                        FolderRow(name, count) { vm.go(Screen.Category(Kind.LIVE, id)) }
                    }
                }
            }
        }
    }
    if (showSort) SortDialog(vm) { showSort = false }
}

@Composable
private fun PinTile(icon: ImageVector, label: String, count: Int, modifier: Modifier, onClick: () -> Unit) {
    FocusCard(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, tint = Accent, modifier = Modifier.size(26.dp))
            Spacer(Modifier.height(6.dp))
            Text(label, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(fmt(count), color = TextDim, fontSize = 12.sp)
        }
    }
}

@Composable
fun FolderRow(name: String, count: Int, onClick: () -> Unit) {
    FocusCard(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), zoom = false) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(AccentBrush), contentAlignment = Alignment.Center) {
                Text(name.trim().take(1).uppercase().ifEmpty { "#" }, fontWeight = FontWeight.Black, fontSize = 16.sp)
            }
            Text(name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.weight(1f).padding(start = 14.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                fmt(count), color = Color.White, fontSize = 12.sp,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(GlassStrong).padding(horizontal = 10.dp, vertical = 3.dp),
            )
            Icon(NxIcons.Chevron, null, tint = TextDim, modifier = Modifier.padding(start = 6.dp).size(24.dp))
        }
    }
}

@Composable
fun SortDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sheet,
        title = { Text("Sort by", color = Color.White) },
        text = {
            Column {
                SortMode.entries.forEach { m ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { vm.sort = m; onDismiss() }.padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = vm.sort == m, onClick = { vm.sort = m; onDismiss() },
                            colors = RadioButtonDefaults.colors(selectedColor = Accent, unselectedColor = TextDim),
                        )
                        Text(m.label, color = Color.White)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = Accent) } },
    )
}
