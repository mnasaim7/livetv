package com.nx.player.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nx.player.EpgEntry
import com.nx.player.Playback
import com.nx.player.PlayerActivity
import kotlinx.coroutines.delay
import org.videolan.libvlc.MediaPlayer

/** Player ki saari UI state. */
class PlayerUi {
    var title by mutableStateOf("")
    var position by mutableStateOf("")
    var isLive by mutableStateOf(false)
    var playing by mutableStateOf(false)
    var buffering by mutableStateOf(true)
    var bufferPercent by mutableFloatStateOf(0f)
    var time by mutableLongStateOf(0L)
    var length by mutableLongStateOf(0L)
    var error by mutableStateOf<String?>(null)
    var hasPrev by mutableStateOf(false)
    var hasNext by mutableStateOf(false)
    var epg by mutableStateOf<List<EpgEntry>>(emptyList())

    var controlsVisible by mutableStateOf(true)
    var lastTouch by mutableLongStateOf(0L)
    var panel by mutableStateOf<String?>(null)

    var audioTracks by mutableStateOf<List<Pair<Int, String>>>(emptyList())
    var subTracks by mutableStateOf<List<Pair<Int, String>>>(emptyList())
    var audioTrack by mutableIntStateOf(-1)
    var subTrack by mutableIntStateOf(-1)
    var aspectIndex by mutableIntStateOf(0)
    var speedIndex by mutableIntStateOf(2)

    fun showControls() {
        controlsVisible = true
        lastTouch = System.currentTimeMillis()
    }

    companion object {
        const val PANEL_AUDIO = "audio"
        const val PANEL_SUB = "sub"
        const val PANEL_ASPECT = "aspect"
        const val PANEL_SPEED = "speed"
        const val PANEL_CHANNELS = "channels"

        val aspects = listOf(
            "Best fit" to MediaPlayer.ScaleType.SURFACE_BEST_FIT,
            "Fill screen" to MediaPlayer.ScaleType.SURFACE_FILL,
            "Fit screen" to MediaPlayer.ScaleType.SURFACE_FIT_SCREEN,
            "16:9" to MediaPlayer.ScaleType.SURFACE_16_9,
            "4:3" to MediaPlayer.ScaleType.SURFACE_4_3,
            "Original" to MediaPlayer.ScaleType.SURFACE_ORIGINAL,
        )
        val speeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)
    }
}

@Composable
fun PlayerControls(ui: PlayerUi, act: PlayerActivity) {
    // 4 second baad controls chhupa do
    LaunchedEffect(ui.controlsVisible, ui.lastTouch, ui.panel, ui.playing) {
        if (ui.controlsVisible && ui.panel == null && ui.playing && ui.error == null) {
            delay(4500)
            if (System.currentTimeMillis() - ui.lastTouch >= 4400) ui.controlsVisible = false
        }
    }

    Box(
        Modifier.fillMaxSize().clickable(
            interactionSource = remember { MutableInteractionSource() }, indication = null,
        ) {
            if (ui.panel != null) ui.panel = null
            else if (ui.controlsVisible) ui.controlsVisible = false else ui.showControls()
        },
    ) {
        if (ui.buffering && ui.error == null) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = BrandRed)
                if (ui.bufferPercent > 0f) Text("${ui.bufferPercent.toInt()}%", color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }

        AnimatedVisibility(ui.controlsVisible || ui.error != null, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.fillMaxSize()) {
            ControlsOverlay(ui, act)
        }

        ui.panel?.let { p -> SidePanel(ui, act, p, Modifier.align(Alignment.CenterEnd)) }
    }
}

