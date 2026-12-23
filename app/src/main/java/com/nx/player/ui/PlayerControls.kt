package com.nx.player.ui

import android.content.Context
import android.os.BatteryManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nx.player.EpgEntry
import com.nx.player.Kind
import com.nx.player.Playback
import com.nx.player.PlayerActivity
import kotlinx.coroutines.delay
import org.videolan.libvlc.MediaPlayer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Player ki saari UI state. */
class PlayerUi {
    var title by mutableStateOf("")
    var position by mutableStateOf("")
    var isLive by mutableStateOf(false)
    var kind by mutableStateOf(Kind.MOVIE)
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
    var tracksTab by mutableIntStateOf(0)
    var locked by mutableStateOf(false)

    var videoTracks by mutableStateOf<List<Pair<Int, String>>>(emptyList())
    var audioTracks by mutableStateOf<List<Pair<Int, String>>>(emptyList())
    var subTracks by mutableStateOf<List<Pair<Int, String>>>(emptyList())
    var videoTrack by mutableIntStateOf(-1)
    var audioTrack by mutableIntStateOf(-1)
    var subTrack by mutableIntStateOf(-1)
    var aspectIndex by mutableIntStateOf(0)
    var speedIndex by mutableIntStateOf(2)

    fun showControls() {
        controlsVisible = true
        lastTouch = System.currentTimeMillis()
    }

