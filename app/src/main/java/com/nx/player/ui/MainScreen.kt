package com.nx.player.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import kotlinx.coroutines.launch

// ======================= Splash =======================

@Composable
fun SplashScreen() {
    Box(Modifier.fillMaxSize().background(DarkBg)) {
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(110.dp).background(BrandRed, RoundedCornerShape(26.dp)),
                contentAlignment = Alignment.Center,
            ) { Icon(NxIcons.Play, null, tint = Color.White, modifier = Modifier.size(80.dp)) }
            Spacer(Modifier.height(18.dp))
            Row {
                Text("NX ", fontSize = 34.sp, fontWeight = FontWeight.Black, color = Color.White)
                Text("PLAYER", fontSize = 34.sp, fontWeight = FontWeight.Black, color = BrandRed)
            }
        }
        CircularProgressIndicator(
            color = BrandRed, strokeWidth = 3.dp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 70.dp).size(40.dp),
        )
    }
}

// ======================= Main (drawer + tabs) =======================

@Composable
fun MainScreen(vm: AppViewModel, onPlay: () -> Unit) {
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val openDrawer: () -> Unit = { scope.launch { drawer.open() } }
    BackHandler(enabled = drawer.isOpen) { scope.launch { drawer.close() } }

    ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = DarkBg, modifier = Modifier.width(310.dp)) {
                DrawerContent(vm) { scope.launch { drawer.close() } }
            }
        },
    ) {
        Column(Modifier.fillMaxSize().background(DarkBg)) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (vm.tab) {
                    Tab.HOME -> HomeTab(vm, openDrawer, onPlay)
                    Tab.MOVIES -> VodTab(vm, Kind.MOVIE, openDrawer, onPlay)
                    Tab.SERIES -> VodTab(vm, Kind.SERIES, openDrawer, onPlay)
                    Tab.LIVE -> LiveTab(vm, openDrawer)
                }
            }
            BottomBar(vm)
        }
    }
}

@Composable
private fun BottomBar(vm: AppViewModel) {
    Row(
        Modifier.fillMaxWidth().background(Panel).padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        listOf(
            Tab.HOME to NxIcons.Home, Tab.MOVIES to NxIcons.Reel,
            Tab.SERIES to NxIcons.Clapper, Tab.LIVE to NxIcons.LiveTv,
        ).forEach { (t, icon) ->
            val sel = vm.tab == t
            IconBtn(icon, t.name, size = 50.dp, tint = if (sel) BrandRed else Color(0xFFBBBBBB)) { vm.tab = t }
        }
    }
}

@Composable
fun TabTopBar(title: String, onMenu: () -> Unit, actions: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBtn(NxIcons.Menu, "Menu", onClick = onMenu)
        Text(title, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.padding(start = 6.dp).weight(1f))
        actions()
    }
}

// ======================= Drawer =======================

@Composable
private fun DrawerContent(vm: AppViewModel, close: () -> Unit) {
    val ctx = LocalContext.current
    val acc = vm.account
    Column(Modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(14.dp)) {
        Row(
            Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(14.dp)).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(NxIcons.Person, null, tint = BrandRed, modifier = Modifier.size(56.dp))
            Column(Modifier.padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Name: ${acc?.name ?: "-"}", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Username: ${acc?.username ?: "-"}", fontSize = 13.sp, color = TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                vm.userInfo?.let { Text("Expiry: ${formatDate(it.expDate)}", fontSize = 13.sp, color = TextDim) }
            }
        }
        DrawerSection("Profiles")
        DrawerItem(NxIcons.Person, BrandRed, "Manage Profile") { close(); vm.go(Screen.Accounts) }
        DrawerSection("Actions")
        DrawerItem(NxIcons.Refresh, Color(0xFF29B6F6), "Refresh Data") {
            close(); vm.refreshAll()
            Toast.makeText(ctx, "Naya data download ho raha hai...", Toast.LENGTH_SHORT).show()
        }
        DrawerSection("Features")
        DrawerItem(NxIcons.History, Color(0xFFFF7043), "Delete History") {
            close(); vm.clearHistory()
            Toast.makeText(ctx, "History saaf ho gayi", Toast.LENGTH_SHORT).show()
        }
        DrawerItem(NxIcons.Settings, Color.White, "Settings") { close(); vm.go(Screen.Settings) }
        DrawerItem(NxIcons.Logout, Color(0xFFEF5350), "Logout") { close(); vm.logout() }
        Spacer(Modifier.height(10.dp))
        Text("NX Player v${com.nx.player.BuildConfig.VERSION_NAME}", color = TextDim, fontSize = 12.sp, modifier = Modifier.padding(start = 6.dp))
    }
}

