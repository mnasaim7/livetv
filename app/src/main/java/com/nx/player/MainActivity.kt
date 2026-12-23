package com.nx.player

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import com.nx.player.ui.AccountsScreen
import com.nx.player.ui.AddAccountScreen
import com.nx.player.ui.CategoryScreen
import com.nx.player.ui.BgBrush
import com.nx.player.ui.Sheet
import com.nx.player.ui.MainScreen
import com.nx.player.ui.SplashScreen
import com.nx.player.ui.MovieDetailScreen
import com.nx.player.ui.NxTheme
import com.nx.player.ui.SeriesDetailScreen
import com.nx.player.ui.SettingsScreen

class MainActivity : ComponentActivity() {

    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            NxTheme {
                // Pehle register -> kam priority; screens ke apne BackHandler pehle chalenge
                BackHandler { if (!vm.back()) finish() }
                Box(Modifier.fillMaxSize().background(BgBrush).systemBarsPadding()) {
                    App(vm, onPlay = { play() })
                }
                vm.update?.let { v ->
                    AlertDialog(
                        onDismissRequest = { vm.update = null },
                        containerColor = Sheet,
                        title = { Text("Update available: ${v.name}") },
                        text = { Text(v.message.ifBlank { "A new version of NX Player is ready to install." }) },
                        confirmButton = {
                            TextButton(onClick = { vm.update = null; open(v.apkUrl) }) { Text("Download") }
                        },
                        dismissButton = { TextButton(onClick = { vm.update = null }) { Text("Later") } },
                    )
                }
            }
        }
    }

    private fun play() {
        val item = Playback.items.getOrNull(Playback.index) ?: return
        if (vm.store.externalPlayer) {
            try {
                val i = Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(item.url), "video/*")
                    .putExtra("title", item.title)
                startActivity(Intent.createChooser(i, item.title))
                return
            } catch (e: Exception) {
                Toast.makeText(this, "No external player found", Toast.LENGTH_SHORT).show()
            }
        }
        startActivity(Intent(this, PlayerActivity::class.java))
    }

    override fun onResume() {
        super.onResume()
        vm.onResumeFromPlayer()
    }

    private fun open(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: Exception) {
            Toast.makeText(this, url, Toast.LENGTH_LONG).show()
        }
    }
}

@Composable
private fun App(vm: AppViewModel, onPlay: () -> Unit) {
    when (val s = vm.screen) {
        Screen.Splash -> SplashScreen()
        Screen.Accounts -> AccountsScreen(vm)
        Screen.AddAccount -> AddAccountScreen(vm)
        Screen.Main -> MainScreen(vm, onPlay)
        is Screen.Category -> key(s) { CategoryScreen(vm, s.kind, s.catId, s.search, onPlay) }
        is Screen.MovieDetail -> MovieDetailScreen(vm, s.stream, onPlay)
        is Screen.SeriesDetail -> SeriesDetailScreen(vm, s.stream, onPlay)
        Screen.Settings -> SettingsScreen(vm)
    }
}