    companion object {
        const val PANEL_TRACKS = "tracks"
        const val PANEL_CHANNELS = "channels"

        const val TAB_VIDEO = 0
        const val TAB_AUDIO = 1
        const val TAB_SUB = 2
        const val TAB_SPEED = 3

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
    // Kuch der baad controls chhupa do
    LaunchedEffect(ui.controlsVisible, ui.lastTouch, ui.panel, ui.playing, ui.locked) {
        if (ui.controlsVisible && ui.panel == null && (ui.playing || ui.locked) && ui.error == null) {
            delay(if (ui.locked) 2500 else 4500)
            if (System.currentTimeMillis() - ui.lastTouch >= (if (ui.locked) 2400 else 4400)) ui.controlsVisible = false
        }
    }

    Box(
        Modifier.fillMaxSize().clickable(
            interactionSource = remember { MutableInteractionSource() }, indication = null,
        ) {
            if (ui.panel != null) ui.panel = null
            else if (ui.controlsVisible && !ui.locked) ui.controlsVisible = false else ui.showControls()
        },
    ) {
        // Controls chhupe hon to bhi buffering dikhao
        if (ui.buffering && ui.error == null && !ui.controlsVisible) {
            CircularProgressIndicator(color = Accent, modifier = Modifier.align(Alignment.Center).size(56.dp))
        }

        if (ui.locked) {
            if (ui.controlsVisible) {
                Box(Modifier.align(Alignment.BottomStart).padding(28.dp)) {
                    PlayerIcon(NxIcons.Lock, "Unlock", 58.dp, Color.White) { ui.locked = false; ui.showControls() }
                }
            }
        } else {
            AnimatedVisibility(ui.controlsVisible || ui.error != null, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.fillMaxSize()) {
                Overlay(ui, act)
            }
        }

        when (ui.panel) {
            PlayerUi.PANEL_TRACKS -> TracksDialog(ui, act)
            PlayerUi.PANEL_CHANNELS -> ListPanel(ui, act, Modifier.align(Alignment.CenterEnd))
        }
    }
}

@Composable
private fun PlayerIcon(icon: ImageVector, desc: String, size: Dp, tint: Color, enabled: Boolean = true, onClick: () -> Unit) {
    FocusCard(onClick = { if (enabled) onClick() }, shape = CircleShape, color = Color.Transparent, modifier = Modifier.size(size)) {
        Icon(icon, desc, tint = if (enabled) tint else tint.copy(alpha = 0.35f), modifier = Modifier.align(Alignment.Center).size(size * 0.62f))
    }
}

@Composable
private fun Overlay(ui: PlayerUi, act: PlayerActivity) {
    val ctx = LocalContext.current
    var clock by remember { mutableStateOf("") }
    var battery by remember { mutableIntStateOf(-1) }
    LaunchedEffect(Unit) {
        while (true) {
            clock = SimpleDateFormat("EEEE, hh:mm a", Locale.US).format(Date())
            battery = runCatching {
                (ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            }.getOrDefault(-1)
            delay(30_000)
        }
    }
    val playFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { playFocus.requestFocus() } }

    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))) {
        // ---------- Upar ----------
        Column(Modifier.fillMaxWidth().align(Alignment.TopCenter).padding(horizontal = 20.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FocusCard(onClick = { act.close() }, shape = CircleShape, color = Color.Transparent, outlined = false, modifier = Modifier.size(54.dp)) {
                    Box(Modifier.matchParentSize().background(AccentBrush))
                    Icon(NxIcons.Back, "Back", tint = Color.White, modifier = Modifier.align(Alignment.Center).size(30.dp))
                }
                Column(Modifier.weight(1f).padding(horizontal = 18.dp)) {
                    Text(ui.title, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val now = ui.epg.firstOrNull()
                    if (ui.isLive && now != null) {
                        Text("Now: ${now.title}  ${clockTime(now.start)} - ${clockTime(now.end)}", fontSize = 12.sp,
                            color = Color(0xFFDDDDDD), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        ui.epg.getOrNull(1)?.let {
                            Text("Next: ${it.title}  ${clockTime(it.start)}", fontSize = 12.sp, color = TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                if (battery >= 0) {
                    Text(
                        "$battery%", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White,
                        modifier = Modifier.border(1.5.dp, Color.White, RoundedCornerShape(5.dp)).padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                    Spacer(Modifier.width(18.dp))
                }
                Text(clock, fontSize = 15.sp, color = Color.White, fontWeight = FontWeight.Medium)
                if (Playback.items.size > 1) {
                    Spacer(Modifier.width(10.dp))
                    PlayerIcon(NxIcons.Apps, if (ui.isLive) "Channels" else "Episodes", 48.dp, Color.White) { act.openPanel(PlayerUi.PANEL_CHANNELS) }
                }
            }
        }

        // ---------- Beech ----------
        Row(
            Modifier.align(Alignment.Center),
            horizontalArrangement = Arrangement.spacedBy(110.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (ui.isLive) {
                PlayerIcon(NxIcons.Prev, "Previous channel", 56.dp, Color.White, enabled = ui.hasPrev) { act.prev() }
            } else {
                PlayerIcon(NxIcons.Rewind, "-10s", 56.dp, Color.White) { act.seekBy(-10_000) }
            }
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(84.dp)) {
                if (ui.buffering && ui.error == null) {
                    CircularProgressIndicator(color = Accent, strokeWidth = 4.dp, modifier = Modifier.size(84.dp))
                }
                FocusCard(
                    onClick = { act.togglePlay() }, shape = CircleShape, color = Color.White,
                    modifier = Modifier.size(70.dp).focusRequester(playFocus),
                ) {
                    Icon(
                        if (ui.playing) NxIcons.Pause else NxIcons.Play, "Play/Pause", tint = Color.Black,
                        modifier = Modifier.align(Alignment.Center).size(40.dp),
                    )
                }
            }
            if (ui.isLive) {
                PlayerIcon(NxIcons.Next, "Next channel", 56.dp, Color.White, enabled = ui.hasNext) { act.next() }
            } else {
                PlayerIcon(NxIcons.Forward, "+10s", 56.dp, Color.White) { act.seekBy(10_000) }
            }
        }

        ui.error?.let {
            Text(
                it, color = Color.White, fontSize = 14.sp,
                modifier = Modifier.align(Alignment.Center).padding(top = 150.dp)
                    .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(8.dp)).padding(12.dp),
            )
        }

        // ---------- Neeche ----------
        Column(Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(horizontal = 20.dp, vertical = 10.dp)) {
            if (ui.isLive) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Badge("● LIVE")
                    if (Playback.items.size > 1) Text("   Channel ${ui.position}", color = TextDim, fontSize = 13.sp)
                }
            } else {
                var dragging by remember { mutableStateOf(false) }
                var dragValue by remember { mutableFloatStateOf(0f) }
                val progress = if (dragging) dragValue else if (ui.length > 0) (ui.time.toFloat() / ui.length).coerceIn(0f, 1f) else 0f
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(formatTime(if (dragging) (dragValue * ui.length).toLong() else ui.time), color = Color.White, fontSize = 18.sp)
                    Slider(
                        value = progress,
                        enabled = ui.length > 0,
                        onValueChange = { dragging = true; dragValue = it; ui.showControls() },
                        onValueChangeFinished = { act.seekTo(dragValue); dragging = false },
                        modifier = Modifier.weight(1f).padding(horizontal = 14.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = Accent2, activeTrackColor = Accent, inactiveTrackColor = Color(0x66FFFFFF),
                            disabledInactiveTrackColor = Color(0x66FFFFFF),
                        ),
                    )
                    Text(formatTime(ui.length), color = Color.White, fontSize = 18.sp)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                PlayerIcon(NxIcons.LockOpen, "Lock", 50.dp, Color.White) { ui.locked = true; ui.showControls() }
                Spacer(Modifier.width(14.dp))
                PlayerIcon(NxIcons.Fullscreen, "Screen size", 50.dp, Color.White) { act.cycleAspect() }
                Spacer(Modifier.weight(1f))
                if (!ui.isLive && ui.hasNext) {
                    PlayerIcon(NxIcons.Next, "Next episode", 50.dp, Color.White) { act.next() }
                    Spacer(Modifier.width(14.dp))
                }
                PlayerIcon(NxIcons.CC, "Subtitles", 50.dp, Color.White) { act.openTracks(PlayerUi.TAB_SUB) }
                Spacer(Modifier.width(14.dp))
                PlayerIcon(NxIcons.Settings, "Tracks", 50.dp, Color.White) { act.openTracks(PlayerUi.TAB_VIDEO) }
            }
        }
    }
}

// ---------------- Tracks dialog (Video / Audio / Subtitles / Speed) ----------------

@Composable
private fun TracksDialog(ui: PlayerUi, act: PlayerActivity) {
    var tab by remember { mutableIntStateOf(ui.tracksTab) }
    var selVideo by remember { mutableIntStateOf(ui.videoTrack) }
    var selAudio by remember { mutableIntStateOf(ui.audioTrack) }
    var selSub by remember { mutableIntStateOf(ui.subTrack) }
    var selSpeed by remember { mutableIntStateOf(ui.speedIndex) }

    val tabs = buildList {
        add(PlayerUi.TAB_VIDEO to "VIDEOS"); add(PlayerUi.TAB_AUDIO to "AUDIOS"); add(PlayerUi.TAB_SUB to "SUBTITLES")
        if (!ui.isLive) add(PlayerUi.TAB_SPEED to "SPEED")
    }
    val options: List<Pair<String, Boolean>> = when (tab) {
        PlayerUi.TAB_VIDEO -> ui.videoTracks.map { (id, n) -> trackName(n, id) to (id == selVideo) }
        PlayerUi.TAB_AUDIO -> ui.audioTracks.map { (id, n) -> trackName(n, id) to (id == selAudio) }
        PlayerUi.TAB_SUB -> ui.subTracks.map { (id, n) -> trackName(n, id) to (id == selSub) }
        else -> PlayerUi.speeds.mapIndexed { i, s -> (if (s == 1f) "Normal" else "${s}x") to (i == selSpeed) }
    }
    val pick: (Int) -> Unit = { i ->
        when (tab) {
            PlayerUi.TAB_VIDEO -> selVideo = ui.videoTracks[i].first
            PlayerUi.TAB_AUDIO -> selAudio = ui.audioTracks[i].first
            PlayerUi.TAB_SUB -> selSub = ui.subTracks[i].first
            else -> selSpeed = i
        }
    }
    val first = remember { FocusRequester() }
    LaunchedEffect(tab) { runCatching { first.requestFocus() } }

    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { ui.panel = null },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.widthIn(max = 640.dp).fillMaxWidth(0.82f).heightIn(max = 420.dp)
                .background(Sheet, RoundedCornerShape(20.dp))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
        ) {
            Text("Select tracks", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.padding(start = 24.dp, top = 20.dp, bottom = 8.dp))
            Row(Modifier.align(Alignment.CenterHorizontally)) {
                tabs.forEach { (id, label) ->
                    FocusCard(onClick = { tab = id }, color = Color.Transparent, shape = RoundedCornerShape(0.dp), zoom = false) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(label, color = if (tab == id) Color.White else Color(0xFFBBBBBB), fontSize = 15.sp,
                                fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
                            Box(Modifier.width(70.dp).height(3.dp).background(if (tab == id) AccentBrush else androidx.compose.ui.graphics.SolidColor(Color.Transparent), RoundedCornerShape(2.dp)))
                        }
                    }
                }
            }
            LazyColumn(Modifier.weight(1f, fill = false)) {
                if (options.isEmpty()) item { Text("No tracks available", color = TextDim, modifier = Modifier.padding(24.dp)) }
                itemsIndexed(options) { i, (label, sel) ->
                    val fm = if (sel || (i == 0 && options.none { it.second })) Modifier.focusRequester(first) else Modifier
                    FocusCard(onClick = { pick(i) }, color = Color.Transparent, shape = RoundedCornerShape(0.dp), zoom = false, modifier = Modifier.fillMaxWidth().then(fm)) {
                        Row(Modifier.padding(horizontal = 24.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(label, color = Color.White, fontSize = 17.sp, modifier = Modifier.weight(1f))
                            RadioButton(selected = sel, onClick = { pick(i) },
                                colors = RadioButtonDefaults.colors(selectedColor = Accent, unselectedColor = Color(0xFFCCCCCC)))
                        }
                    }
                    HorizontalDivider(color = GlassBorder)
                }
            }
            Row(Modifier.align(Alignment.End).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FocusCard(onClick = { ui.panel = null }, color = Color.Transparent, zoom = false) {
                    Text("CANCEL", color = Color.White, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp))
                }
                FocusCard(onClick = { act.applyTracks(selVideo, selAudio, selSub, selSpeed) }, color = Color.Transparent, zoom = false) {
                    Text("OK", color = Color.White, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp))
                }
            }
        }
    }
}

