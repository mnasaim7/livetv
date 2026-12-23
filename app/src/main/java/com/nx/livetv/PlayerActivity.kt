package com.nx.livetv

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.annotation.OptIn
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView

@OptIn(UnstableApi::class)
class PlayerActivity : ComponentActivity() {

    private var player: ExoPlayer? = null
    private lateinit var playerView: PlayerView
    private val handler = Handler(Looper.getMainLooper())
    private var retries = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        playerView = PlayerView(this).apply {
            keepScreenOn = true
            setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
            useController = true
        }
        setContentView(playerView)
        hideSystemBars()
    }

    override fun onStart() {
        super.onStart()
        initPlayer()
    }

    override fun onStop() {
        super.onStop()
        releasePlayer()
    }

    private fun initPlayer() {
        val url = intent.getStringExtra(EXTRA_URL) ?: return finish()
        val ua = intent.getStringExtra(EXTRA_UA)
        val referer = intent.getStringExtra(EXTRA_REFERER)

        val http = DefaultHttpDataSource.Factory()
            .setUserAgent(ua ?: "Mozilla/5.0 (Linux; Android) LiveTV")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)
        if (referer != null) http.setDefaultRequestProperties(mapOf("Referer" to referer))

        val exo = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(this, http)))
            .build()

        val lower = url.lowercase()
        val item = MediaItem.Builder().setUri(url).apply {
            when {
                "m3u8" in lower -> setMimeType(MimeTypes.APPLICATION_M3U8)
                ".mpd" in lower -> setMimeType(MimeTypes.APPLICATION_MPD)
            }
        }.build()

        exo.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                    exo.seekToDefaultPosition()
                    exo.prepare()
                    return
                }
                if (retries < 3) {
                    retries++
                    Toast.makeText(this@PlayerActivity, "Dobara connect ho raha hai... ($retries/3)", Toast.LENGTH_SHORT).show()
                    handler.postDelayed({ player?.let { it.prepare(); it.play() } }, 3_000)
                } else {
                    Toast.makeText(this@PlayerActivity, "Stream nahi chal rahi: ${error.errorCodeName}", Toast.LENGTH_LONG).show()
                }
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) retries = 0
            }
        })

        exo.setMediaItem(item)
        exo.playWhenReady = true
        exo.prepare()
        playerView.player = exo
        player = exo
    }

    private fun releasePlayer() {
        handler.removeCallbacksAndMessages(null)
        playerView.player = null
        player?.release()
        player = null
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    // TV remote: OK / play-pause button se controls dikhao
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && !playerView.isControllerFullyVisible) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER,
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                    playerView.showController()
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    companion object {
        private const val EXTRA_URL = "url"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_UA = "ua"
        private const val EXTRA_REFERER = "referer"

        fun intent(ctx: Context, ch: Channel) = Intent(ctx, PlayerActivity::class.java)
            .putExtra(EXTRA_URL, ch.url)
            .putExtra(EXTRA_TITLE, ch.title)
            .putExtra(EXTRA_UA, ch.userAgent)
            .putExtra(EXTRA_REFERER, ch.referer)
    }
}
