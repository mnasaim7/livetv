package com.nx.livetv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.nx.livetv.Channel
import com.nx.livetv.MainViewModel
import com.nx.livetv.R
import com.nx.livetv.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    vm: MainViewModel,
    onPlay: (Channel) -> Unit,
    onDownloadUpdate: (String) -> Unit,
) {
    val s by vm.state.collectAsState()
    val catalog = s.catalog
    val tabs = listOf(UiState.ALL) + (catalog?.categories ?: emptyList())
    val visible = catalog?.items?.filter { s.selected == UiState.ALL || it.category == s.selected } ?: emptyList()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name), fontWeight = FontWeight.Bold, color = BrandRed) },
                actions = {
                    IconButton(onClick = { vm.refresh(userInitiated = true) }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            catalog?.notice?.takeIf { it.isNotBlank() }?.let {
                Text(
                    it,
                    Modifier.fillMaxWidth().background(BrandRed.copy(alpha = 0.18f)).padding(horizontal = 16.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (tabs.size > 1) {
                val idx = tabs.indexOf(s.selected).coerceAtLeast(0)
                ScrollableTabRow(
                    selectedTabIndex = idx,
                    edgePadding = 12.dp,
                    containerColor = MaterialTheme.colorScheme.background,
                    contentColor = BrandRed,
                ) {
                    tabs.forEachIndexed { i, t ->
                        Tab(selected = i == idx, onClick = { vm.select(t) }, text = { Text(t) })
                    }
                }
            }
            s.error?.let {
                Text(
                    it,
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    color = Color(0xFFFF8A80),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            PullToRefreshBox(
                isRefreshing = s.refreshing,
                onRefresh = { vm.refresh(userInitiated = true) },
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    catalog == null -> Center(if (s.error == null) "Load ho raha hai..." else "Neeche kheench kar dobara koshish karein")
                    visible.isEmpty() -> Center("Is category mein abhi kuch nahi")
                    else -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(160.dp),
                        contentPadding = PaddingValues(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(visible, key = { it.id + it.url }) { ch -> ChannelCard(ch) { onPlay(ch) } }
                    }
                }
            }
        }
    }

    s.update?.let { v ->
        AlertDialog(
            onDismissRequest = { vm.dismissUpdate() },
            title = { Text("Naya version aa gaya") },
            text = { Text(v.message.ifBlank { "Version ${v.name} download karein." }) },
            confirmButton = {
                TextButton(onClick = { vm.dismissUpdate(); onDownloadUpdate(v.apkUrl) }) { Text("Download") }
            },
            dismissButton = { TextButton(onClick = { vm.dismissUpdate() }) { Text("Baad mein") } },
        )
    }
}

@Composable
private fun Center(msg: String) {
    // LazyColumn ki jagah scrollable Box taake pull-to-refresh yahan bhi chale
    LazyVerticalGrid(GridCells.Fixed(1), Modifier.fillMaxSize()) {
        item {
            Text(
                msg,
                Modifier.fillMaxWidth().padding(top = 120.dp),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ChannelCard(ch: Channel, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(10.dp)
    Card(
        onClick = onClick,
        interactionSource = interaction,
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(if (focused) 3.dp else 0.dp, if (focused) BrandRed else Color.Transparent, shape),
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                ch.title.take(1).uppercase(),
                style = MaterialTheme.typography.headlineLarge,
                color = BrandRed,
                fontWeight = FontWeight.Bold,
            )
            if (ch.poster.isNotBlank()) {
                AsyncImage(
                    model = ch.poster,
                    contentDescription = ch.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Text(
            ch.title,
            Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleSmall,
        )
    }
}