private fun trackName(name: String?, id: Int): String =
    if (id < 0) "None" else name?.takeIf { it.isNotBlank() } ?: "Track $id"

// ---------------- Channels / Episodes list ----------------

@Composable
private fun ListPanel(ui: PlayerUi, act: PlayerActivity, modifier: Modifier) {
    val items = Playback.items
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (Playback.index - 3).coerceAtLeast(0))
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }

    Column(
        modifier.fillMaxHeight().width(360.dp).background(Sheet.copy(alpha = 0.96f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
    ) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (ui.isLive) "Channels" else "Episodes", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color.White, modifier = Modifier.weight(1f))
            IconBtn(NxIcons.Close, "Close") { ui.panel = null }
        }
        LazyColumn(state = state, contentPadding = PaddingValues(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            itemsIndexed(items) { i, item ->
                val sel = i == Playback.index
                FocusCard(
                    onClick = { ui.panel = null; act.playIndex(i) }, selected = sel, color = Color.Transparent, zoom = false,
                    modifier = Modifier.fillMaxWidth().then(if (sel) Modifier.focusRequester(first) else Modifier),
                ) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}", color = TextDim, fontSize = 12.sp, modifier = Modifier.width(34.dp))
                        Poster(item.icon, item.title, Modifier.size(width = 54.dp, height = 34.dp), contentScale = ContentScale.Fit)
                        Text(item.title, color = if (sel) Color.White else Color(0xFFCCCCCC), fontSize = 14.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 10.dp))
                    }
                }
            }
        }
    }
}