@Composable
private fun DrawerSection(t: String) {
    Text(t, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp, top = 18.dp, bottom = 8.dp))
}

@Composable
private fun DrawerItem(icon: ImageVector, tint: Color, label: String, onClick: () -> Unit) {
    FocusCard(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), shape = RoundedCornerShape(12.dp), zoom = false) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(26.dp))
            Text(label, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(start = 14.dp))
            Icon(NxIcons.Chevron, null, tint = Color.White, modifier = Modifier.size(24.dp))
        }
    }
}

// ======================= Home =======================

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeTab(vm: AppViewModel, openDrawer: () -> Unit, onPlay: () -> Unit) {
    val movies = vm.data[Kind.MOVIE]
    val series = vm.data[Kind.SERIES]
    val newMovies = remember(movies) { movies?.newest?.take(20) ?: emptyList() }
    val newSeries = remember(series) { series?.newest?.take(20) ?: emptyList() }
    val featured = remember(newMovies, newSeries) {
        val out = mutableListOf<Stream>()
        for (i in 0 until 4) {
            newSeries.getOrNull(i)?.let { out.add(it) }
            newMovies.getOrNull(i)?.let { out.add(it) }
        }
        out.filter { it.icon.isNotBlank() }.take(6)
    }

    LazyColumn(Modifier.fillMaxSize()) {
        item {
            if (featured.isEmpty()) {
                TabTopBar("Home", openDrawer)
                Spacer(Modifier.height(8.dp))
            } else {
                Hero(vm, featured, openDrawer, onPlay)
            }
        }
        vm.loginError?.let { e ->
            item { Text("⚠ $e (purana data dikhaya ja raha hai)", color = Color(0xFFFF8A80), fontSize = 12.sp, modifier = Modifier.padding(12.dp)) }
        }
        if (movies == null && series == null) {
            item {
                Column(Modifier.fillMaxWidth().padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (vm.loading[Kind.MOVIE] == true || vm.loading[Kind.SERIES] == true) {
                        CircularProgressIndicator(color = BrandRed)
                        Text("\nPehli dafa data download ho raha hai...\nIs mein thora waqt lag sakta hai.", color = TextDim, textAlign = TextAlign.Center)
                    } else {
                        Text(vm.errors[Kind.MOVIE] ?: "Data nahi mila", color = TextDim)
                        Spacer(Modifier.height(10.dp))
                        RedButton("Dobara koshish") { vm.refreshAll() }
                    }
                }
            }
        }
        if (vm.recent.isNotEmpty()) item {
            SectionRow("Continue Watching", null, null, vm.recent.take(20)) { vm.open(it, onPlay) }
        }
        if (newMovies.isNotEmpty()) item {
            SectionRow("Recently Added Movies", null, { vm.tab = Tab.MOVIES }, newMovies) { vm.open(it, onPlay) }
        }
        if (newSeries.isNotEmpty()) item {
            SectionRow("Recently Added Series", null, { vm.tab = Tab.SERIES }, newSeries) { vm.open(it, onPlay) }
        }
        if (vm.favorites.isNotEmpty()) item {
            SectionRow("Favorites", null, null, vm.favorites.take(30)) { s ->
                if (s.kind == Kind.LIVE) {
                    val lives = vm.favorites.filter { it.kind == Kind.LIVE }
                    vm.playLive(lives, lives.indexOfFirst { it.favKey == s.favKey }); onPlay()
                } else vm.open(s, onPlay)
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Hero(vm: AppViewModel, featured: List<Stream>, openDrawer: () -> Unit, onPlay: () -> Unit) {
    val pager = rememberPagerState { featured.size }
    LaunchedEffect(featured.size) {
        while (true) {
            delay(6000)
            if (featured.isNotEmpty()) pager.animateScrollToPage((pager.currentPage + 1) % featured.size)
        }
    }
    Box(Modifier.fillMaxWidth().height(470.dp)) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
            val s = featured[page]
            Box(Modifier.fillMaxSize()) {
                AsyncImage(s.icon, s.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.45f), 0.25f to Color.Transparent,
                            0.55f to Color.Transparent, 1f to DarkBg,
                        ),
                    ),
                )
            }
        }
        Box(Modifier.align(Alignment.TopStart)) { TabTopBar("Home", openDrawer) }
        val cur = featured[pager.currentPage.coerceIn(0, featured.lastIndex)]
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(cur.name, fontSize = 28.sp, fontWeight = FontWeight.Black, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                HeroAction(NxIcons.Info, "Details") { vm.open(cur, onPlay) }
                FocusCard(onClick = {
                    if (cur.kind == Kind.MOVIE) { vm.playMovie(cur, cur.ext.ifBlank { "mp4" }); onPlay() } else vm.open(cur, onPlay)
                }, color = Color.White, shape = RoundedCornerShape(4.dp), modifier = Modifier.width(170.dp).height(50.dp)) {
                    Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
                        Icon(NxIcons.Play, null, tint = Color.Black, modifier = Modifier.size(30.dp))
                        Text(" Play", color = Color.Black, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                val fav = vm.isFavorite(cur)
                HeroAction(if (fav) NxIcons.Heart else NxIcons.HeartOutline, "Favorite", if (fav) BrandRed else Color.White) { vm.toggleFavorite(cur) }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.align(Alignment.CenterHorizontally), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                featured.indices.forEach { i ->
                    Box(Modifier.size(if (i == pager.currentPage) 12.dp else 8.dp)
                        .background(if (i == pager.currentPage) BrandRed else Color(0xFFBBBBBB), CircleShape))
                }
            }
        }
    }
}

