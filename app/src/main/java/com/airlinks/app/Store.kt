package com.airlinks.app

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Settings, the sign-in (locked with a key that never leaves the phone's secure hardware) and the last data for offline use. */
@SuppressLint("StaticFieldLeak")
object Store {
    private lateinit var sp: SharedPreferences
    private lateinit var dir: File

    fun init(c: Context) {
        sp = c.applicationContext.getSharedPreferences("airlinks", Context.MODE_PRIVATE)
        dir = c.applicationContext.filesDir
    }

    var user: String get() = open("u"); set(v) = lock("u", v)
    var pass: String get() = open("p"); set(v) = lock("p", v)
    var cookie: String get() = open("c"); set(v) = lock("c", v)

    /** system, light or dark; dark until somebody chooses */
    var theme: String get() = sp.getString("theme", "dark")!!; set(v) = sp.edit().putString("theme", v).apply()
    var appLock: Boolean get() = sp.getBoolean("lock", false); set(v) = sp.edit().putBoolean("lock", v).apply()
    var hideMoney: Boolean get() = sp.getBoolean("hide", false); set(v) = sp.edit().putBoolean("hide", v).apply()
    var alertsSeen: String get() = sp.getString("seen", "")!!; set(v) = sp.edit().putString("seen", v).apply()
    var printer: String get() = sp.getString("printer", "")!!; set(v) = sp.edit().putString("printer", v).apply()
    var askedNotify: Boolean get() = sp.getBoolean("askedN", false); set(v) = sp.edit().putBoolean("askedN", v).apply()
    var pushTopics: Set<String> get() = sp.getStringSet("topics", emptySet())!!.toSet(); set(v) = sp.edit().putStringSet("topics", v).apply()
    fun notify(k: String) = sp.getBoolean("n_$k", true)
    fun setNotify(k: String, on: Boolean) = sp.edit().putBoolean("n_$k", on).apply()
    fun mark(k: String) = sp.getString("m_$k", "")!!
    fun setMark(k: String, v: String) = sp.edit().putString("m_$k", v).apply()

    fun saveData(name: String, json: String) = runCatching { File(dir, "$name.json").writeText(json) }
    fun readData(name: String): String? = runCatching { File(dir, "$name.json").takeIf { it.exists() }?.readText() }.getOrNull()

    fun signOut() {
        user = ""; pass = ""; cookie = ""; appLock = false
        sp.edit().apply { sp.all.keys.filter { it.startsWith("m_") || it == "seen" }.forEach { remove(it) } }.apply()
        dir.listFiles()?.filter { it.name.endsWith(".json") }?.forEach { it.delete() }
    }

    private const val ALIAS = "airlinks_login"
    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
        }.generateKey()
    }
    @Synchronized private fun lock(k: String, v: String) {
        if (v.isEmpty()) { sp.edit().remove(k).apply(); return }
        runCatching {
            val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
            sp.edit().putString(k, Base64.encodeToString(c.iv + c.doFinal(v.toByteArray()), Base64.NO_WRAP)).apply()
        }
    }
    @Synchronized private fun open(k: String): String = runCatching {
        val b = Base64.decode(sp.getString(k, null) ?: return "", Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, b, 0, 12)) }
        String(c.doFinal(b, 12, b.size - 12))
    }.getOrDefault("")
}
