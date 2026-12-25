@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
package com.airlinks.app.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airlinks.app.*
import org.json.JSONObject
import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID

/** 58 mm Bluetooth receipt printer (ESC/POS) */
@SuppressLint("MissingPermission") object Printer {
    private val SPP: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private fun ad(c: Context) = (c.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
    fun allowed(c: Context) = Build.VERSION.SDK_INT < 31 || ContextCompat.checkSelfPermission(c, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
    fun on(c: Context) = ad(c)?.isEnabled == true
    fun paired(c: Context): List<Pair<String, String>> = runCatching { ad(c)?.bondedDevices?.map { (it.name ?: it.address) to it.address }?.sortedBy { it.first } }.getOrNull() ?: emptyList()
    suspend fun print(c: Context, mac: String, r: Receipt) = withContext(Dispatchers.IO) {
        val s = ad(c)!!.getRemoteDevice(mac).createRfcommSocketToServiceRecord(SPP)
        s.use { it.connect(); it.outputStream.write(bytes(r)); it.outputStream.flush(); Thread.sleep(1200) }
    }
    private fun bytes(r: Receipt): ByteArray { val o = ByteArrayOutputStream(); val w = 32
        fun e(vararg b: Int) = b.forEach { o.write(it) }
        fun t(s: String) = o.write((s.replace("—", "-").replace("−", "-") + "\n").toByteArray(Charsets.US_ASCII))
        fun kv(k: String, v: String) = t(if (k.length + v.length + 1 > w) "$k\n${v.padStart(w)}" else k + v.padStart(w - k.length))
        e(27, 64, 27, 97, 1, 27, 69, 1, 29, 33, 17); t("AIRLINKS"); e(29, 33, 0); t("Airlinks Network"); e(27, 69, 0); t("Payment receipt"); t("-".repeat(w)); e(27, 97, 0)
        kv("Date", at(r.at)); kv("Customer", r.c.name.take(22)); kv("ID", r.c.ppp.take(28)); kv("Package", r.c.pack.take(22)); t("-".repeat(w))
        if (r.discount > 0) kv("Discount", rs(r.discount)); e(27, 69, 1, 29, 33, 1); kv("RECEIVED", rs(r.paid)); e(29, 33, 0, 27, 69, 0); kv("Balance", if (r.left > 0) rs(r.left) else "Clear"); kv("Received by", r.by.take(18)); t("-".repeat(w)); e(27, 97, 1); t("Thank you!"); t("\n\n"); return o.toByteArray() }
}
@Composable fun PrintSheet(vm: Vm, r: Receipt, close: () -> Unit) {
    val x = LocalContext.current; val sc = rememberCoroutineScope(); var ok by remember { mutableStateOf(Printer.allowed(x)) }; var n by remember { mutableIntStateOf(0) }; var busy by remember { mutableStateOf("") }; var err by remember { mutableStateOf("") }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok = it; if (!it) err = "Allow \"Nearby devices\" for this app in the phone's settings to print." }
    LaunchedEffect(Unit) { if (!ok && Build.VERSION.SDK_INT >= 31) ask.launch(Manifest.permission.BLUETOOTH_CONNECT) }
    Sheet("Print receipt", { if (busy.isEmpty()) close() }, "Bluetooth receipt printer") { Err(err)
        if (ok) key(n) { val l = Printer.paired(x)
            if (!Printer.on(x)) T("Switch Bluetooth on, then try again.", color = pal.mut) else if (l.isEmpty()) T("No paired device. Pair the printer in the phone's Bluetooth settings first.", color = pal.mut)
            else Card { l.sortedByDescending { it.second == Store.printer }.forEachIndexed { i, (nm, mac) -> if (i > 0) Line(); Item(nm, if (mac == Store.printer) "Last used" else "", "print", onClick = { if (busy.isEmpty()) { busy = mac; err = ""; sc.launch { runCatching { Printer.print(x, mac, r) }.onSuccess { Store.printer = mac; vm.say("Receipt printed"); close() }.onFailure { err = "The printer did not answer. Check that it is on and near the phone." }; busy = "" } } }) { if (busy == mac) CircularProgressIndicator(Modifier.size(20.dp), pal.brand, 2.5.dp) } } }
            Btn("Check again", icon = "renew", tone = 4) { n++ } }
    }
}
