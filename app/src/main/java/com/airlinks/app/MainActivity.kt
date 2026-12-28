package com.airlinks.app

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.biometric.BiometricManager.Authenticators
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import com.airlinks.app.ui.AppTheme
import com.airlinks.app.ui.Root

class MainActivity : FragmentActivity() {
    private val vm: Vm by viewModels()
    private var left = 0L
    private var asking = false
    private val notify = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(b: Bundle?) {
        installSplashScreen()
        super.onCreate(b)
        enableEdgeToEdge()
        setContent {
            val dark = when (vm.theme) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
            LaunchedEffect(dark, vm.me == null, vm.locked, vm.starting) {
                val blue = vm.me == null || vm.locked || vm.starting                    // white clock and battery on the blue screens
                val st = if (dark || blue) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(st, if (dark || vm.starting) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.argb(120, 0, 0, 0)))
            }
            LaunchedEffect(vm.me != null) {
                if (vm.me != null && !Store.askedNotify && Build.VERSION.SDK_INT >= 33 && !BuildConfig.QA) { Store.askedNotify = true; notify.launch(Manifest.permission.POST_NOTIFICATIONS) }
            }
            AppTheme(dark) { Root(vm) { unlock() } }
        }
        if (b == null) route(intent)
    }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); setIntent(i); route(i) }
    private fun route(i: Intent?) { i?.getStringExtra("go")?.let { g -> if (!g.startsWith("s:") || BuildConfig.QA) vm.handle(g) }; if (BuildConfig.QA) i?.getStringExtra("push")?.let { p -> val d = p.split("~").associate { x -> x.substringBefore("=") to x.substringAfter("=") }; lifecycleScope.launch { Push.take(applicationContext, d) } }; if (BuildConfig.QA) i?.getStringExtra("theme")?.let { vm.setTheme2(it) } }

    override fun onStart() {
        super.onStart(); vm.visible = true
        if (Store.appLock && vm.me != null && left > 0 && SystemClock.elapsedRealtime() - left > 120_000) vm.locked = true
        if (left > 0 && vm.me != null && SystemClock.elapsedRealtime() - left > 60_000) vm.refresh(false)
    }
    override fun onStop() { super.onStop(); vm.visible = false; vm.link.stop(); left = SystemClock.elapsedRealtime() }

    private fun unlock() {
        if (asking) return; asking = true
        val p = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(r: BiometricPrompt.AuthenticationResult) { asking = false; vm.locked = false }
            override fun onAuthenticationError(c: Int, s: CharSequence) { asking = false }
        })
        runCatching { p.authenticate(BiometricPrompt.PromptInfo.Builder().setTitle("Unlock Airlinks").setAllowedAuthenticators(Authenticators.BIOMETRIC_WEAK or Authenticators.DEVICE_CREDENTIAL).build()) }.onFailure { asking = false }
    }
}