@Composable
private fun HeroAction(icon: ImageVector, label: String, tint: Color = Color.White, onClick: () -> Unit) {
    FocusCard(onClick = onClick, color = Color.Transparent, zoom = false) {
        Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, label, tint = tint, modifier = Modifier.size(32.dp))
            Text(label, fontSize = 15.sp, color = Color.White)
        }
    }
}

// ======================= Rows & tiles =======================

@Composable
fun SectionRow(title: String, count: Int?, onMore: (() -> Unit)?, items: List<Stream>, onClick: (Stream) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp).background(Panel.copy(alpha = 0.35f)).padding(vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (count != null) Text("$count", color = TextDim, fontSize = 16.sp)
            if (onMore != null) {
                Row(
                    Modifier.clickable(onClick = onMore).padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("More", color = TextDim, fontSize = 16.sp)
                    Icon(NxIcons.Chevron, null, tint = Color.White, modifier = Modifier.size(26.dp))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(items, key = { i, s -> "$i-${s.favKey}" }) { _, s -> PosterTile(s, Modifier.width(if (s.kind == Kind.LIVE) 130.dp else 118.dp)) { onClick(s) } }
        }
    }
}

@Composable
fun PosterTile(s: Stream, modifier: Modifier, fav: Boolean = false, onClick: () -> Unit) {
    val live = s.kind == Kind.LIVE
    FocusCard(onClick = onClick, modifier = modifier) {
        Column {
            Box {
                Poster(
                    s.icon, s.name,
                    Modifier.fillMaxWidth().aspectRatio(if (live) 1.25f else 0.72f),
                    contentScale = if (live) ContentScale.Fit else ContentScale.Crop,
                )
                if (fav) Icon(NxIcons.Heart, null, tint = BrandRed, modifier = Modifier.align(Alignment.TopEnd).padding(5.dp).size(16.dp))
                val r = s.rating.toDoubleOrNull()
                if (!live && r != null && r > 0) {
                    Text(
                        "★ ${"%.1f".format(r)}", fontSize = 10.sp, color = Color.White,
                        modifier = Modifier.align(Alignment.TopStart).padding(5.dp)
                            .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
            }
            Text(
                s.name, Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
                fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 15.sp, textAlign = TextAlign.Center,
            )
        }
    }
}

// ======================= Movies / Series tab =======================

@Composable
private fun VodTab(vm: AppViewModel, kind: Kind, openDrawer: () -> Unit, onPlay: () -> Unit) {
    val d = vm.data[kind]
    var showSort by remember { mutableStateOf(false) }
    val title = if (kind == Kind.MOVIE) "Movies" else "Series"
    val sort = vm.sort
    val fav = vm.favorites
    val rec = vm.recent

    data class RowData(val id: String, val name: String, val count: Int, val preview: List<Stream>)

    val rows = remember(d, sort, fav, rec) {
        if (d == null) emptyList() else buildList {
            add(RowData(CAT_ALL, "All", d.all.size, vm.sorted(d.all.take(400)).take(15)))
            val r = rec.filter { it.kind == kind }
            if (r.isNotEmpty()) add(RowData(CAT_RECENT, "Recent Watch", r.size, r.take(15)))
            val f = fav.filter { it.kind == kind }
            if (f.isNotEmpty()) add(RowData(CAT_FAV, "Favorites", f.size, vm.sorted(f).take(15)))
            d.categories.forEach { c ->
                val list = d.byCat[c.id] ?: return@forEach
                if (list.isNotEmpty()) add(RowData(c.id, c.name, list.size, vm.sorted(list).take(15)))
            }
            if (d.uncategorized.isNotEmpty()) add(RowData(CAT_UNCAT, "UnCategories", d.uncategorized.size, d.uncategorized.take(15)))
        }
    }

    Column(Modifier.fillMaxSize()) {
        TabTopBar(title, openDrawer) {
            IconBtn(NxIcons.Search, "Search") { vm.go(Screen.Category(kind, CAT_ALL, search = true)) }
            IconBtn(NxIcons.Sort, "Sort") { showSort = true }
        }
        when {
            d == null && vm.errors[kind] != null -> Message("⚠ ${vm.errors[kind]}", "Dobara koshish") { vm.ensure(kind, force = true) }
            d == null -> Loading("$title download ho rahi hain...")
            else -> LazyColumn(Modifier.fillMaxSize()) {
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
private fun LiveTab(vm: AppViewModel, openDrawer: () -> Unit) {
    val d = vm.data[Kind.LIVE]
    var showSort by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        TabTopBar("Live TV", openDrawer) {
            IconBtn(NxIcons.Search, "Search") { vm.go(Screen.Category(Kind.LIVE, CAT_ALL, search = true)) }
            IconBtn(NxIcons.Sort, "Sort") { showSort = true }
        }
        when {
            d == null && vm.errors[Kind.LIVE] != null -> Message("⚠ ${vm.errors[Kind.LIVE]}", "Dobara koshish") { vm.ensure(Kind.LIVE, force = true) }
            d == null -> Loading("Channels download ho rahe hain...")
            else -> {
                val folders = remember(d, vm.favorites, vm.recent) {
                    buildList {
                        add(Triple(CAT_ALL, "All", d.all.size))
                        add(Triple(CAT_RECENT, "Recent Watch", vm.recent.count { it.kind == Kind.LIVE }))
                        add(Triple(CAT_FAV, "FAVORITES", vm.favorites.count { it.kind == Kind.LIVE }))
                        d.categories.forEach { c -> add(Triple(c.id, c.name, d.byCat[c.id]?.size ?: 0)) }
                        if (d.uncategorized.isNotEmpty()) add(Triple(CAT_UNCAT, "UnCategories", d.uncategorized.size))
                    }
                }
                LazyColumn(contentPadding = PaddingValues(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
fun FolderRow(name: String, count: Int, onClick: () -> Unit) {
    FocusCard(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), zoom = false) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(NxIcons.Folder, null, tint = Color(0xFFFFC928), modifier = Modifier.size(34.dp))
            Text(name, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, modifier = Modifier.weight(1f).padding(start = 16.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("$count", color = TextDim, fontSize = 16.sp)
            Icon(NxIcons.Chevron, null, tint = Color.White, modifier = Modifier.padding(start = 8.dp).size(28.dp))
        }
    }
}

@Composable
fun SortDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Panel,
        title = { Text("Sort") },
        text = {
            Column {
                SortMode.entries.forEach { m ->
                    Row(
                        Modifier.fillMaxWidth().clickable { vm.sort = m; onDismiss() }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = vm.sort == m, onClick = { vm.sort = m; onDismiss() },
                            colors = RadioButtonDefaults.colors(selectedColor = BrandRed))
                        Text(m.label)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Band", color = BrandRed) } },
    )
}
