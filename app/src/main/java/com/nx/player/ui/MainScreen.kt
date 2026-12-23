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
import androidx.compose.ui.graphics.vector.ImageVector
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
    Row(Modifier.fillMaxSize()) {
        SideRail(vm)
        Box(Modifier.weight(1f).fillMaxHeight()) {
            when (vm.tab) {
                Tab.HOME -> HomeTab(vm, onPlay)
                Tab.MOVIES -> VodTab(vm, Kind.MOVIE)
                Tab.SERIES -> VodTab(vm, Kind.SERIES)
                Tab.LIVE -> LiveTab(vm)
            }
        }
    }
}

private val navItems = listOf(
    Triple(Tab.HOME, NxIcons.Home, "Home"),
    Triple(Tab.LIVE, NxIcons.LiveTv, "Live"),
    Triple(Tab.MOVIES, NxIcons.Reel, "Movies"),
    Triple(Tab.SERIES, NxIcons.Clapper, "Series"),
)

/** Baayein taraf glass menu bar. */
@Composable
private fun SideRail(vm: AppViewModel) {
    val shape = RoundedCornerShape(26.dp)
    Column(
        Modifier.fillMaxHeight().padding(start = 8.dp, top = 10.dp, bottom = 10.dp).width(72.dp)
            .clip(shape).background(Sheet.copy(alpha = 0.94f)).border(1.dp, GlassBorder, shape)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LogoMark(40.dp)
        Spacer(Modifier.height(12.dp))
        navItems.forEach { (t, icon, label) -> RailItem(icon, label, vm.tab == t) { vm.tab = t } }
        RailItem(NxIcons.Search, "Search", false) {
            val kind = when (vm.tab) { Tab.LIVE -> Kind.LIVE; Tab.SERIES -> Kind.SERIES; else -> Kind.MOVIE }
            vm.go(Screen.Category(kind, CAT_ALL, search = true))
        }
        Spacer(Modifier.weight(1f))
        RailItem(NxIcons.Settings, "Settings", false) { vm.go(Screen.Settings) }
        FocusCard(onClick = { vm.go(Screen.Accounts) }, shape = CircleShape, color = Color.Transparent, outlined = false, modifier = Modifier.size(44.dp)) {
            Box(Modifier.align(Alignment.Center)) { Avatar(vm.account?.name ?: "N", 38) }
        }
    }
}

@Composable
private fun RailItem(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    FocusCard(
        onClick = onClick, shape = RoundedCornerShape(16.dp), color = Color.Transparent,
        outlined = false, zoom = false, modifier = Modifier.size(width = 58.dp, height = 56.dp),
    ) {
        if (selected) Box(Modifier.matchParentSize().background(AccentBrush))
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, label, tint = if (selected) Color.White else TextDim, modifier = Modifier.size(22.dp))
            Text(label, fontSize = 10.sp, color = if (selected) Color.White else TextDim, maxLines = 1,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
        }
    }
}

/** Har tab ka header. */
@Composable
private fun Header(title: String, subtitle: String?, actions: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 12.dp, top = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 26.sp, fontWeight = FontWeight.Black, color = Color.White)
            if (subtitle != null) Text(subtitle, fontSize = 13.sp, color = TextDim)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { actions() }
    }
}

private val navBarSpace = 20.dp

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

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = navBarSpace)) {
        item {
            Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 4.dp)) {
                Text("NX Player", fontSize = 26.sp, fontWeight = FontWeight.Black)
                vm.account?.let { Text("Welcome back, ${it.name}", fontSize = 13.sp, color = TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
        vm.loginError?.let { e ->
            item { Text("Offline: $e. Showing saved content.", color = ErrorText, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) }
        }
        if (featured.isNotEmpty()) item { Hero(vm, featured, onPlay) }

        // Quick access tiles
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickTile(NxIcons.LiveTv, "Live TV", live?.all?.size, Modifier.weight(1f)) { vm.tab = Tab.LIVE }
                QuickTile(NxIcons.Reel, "Movies", movies?.all?.size, Modifier.weight(1f)) { vm.tab = Tab.MOVIES }
                QuickTile(NxIcons.Clapper, "Series", series?.all?.size, Modifier.weight(1f)) { vm.tab = Tab.SERIES }
            }
        }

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
        if (vm.recent.isNotEmpty()) item {
            SectionRow("Continue Watching", null, null, vm.recent.take(20)) { vm.open(it, onPlay) }
        }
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
            modifier = Modifier.fillMaxWidth().height(230.dp),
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
            if (onMore != null) {
                FocusCard(onClick = onMore, shape = RoundedCornerShape(50), zoom = false) {
                    Row(Modifier.padding(start = 12.dp, end = 6.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("See all", fontSize = 12.sp, color = Color.White)
                        Icon(NxIcons.Chevron, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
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
        Header(title, d?.let { "${fmt(it.all.size)} titles · ${it.categories.size} categories" }) {
            GlassIcon(NxIcons.Search, "Search") { vm.go(Screen.Category(kind, CAT_ALL, search = true)) }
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
        Header("Live TV", d?.let { "${fmt(it.all.size)} channels" }) {
            GlassIcon(NxIcons.Search, "Search") { vm.go(Screen.Category(Kind.LIVE, CAT_ALL, search = true)) }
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
