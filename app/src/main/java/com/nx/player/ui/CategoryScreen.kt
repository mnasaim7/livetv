package com.nx.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import com.nx.player.CAT_UNCAT
import com.nx.player.Kind
import com.nx.player.Stream

@Composable
fun CategoryScreen(vm: AppViewModel, kind: Kind, startCat: String, startSearch: Boolean, onPlay: () -> Unit) {
    var cat by rememberSaveable { mutableStateOf(startCat) }
    var searching by rememberSaveable { mutableStateOf(startSearch) }
    var query by rememberSaveable { mutableStateOf("") }
    var grid by rememberSaveable { mutableStateOf(true) }
    var showPicker by remember { mutableStateOf(false) }
    var showSort by remember { mutableStateOf(false) }

    LaunchedEffect(kind) { vm.ensure(kind) }

    val d = vm.data[kind]
    val all = remember(d, cat, vm.sort, vm.favorites, vm.recent) { vm.itemsFor(kind, cat) }
    val list = remember(all, query) {
        val q = query.trim()
        if (all == null || q.isEmpty()) all else all.filter { it.name.contains(q, ignoreCase = true) }
    }
    val searchFocus = remember { FocusRequester() }
    LaunchedEffect(searching) { if (searching) runCatching { searchFocus.requestFocus() } }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            GlassIcon(NxIcons.Back, "Back") { vm.back() }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                FocusCard(onClick = { showPicker = true }, shape = RoundedCornerShape(50), zoom = false) {
                    Row(Modifier.padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            vm.categoryName(kind, cat), fontSize = 16.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                        )
                        Icon(NxIcons.Dropdown, null, tint = Color.White, modifier = Modifier.size(26.dp))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GlassIcon(NxIcons.Search, "Search") { searching = !searching; if (!searching) query = "" }
                GlassIcon(if (grid) NxIcons.ListView else NxIcons.Grid, "View") { grid = !grid }
                GlassIcon(NxIcons.Sort, "Sort") { showSort = true }
            }
        }
        if (searching) {
            OutlinedTextField(
                query, { query = it },
                placeholder = { Text("Search ${vm.categoryName(kind, cat).lowercase()}...") },
                shape = RoundedCornerShape(50),
                trailingIcon = { Icon(NxIcons.Search, null, tint = Color.White) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).focusRequester(searchFocus),
                colors = fieldColors(),
            )
        }

        when {
            list == null && vm.errors[kind] != null -> Message("⚠ ${vm.errors[kind]}", "Try again") { vm.ensure(kind, force = true) }
            list == null -> Loading()
            list.isEmpty() -> Message(
                when {
                    query.isNotBlank() -> "No results for \"$query\""
                    cat == CAT_FAV -> "No favorites yet.\nSwitch to list view and tap the heart to add one."
                    cat == CAT_RECENT -> "Nothing watched yet"
                    else -> "This category is empty"
                },
            )
            else -> {
                val onClick: (Int, Stream) -> Unit = { i, s ->
                    when (kind) {
                        Kind.LIVE -> { vm.playLive(list, i); onPlay() }
                        Kind.MOVIE -> vm.openMovie(s)
                        Kind.SERIES -> vm.openSeries(s)
                    }
                }
                if (grid) {
                    LazyVerticalGrid(
                        GridCells.Adaptive(if (kind == Kind.LIVE) 86.dp else 108.dp),
                        Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        itemsIndexed(list, key = { i, s -> "$i-${s.favKey}" }) { i, s ->
                            if (kind == Kind.LIVE) LiveTile(s, vm.isFavorite(s)) { onClick(i, s) }
                            else PosterTile(s, Modifier.fillMaxWidth(), vm.isFavorite(s)) { onClick(i, s) }
                        }
                    }
                } else {
                    LazyColumn(
                        Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(list, key = { i, s -> "$i-${s.favKey}" }) { i, s ->
                            ListRow(i + 1, s, vm.isFavorite(s), { vm.toggleFavorite(s) }) { onClick(i, s) }
                        }
                    }
                }
            }
        }
    }

    if (showSort) SortDialog(vm) { showSort = false }
    if (showPicker) {
        val d2 = vm.data[kind]
        val cats = buildList {
            add(CAT_ALL to "All"); add(CAT_FAV to "Favorites"); add(CAT_RECENT to "Recently watched")
            d2?.categories?.forEach { add(it.id to it.name) }
            if (d2 != null && d2.uncategorized.isNotEmpty()) add(CAT_UNCAT to "Other")
        }
        AlertDialog(
            onDismissRequest = { showPicker = false },
            containerColor = Sheet,
            title = { Text("Choose category", color = Color.White) },
            text = {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    itemsIndexed(cats) { _, (id, name) ->
                        FocusCard(
                            onClick = { cat = id; showPicker = false }, selected = id == cat,
                            color = Color.Transparent, zoom = false, modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(name, Modifier.padding(horizontal = 12.dp, vertical = 11.dp), maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color.White)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPicker = false }) { Text("Close", color = Accent) } },
        )
    }
}

@Composable
private fun LiveTile(s: Stream, fav: Boolean, onClick: () -> Unit) {
    FocusCard(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box {
                Poster(s.icon, s.name, Modifier.fillMaxWidth().height(72.dp).padding(8.dp), contentScale = ContentScale.Fit, corner = 10.dp)
                if (fav) Icon(NxIcons.Heart, null, tint = Accent, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(14.dp))
            }
            Text(
                s.name, Modifier.padding(horizontal = 4.dp).padding(bottom = 8.dp),
                fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 15.sp, color = Color(0xFFE6E9F2),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ListRow(num: Int, s: Stream, fav: Boolean, onFav: () -> Unit, onClick: () -> Unit) {
    FocusCard(onClick = onClick, modifier = Modifier.fillMaxWidth(), zoom = false) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("$num", color = TextDim, fontSize = 13.sp, modifier = Modifier.padding(end = 8.dp))
            Poster(
                s.icon, s.name,
                if (s.kind == Kind.LIVE) Modifier.size(width = 64.dp, height = 42.dp) else Modifier.size(width = 44.dp, height = 62.dp),
                contentScale = if (s.kind == Kind.LIVE) ContentScale.Fit else ContentScale.Crop,
            )
            Text(s.name, Modifier.weight(1f).padding(horizontal = 12.dp), maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
            IconBtn(if (fav) NxIcons.Heart else NxIcons.HeartOutline, "Favorite", size = 40.dp, tint = if (fav) BrandRed else TextDim, onClick = onFav)
        }
    }
}