@Composable
private fun ControlsOverlay(ui: PlayerUi, act: PlayerActivity) {
    val playFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { playFocus.requestFocus() } }

    Box(Modifier.fillMaxSize()) {
        // Upar
        Column(
            Modifier.fillMaxWidth().align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.85f), Color.Transparent)))
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBtn(NxIcons.Back, "Back") { act.close() }
                Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    Text(ui.title, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color.White)
                    val now = ui.epg.firstOrNull()
                    if (ui.isLive && now != null) {
                        Text(
                            "Abhi: ${now.title}  (${clockTime(now.start)} - ${clockTime(now.end)})",
                            fontSize = 12.sp, color = Color(0xFFDDDDDD), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        ui.epg.getOrNull(1)?.let { nx ->
                            Text("Agla: ${nx.title}  ${clockTime(nx.start)}", fontSize = 12.sp, color = TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                if (ui.isLive) {
                    Text("LIVE", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.background(BrandRed, RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp))
                    Spacer(Modifier.width(8.dp))
                }
                if (Playback.items.size > 1) Text(ui.position, color = TextDim, fontSize = 12.sp)
            }
        }

        // Beech mein
        Row(
            Modifier.align(Alignment.Center),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (ui.hasPrev) IconBtn(NxIcons.Prev, "Pichla", size = 52.dp) { act.prev() }
            if (!ui.isLive) IconBtn(NxIcons.Rewind, "-10s", size = 52.dp) { act.seekBy(-10_000) }
            Box(Modifier.focusRequester(playFocus)) {
                IconBtn(if (ui.playing) NxIcons.Pause else NxIcons.Play, "Play/Pause", size = 72.dp) { act.togglePlay() }
            }
            if (!ui.isLive) IconBtn(NxIcons.Forward, "+10s", size = 52.dp) { act.seekBy(10_000) }
            if (ui.hasNext) IconBtn(NxIcons.Next, "Agla", size = 52.dp) { act.next() }
        }

        ui.error?.let {
            Text(
                it, color = Color.White, fontSize = 14.sp,
                modifier = Modifier.align(Alignment.Center).padding(top = 130.dp)
                    .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(8.dp)).padding(12.dp),
            )
        }

        // Neeche
        Column(
            Modifier.fillMaxWidth().align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f))))
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            if (!ui.isLive && ui.length > 0) {
                var dragging by remember { mutableStateOf(false) }
                var dragValue by remember { mutableFloatStateOf(0f) }
                val progress = if (dragging) dragValue else (ui.time.toFloat() / ui.length).coerceIn(0f, 1f)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(formatTime(if (dragging) (dragValue * ui.length).toLong() else ui.time), color = Color.White, fontSize = 12.sp)
                    Slider(
                        value = progress,
                        onValueChange = { dragging = true; dragValue = it; ui.showControls() },
                        onValueChangeFinished = { act.seekTo(dragValue); dragging = false },
                        modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                        colors = SliderDefaults.colors(thumbColor = BrandRed, activeTrackColor = BrandRed, inactiveTrackColor = Color(0x55FFFFFF)),
                    )
                    Text(formatTime(ui.length), color = Color.White, fontSize = 12.sp)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (ui.isLive) PanelButton(NxIcons.List, "Channels") { act.openPanel(PlayerUi.PANEL_CHANNELS) }
                PanelButton(NxIcons.Audio, "Audio") { act.openPanel(PlayerUi.PANEL_AUDIO) }
                PanelButton(NxIcons.Subtitles, "Subtitle") { act.openPanel(PlayerUi.PANEL_SUB) }
                PanelButton(NxIcons.Aspect, PlayerUi.aspects[ui.aspectIndex].first) { act.openPanel(PlayerUi.PANEL_ASPECT) }
                if (!ui.isLive) PanelButton(null, "${PlayerUi.speeds[ui.speedIndex]}x") { act.openPanel(PlayerUi.PANEL_SPEED) }
            }
        }
    }
}

@Composable
private fun PanelButton(icon: ImageVector?, label: String, onClick: () -> Unit) {
    FocusCard(onClick = onClick, color = Color.White.copy(alpha = 0.12f), shape = RoundedCornerShape(20.dp), zoom = false) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(label, color = Color.White, fontSize = 12.sp, maxLines = 1)
        }
    }
}

@Composable
private fun SidePanel(ui: PlayerUi, act: PlayerActivity, panel: String, modifier: Modifier) {
    val title: String
    val options: List<Pair<String, Boolean>>
    val onPick: (Int) -> Unit
    when (panel) {
        PlayerUi.PANEL_AUDIO -> {
            title = "Audio"
            options = ui.audioTracks.map { it.second to (it.first == ui.audioTrack) }
            onPick = { act.selectAudio(ui.audioTracks[it].first) }
        }
        PlayerUi.PANEL_SUB -> {
            title = "Subtitles"
            options = ui.subTracks.map { it.second to (it.first == ui.subTrack) }
            onPick = { act.selectSub(ui.subTracks[it].first) }
        }
        PlayerUi.PANEL_ASPECT -> {
            title = "Screen size"
            options = PlayerUi.aspects.mapIndexed { i, a -> a.first to (i == ui.aspectIndex) }
            onPick = { act.selectAspect(it) }
        }
        PlayerUi.PANEL_SPEED -> {
            title = "Speed"
            options = PlayerUi.speeds.mapIndexed { i, s -> "${s}x" to (i == ui.speedIndex) }
            onPick = { act.selectSpeed(it) }
        }
        else -> {
            title = "Channels"
            options = Playback.items.mapIndexed { i, item -> "${i + 1}.  ${item.title}" to (i == Playback.index) }
            onPick = { ui.panel = null; act.playIndex(it) }
        }
    }
    val isChannels = panel == PlayerUi.PANEL_CHANNELS
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = if (isChannels) (Playback.index - 3).coerceAtLeast(0) else 0)
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(panel) { runCatching { firstFocus.requestFocus() } }

    Column(
        modifier.fillMaxHeight().width(if (isChannels) 340.dp else 260.dp)
            .background(Color(0xF0101014))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
    ) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color.White, modifier = Modifier.weight(1f))
            IconBtn(NxIcons.Close, "Band") { ui.panel = null }
        }
        if (options.isEmpty()) {
            Text("Koi option nahi mila", color = TextDim, modifier = Modifier.padding(16.dp))
        }
        LazyColumn(state = listState, contentPadding = PaddingValues(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            itemsIndexed(options) { i, (label, sel) ->
                val focusMod = if ((isChannels && i == Playback.index) || (!isChannels && sel) || (i == 0 && options.none { it.second }))
                    Modifier.focusRequester(firstFocus) else Modifier
                FocusCard(
                    onClick = { onPick(i) }, selected = sel, color = Color.Transparent, zoom = false,
                    modifier = Modifier.fillMaxWidth().then(focusMod),
                ) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (isChannels) {
                            Poster(Playback.items[i].icon, Playback.items[i].title, Modifier.size(width = 48.dp, height = 30.dp), contentScale = ContentScale.Fit)
                            Spacer(Modifier.width(10.dp))
                        }
                        Text(label, color = if (sel) Color.White else Color(0xFFCCCCCC), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

