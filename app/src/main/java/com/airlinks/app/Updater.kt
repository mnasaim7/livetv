package com.airlinks.app

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.content.IntentCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

class NewVersion(j: JSONObject) {
    val code = j.optInt("code"); val name = j.str("name"); val size = j.optLong("size"); val sha = j.str("sha256").lowercase()
    val notes = j.optJSONArray("notes")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()
}
enum class Step { IDLE, CHECKING, LATEST, FOUND, DOWNLOADING, READY, INSTALLING }

/** Finds, downloads, checks and installs a new version, all inside the app. Android itself refuses a file that is not signed with the Airlinks key. */
object Updater {
    var step by mutableStateOf(Step.IDLE); private set
    var next by mutableStateOf<NewVersion?>(null); private set
    var done by mutableStateOf(0L); private set
    var error by mutableStateOf("")
    val waiting get() = next != null && step != Step.IDLE && step != Step.LATEST
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null
    private fun file(c: Context) = File(c.cacheDir, "update.apk")

    private fun open(f: String) = (URL(BuildConfig.UPDATES + f).openConnection() as HttpURLConnection).apply { connectTimeout = 15000; readTimeout = 30000; useCaches = false; setRequestProperty("User-Agent", "AirlinksApp/${BuildConfig.VERSION_NAME}") }
    suspend fun fetch(): NewVersion? = withContext(Dispatchers.IO) {
        val c = open("version.json?t=${System.currentTimeMillis() / 60000}")
        try { if (c.responseCode != 200) throw IOException("code ${c.responseCode}"); NewVersion(JSONObject(c.inputStream.bufferedReader().use { it.readText() })).takeIf { it.code > BuildConfig.VERSION_CODE && it.sha.length == 64 } } finally { c.disconnect() }
    }
    fun check(quiet: Boolean) {
        if (step == Step.CHECKING || step == Step.DOWNLOADING || step == Step.READY || step == Step.INSTALLING) return
        step = Step.CHECKING; error = ""
        scope.launch {
            try { next = fetch(); step = if (next == null) Step.LATEST else Step.FOUND }
            catch (e: Exception) { step = if (next != null) Step.FOUND else Step.IDLE; if (!quiet) error = "Could not check for updates. Check the internet and try again." }
        }
    }
    fun download(c: Context) {
        val v = next ?: return; val app = c.applicationContext; if (step == Step.DOWNLOADING) return
        step = Step.DOWNLOADING; done = 0; error = ""
        job = scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val h = open("Airlinks.apk"); val md = MessageDigest.getInstance("SHA-256")
                    try {
                        if (h.responseCode != 200) throw IOException("code ${h.responseCode}")
                        h.inputStream.use { i -> file(app).outputStream().use { o ->
                            val b = ByteArray(32 * 1024); var n = 0L; var shown = 0L
                            while (true) { if (!isActive) throw CancellationException(); val r = i.read(b); if (r < 0) break; o.write(b, 0, r); md.update(b, 0, r); n += r; if (n - shown > 40_000) { shown = n; withContext(Dispatchers.Main) { done = n } } }
                            withContext(Dispatchers.Main) { done = n }
                        } }
                    } finally { h.disconnect() }
                    if (md.digest().joinToString("") { "%02x".format(it) } != v.sha) throw SecurityException()
                }
                step = Step.READY
            } catch (e: CancellationException) { file(app).delete(); step = Step.FOUND }
            catch (e: SecurityException) { file(app).delete(); step = Step.FOUND; error = "The download was damaged and was deleted. Try again in a minute." }
            catch (e: Exception) { file(app).delete(); step = Step.FOUND; error = "The download stopped. Check the internet and try again." }
        }
    }
    fun cancel() { job?.cancel() }
    fun allowed(c: Context) = Build.VERSION.SDK_INT < 26 || c.packageManager.canRequestPackageInstalls()

    fun install(c: Context) {
        val app = c.applicationContext; val f = file(app)
        if (!f.exists()) { step = Step.FOUND; error = "The file is gone. Download it again."; return }
        step = Step.INSTALLING; error = ""
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val pi = app.packageManager.packageInstaller
                    pi.mySessions.forEach { runCatching { pi.abandonSession(it.sessionId) } }
                    val id = pi.createSession(PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply { setAppPackageName(app.packageName); setSize(f.length()) })
                    pi.openSession(id).use { s ->
                        s.openWrite("airlinks", 0, f.length()).use { o -> f.inputStream().use { it.copyTo(o) }; s.fsync(o) }
                        val fl = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
                        s.commit(PendingIntent.getBroadcast(app, id, Intent(app, InstallReceiver::class.java).setAction("install"), fl).intentSender)
                    }
                }
            } catch (e: Exception) { step = Step.READY; error = "The installation did not start. Try again." }
        }
    }
    fun result(status: Int) {
        step = Step.READY
        error = when (status) {
            PackageInstaller.STATUS_FAILURE_ABORTED -> "The installation was cancelled."
            PackageInstaller.STATUS_FAILURE_STORAGE -> "There is not enough free space on the phone."
            PackageInstaller.STATUS_FAILURE_BLOCKED -> "The phone blocked the installation. Check Play Protect or Auto Blocker."
            else -> "The phone did not accept the update. Your current version keeps working."
        }
    }
    fun clean(c: Context) { if (step == Step.IDLE) file(c).delete() }
}

class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            File(c.cacheDir, "update.apk").delete()
            val n = NotificationCompat.Builder(c, "billing").setSmallIcon(R.drawable.ic_stat).setColor(0xFF1557E0.toInt()).setContentTitle("Airlinks is updated").setContentText("Version ${BuildConfig.VERSION_NAME}. Tap to open.").setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(c, 3, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)).build()
            runCatching { (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(3, n) }
            return
        }
        when (val s = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> IntentCompat.getParcelableExtra(i, Intent.EXTRA_INTENT, Intent::class.java)?.let { runCatching { c.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure { Updater.result(-99) } }
            PackageInstaller.STATUS_SUCCESS -> {}
            else -> Updater.result(s)
        }
    }
}
