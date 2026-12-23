package com.nx.player

import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.nx.player.ui.NxTheme
import com.nx.player.ui.PlayerControls
import com.nx.player.ui.PlayerUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

class PlayerActivity : ComponentActivity() {

    private lateinit var store: Store
    private var libVlc: LibVLC? = null
    private var mp: MediaPlayer? = null
    private lateinit var videoLayout: VLCVideoLayout
    private val handler = Handler(Looper.getMainLooper())
    private var retries = 0
    private var epgJob: Job? = null
    private var attached = false

    val ui = PlayerUi()

    private val current get() = Playback.items.getOrNull(Playback.index)
    private val isLive get() = current?.kind == Kind.LIVE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        if (Playback.items.isEmpty()) { finish(); return }

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        val buf = store.bufferMs
        libVlc = LibVLC(
            this,
            arrayListOf(
                "--network-caching=$buf",
                "--live-caching=$buf",
                "--http-reconnect",
                "--audio-time-stretch",
                "--no-sub-autodetect-file",
            ),
        )
        mp = MediaPlayer(libVlc).also { it.setEventListener { e -> onVlcEvent(e) } }

        videoLayout = VLCVideoLayout(this)
        val root = FrameLayout(this)
        root.setBackgroundColor(android.graphics.Color.BLACK)
        root.addView(videoLayout, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        val compose = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { NxTheme { PlayerControls(ui, this@PlayerActivity) } }
        }
        root.addView(compose, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        setContentView(root)

        onBackPressedDispatcher.addCallback(this) {
            when {
                ui.panel != null -> ui.panel = null
                else -> finish()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val p = mp ?: return
        videoLayout.post {
            if (!attached) {
                p.attachViews(videoLayout, null, true, false)
                attached = true
            }
            playIndex(Playback.index)
        }
    }

    override fun onStop() {
        super.onStop()
        saveProgress()
        handler.removeCallbacksAndMessages(null)
        mp?.let {
            it.stop()
            if (attached) { it.detachViews(); attached = false }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        epgJob?.cancel()
        mp?.setEventListener(null)
        mp?.release()
        libVlc?.release()
        mp = null; libVlc = null
    }

    // ---------------- Playback ----------------

    fun playIndex(index: Int) {
        val list = Playback.items
        if (list.isEmpty()) return
        val i = when {
            index < 0 -> if (isLive) list.lastIndex else return
            index > list.lastIndex -> if (isLive) 0 else return
            else -> index
        }
        val p = mp ?: return
        val vlc = libVlc ?: return
        if (i != Playback.index) saveProgress()
        Playback.index = i
        val item = list[i]
        handler.removeCallbacksAndMessages(null)

        ui.title = item.title
        ui.isLive = item.kind == Kind.LIVE
        ui.kind = item.kind
        ui.position = "${i + 1} / ${list.size}"
        ui.hasPrev = ui.isLive || i > 0
        ui.hasNext = ui.isLive || i < list.lastIndex
        ui.time = 0; ui.length = 0
        ui.error = null
        ui.buffering = true
        ui.bufferPercent = 0f
        ui.epg = emptyList()
        ui.showControls()

        val media = Media(vlc, Uri.parse(item.url))
        media.setHWDecoderEnabled(store.hardwareDecoding, false)
        media.addOption(":network-caching=${store.bufferMs}")
        item.resumeKey?.let { key ->
            val pos = store.resumePosition(key)
            if (pos > 10_000) media.addOption(":start-time=${pos / 1000}")
        }
        p.setMedia(media)
        media.release()
        p.play()
        ui.speedIndex = 2
        p.setRate(1f)
        if (item.kind == Kind.LIVE) loadEpg(item)
        if (item.kind != Kind.LIVE) Playback.account?.let { acc -> item.stream?.let { store.addRecent(acc, it) } }
    }

    private fun loadEpg(item: PlayItem) {
        epgJob?.cancel()
        val acc = Playback.account ?: return
        epgJob = lifecycleScope.launch {
            val list = withContext(Dispatchers.IO) { runCatching { Xtream(acc).shortEpg(item.streamId, 4) }.getOrNull() }
            if (list != null && current == item) ui.epg = list
        }
    }

    private fun saveProgress() {
        val p = mp ?: return
        val key = current?.resumeKey ?: return
        val len = p.length
        if (len > 0) store.saveResume(key, p.time, len)
    }

    private fun onVlcEvent(e: MediaPlayer.Event) {
        when (e.type) {
            MediaPlayer.Event.Buffering -> {
                ui.bufferPercent = e.buffering
                ui.buffering = e.buffering < 100f
            }
            MediaPlayer.Event.Playing -> {
                ui.playing = true
                ui.buffering = false
                retries = 0
                refreshTracks()
            }
            MediaPlayer.Event.Paused -> ui.playing = false
            MediaPlayer.Event.Stopped -> ui.playing = false
            MediaPlayer.Event.TimeChanged -> ui.time = e.timeChanged
            MediaPlayer.Event.LengthChanged -> ui.length = e.lengthChanged
            MediaPlayer.Event.ESAdded -> refreshTracks()
            MediaPlayer.Event.EndReached -> onEnded()
            MediaPlayer.Event.EncounteredError -> onError()
        }
    }

    private fun onEnded() {
        val item = current ?: return
        when (item.kind) {
            Kind.LIVE -> reconnect()
            Kind.SERIES -> {
                item.resumeKey?.let { store.saveResume(it, 0, 0) }
                if (store.autoPlayNext && Playback.index < Playback.items.lastIndex) playIndex(Playback.index + 1) else finish()
            }
            Kind.MOVIE -> {
                item.resumeKey?.let { store.saveResume(it, 0, 0) }
                finish()
            }
        }
    }

    private fun onError() {
        if (retries < 5) reconnect()
        else {
            ui.buffering = false
            ui.error = "This stream is not available right now. The channel may be offline or your connection is slow."
            ui.showControls()
        }
    }

    private fun reconnect() {
        retries++
        ui.buffering = true
        ui.error = null
        val idx = Playback.index
        handler.postDelayed({
            if (Playback.index == idx) {
                val keepPos = if (!isLive) mp?.time ?: 0 else 0
                current?.resumeKey?.let { k -> if (keepPos > 0) store.saveResume(k, keepPos, mp?.length ?: 0) }
                playIndex(idx)
            }
        }, 2000)
    }

    private fun refreshTracks() {
        val p = mp ?: return
        ui.videoTracks = p.videoTracks?.map { it.id to (it.name ?: "") } ?: emptyList()
        ui.audioTracks = p.audioTracks?.map { it.id to (it.name ?: "") } ?: emptyList()
        ui.subTracks = p.spuTracks?.map { it.id to (it.name ?: "") } ?: emptyList()
        ui.videoTrack = p.videoTrack
        ui.audioTrack = p.audioTrack
        ui.subTrack = p.spuTrack
    }

    // ---------------- Controls (Compose se call hote hain) ----------------

    fun togglePlay() {
        val p = mp ?: return
        if (ui.error != null) { retries = 0; playIndex(Playback.index); return }
        if (p.isPlaying) p.pause() else p.play()
        ui.showControls()
    }

    fun seekBy(ms: Long) {
        val p = mp ?: return
        if (isLive || p.length <= 0) return
        val t = (p.time + ms).coerceIn(0, p.length - 1000)
        p.setTime(t)
        ui.time = t
        ui.showControls()
    }

    fun seekTo(fraction: Float) {
        val p = mp ?: return
        if (isLive || p.length <= 0) return
        val t = (p.length * fraction).toLong()
        p.setTime(t)
        ui.time = t
    }

    fun next() = playIndex(Playback.index + 1)
    fun prev() = playIndex(Playback.index - 1)

    fun openTracks(tab: Int) {
        refreshTracks()
        ui.tracksTab = tab
        ui.panel = PlayerUi.PANEL_TRACKS
    }

    fun applyTracks(video: Int, audio: Int, sub: Int, speed: Int) {
        val p = mp ?: return
        if (video != ui.videoTrack) { p.setVideoTrack(video); ui.videoTrack = video }
        if (audio != ui.audioTrack) { p.setAudioTrack(audio); ui.audioTrack = audio }
        if (sub != ui.subTrack) { p.setSpuTrack(sub); ui.subTrack = sub }
        if (speed != ui.speedIndex) { ui.speedIndex = speed; p.setRate(PlayerUi.speeds[speed]) }
        ui.panel = null
        ui.showControls()
    }

    fun cycleAspect() {
        val p = mp ?: return
        val i = (ui.aspectIndex + 1) % PlayerUi.aspects.size
        ui.aspectIndex = i
        p.setVideoScale(PlayerUi.aspects[i].second)
        Toast.makeText(this, PlayerUi.aspects[i].first, Toast.LENGTH_SHORT).show()
        ui.showControls()
    }

    fun openPanel(name: String) {
        ui.panel = name
    }

    fun close() = finish()

    // ---------------- TV remote ----------------

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && ui.locked && event.keyCode != KeyEvent.KEYCODE_BACK) {
            // Lock: sirf OK dabane se unlock button dikhe
            if (event.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || event.keyCode == KeyEvent.KEYCODE_ENTER) {
                if (ui.controlsVisible) ui.locked = false
                ui.showControls()
            }
            return true
        }
        if (event.action == KeyEvent.ACTION_DOWN && ui.panel == null) {
            val hidden = !ui.controlsVisible
            when (event.keyCode) {
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE -> { togglePlay(); return true }
                KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_PAGE_UP -> { next(); return true }
                KeyEvent.KEYCODE_CHANNEL_DOWN, KeyEvent.KEYCODE_PAGE_DOWN -> { prev(); return true }
                KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> { seekBy(30_000); return true }
                KeyEvent.KEYCODE_MEDIA_REWIND -> { seekBy(-30_000); return true }
                KeyEvent.KEYCODE_MENU -> { if (isLive) openPanel(PlayerUi.PANEL_CHANNELS); return true }
            }
            if (hidden) {
                when (event.keyCode) {
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> { ui.showControls(); return true }
                    KeyEvent.KEYCODE_DPAD_UP -> { if (isLive) next() else ui.showControls(); return true }
                    KeyEvent.KEYCODE_DPAD_DOWN -> { if (isLive) prev() else ui.showControls(); return true }
                    KeyEvent.KEYCODE_DPAD_LEFT -> { if (isLive) openPanel(PlayerUi.PANEL_CHANNELS) else seekBy(-10_000); return true }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> { if (!isLive) seekBy(10_000) else ui.showControls(); return true }
                }
            } else {
                ui.showControls() // koi bhi button -> controls zinda rakho
            }
        }
        return super.dispatchKeyEvent(event)
    }
}
