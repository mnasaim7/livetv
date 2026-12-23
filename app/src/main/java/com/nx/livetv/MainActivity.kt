package com.nx.livetv

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.nx.livetv.ui.HomeScreen
import com.nx.livetv.ui.LiveTvTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            LiveTvTheme {
                HomeScreen(
                    vm = vm,
                    onPlay = { startActivity(PlayerActivity.intent(this, it)) },
                    onDownloadUpdate = { url -> openLink(url) },
                )
            }
        }
        if (savedInstanceState == null) vm.checkUpdate()

        // App khuli ho to har 30 second baad GitHub check karo
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (isActive) {
                    vm.refresh(userInitiated = false).join()
                    delay(REFRESH_MS)
                }
            }
        }
    }

    private fun openLink(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: Exception) {
            Toast.makeText(this, "Browser nahi mila: $url", Toast.LENGTH_LONG).show()
        }
    }

    companion object {
        const val REFRESH_MS = 30_000L
    }
}
