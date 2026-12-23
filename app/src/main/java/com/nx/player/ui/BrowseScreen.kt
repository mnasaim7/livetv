package com.nx.player.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nx.player.AppViewModel
import com.nx.player.CAT_ALL
import com.nx.player.CAT_FAV
import com.nx.player.CAT_RECENT
import com.nx.player.Category
import com.nx.player.Kind
import com.nx.player.Stream

@Composable
fun BrowseScreen(vm: AppViewModel, kind: Kind, onPlayLive: () -> Unit) {
    val title = when (kind) { Kind.LIVE -> "Live TV"; Kind.MOVIE -> "Movies"; Kind.SERIES -> "Series" }
    LaunchedEffect(kind) { vm.loadCategories(kind) }

    var selected by rememberSaveable(kind) { mutableStateOf<String?>(null) }
    var searching by rememberSaveable(kind) { mutableStateOf(false) }
    var query by rememberSaveable(kind) { mutableStateOf("") }

    val serverCats = vm.categories[kind] ?: emptyList()
    val allCats = listOf(
        Category(CAT_ALL, "Sab (All)"),
        Category(CAT_FAV, "Favorites"),
        Category(CAT_RECENT, "Haal hi mein dekha"),
    ) + serverCats

    BoxWithConstraints(Modifier.fillMaxSize().background(DarkBg)) {
        val wide = maxWidth > 700.dp

        // Wide screen (TV / tablet) par pehli category khud select
        LaunchedEffect(wide, serverCats.size) {
            if (wide && selected == null && serverCats.isNotEmpty()) selected = serverCats.first().id
        }
        // Search ke liye saara data chahiye
        val effectiveCat = if (searching && query.isNotBlank()) CAT_ALL else selected
        LaunchedEffect(effectiveCat) { effectiveCat?.let { vm.loadStreams(kind, it) } }

        // Phone: category khuli ho to back -> categories
        BackHandler(enabled = !wide && (selected != null || searching)) {
            if (searching) { searching = false; query = "" } else selected = null
        }

        Column(Modifier.fillMaxSize()) {
            val catName = allCats.firstOrNull { it.id == selected }?.name
            TopBar(
                if (!wide && catName != null) catName else title,
                onBack = {
                    if (searching) { searching = false; query = "" }
                    else if (!wide && selected != null) selected = null
                    else vm.back()
                },
            ) {
                IconBtn(NxIcons.Search, "Search") { searching = !searching; if (!searching) query = "" }
                IconBtn(NxIcons.Refresh, "Refresh") {
                    vm.loadCategories(kind, force = true)
                    effectiveCat?.let { vm.loadStreams(kind, it, force = true) }
                }
            }
            if (searching) {
                OutlinedTextField(
                    query, { query = it },
                    placeholder = { Text("$title mein dhoondein...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BrandRed, cursorColor = BrandRed),
                )
            }

            val showContent = effectiveCat != null
            Row(Modifier.fillMaxSize()) {
                if (wide || !showContent) {
                    CategoryList(
                        vm, kind, allCats, selected,
                        modifier = if (wide) Modifier.width(260.dp).fillMaxHeight() else Modifier.fillMaxSize(),
                    ) { selected = it }
                }
                if (showContent) {
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        Content(vm, kind, effectiveCat!!, if (searching) query else "", onPlayLive)
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryList(
    vm: AppViewModel, kind: Kind, cats: List<Category>, selected: String?,
    modifier: Modifier, onSelect: (String) -> Unit,
) {
    val loadingCats = vm.loading["cats_$kind"] == true && vm.categories[kind] == null
    val err = vm.errors["cats_$kind"]
    LazyColumn(
        modifier.background(Panel.copy(alpha = 0.5f)),
        contentPadding = PaddingValues(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        itemsIndexed(cats, key = { i, c -> "$i-${c.id}" }) { _, c ->
            val count = when (c.id) {
                CAT_FAV -> vm.favorites.count { it.kind == kind }
                CAT_RECENT -> vm.recent.count { it.kind == kind }
                else -> null
            }
            FocusCard(
                onClick = { onSelect(c.id) }, modifier = Modifier.fillMaxWidth(),
                selected = c.id == selected, color = Color.Transparent, zoom = false,
            ) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                    val icon = when (c.id) { CAT_FAV -> NxIcons.Heart; CAT_RECENT -> NxIcons.History; else -> NxIcons.List }
                    Icon(icon, null, tint = if (c.id == selected) BrandRed else TextDim, modifier = Modifier.size(18.dp))
                    Text(
                        c.name, Modifier.weight(1f).padding(start = 10.dp),
                        maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp,
                        color = if (c.id == selected) Color.White else Color(0xFFDDDDDD),
                    )
                    if (count != null) Text("$count", color = TextDim, fontSize = 12.sp)
                }
            }
        }
        if (loadingCats) item { Text("  Categories load ho rahi hain...", color = TextDim, modifier = Modifier.padding(8.dp)) }
        if (err != null) item { Text("  ⚠ $err", color = Color(0xFFFF8A80), modifier = Modifier.padding(8.dp)) }
    }
}

@Composable
private fun Content(vm: AppViewModel, kind: Kind, cat: String, query: String, onPlayLive: () -> Unit) {
    val key = vm.streamsKey(kind, cat)
    val all = vm.itemsFor(kind, cat)
    val err = vm.errors[key]
    val list = remember(all, query) {
        if (all == null || query.isBlank()) all
        else all.filter { it.name.contains(query.trim(), ignoreCase = true) }
    }
    when {
        list == null && err != null -> Message("⚠ $err", "Dobara koshish") { vm.loadStreams(kind, cat, force = true) }
        list == null -> Loading()
        list.isEmpty() -> Message(
            when {
                query.isNotBlank() -> "\"$query\" nahi mila"
                cat == CAT_FAV -> "Abhi koi favorite nahi.\nKisi item par ❤ dabayein."
                else -> "Is category mein kuch nahi"
            },
        )
        kind == Kind.LIVE -> LazyColumn(
            Modifier.fillMaxSize(), contentPadding = PaddingValues(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            itemsIndexed(list, key = { i, s -> "$i-${s.favKey}" }) { i, s ->
                ChannelRow(i + 1, s, vm.isFavorite(s), onFav = { vm.toggleFavorite(s) }) {
                    vm.playLive(list, i); onPlayLive()
                }
            }
        }
        else -> LazyVerticalGrid(
            GridCells.Adaptive(118.dp), Modifier.fillMaxSize(),
            contentPadding = PaddingValues(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(list, key = { i, s -> "$i-${s.favKey}" }) { _, s ->
                PosterCard(s, vm.isFavorite(s)) {
                    if (kind == Kind.MOVIE) vm.openMovie(s) else vm.openSeries(s)
                }
            }
        }
    }
}

@Composable
private fun ChannelRow(num: Int, s: Stream, fav: Boolean, onFav: () -> Unit, onClick: () -> Unit) {
    FocusCard(onClick = onClick, modifier = Modifier.fillMaxWidth(), zoom = false) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("$num", color = TextDim, fontSize = 13.sp, modifier = Modifier.width(36.dp))
            Poster(s.icon, s.name, Modifier.size(width = 64.dp, height = 40.dp), contentScale = ContentScale.Fit)
            Text(
                s.name, Modifier.weight(1f).padding(horizontal = 12.dp),
                maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium,
            )
            IconBtn(if (fav) NxIcons.Heart else NxIcons.HeartOutline, "Favorite", size = 38.dp, tint = if (fav) BrandRed else TextDim, onClick = onFav)
        }
    }
}

@Composable
private fun PosterCard(s: Stream, fav: Boolean, onClick: () -> Unit) {
    FocusCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column {
            Box {
                Poster(s.icon, s.name, Modifier.fillMaxWidth().aspectRatio(2f / 3f))
                val r = s.rating.toDoubleOrNull()
                if (r != null && r > 0) {
                    Row(
                        Modifier.align(Alignment.TopStart).padding(5.dp)
                            .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(NxIcons.Star, null, tint = Color(0xFFFFC107), modifier = Modifier.size(11.dp))
                        Text(" ${"%.1f".format(r)}", fontSize = 10.sp, color = Color.White)
                    }
                }
                if (fav) Icon(
                    NxIcons.Heart, null, tint = BrandRed,
                    modifier = Modifier.align(Alignment.TopEnd).padding(5.dp).size(16.dp),
                )
            }
            Text(
                s.name, Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 14.sp,
            )
            Spacer(Modifier.height(2.dp))
        }
    }
}
