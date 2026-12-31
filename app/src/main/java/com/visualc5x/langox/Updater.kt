package com.visualc5x.langox

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.LinearLayout
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

class Release(val version: String, val notes: String, val url: String, val digest: String)

object Updater {
    const val REPO = "https://github.com/VisualC5x/Lango-X"
    private const val LATEST = "https://api.github.com/repos/VisualC5x/Lango-X/releases/latest"
    private const val AGENT = "LangoX"
    @Volatile private var busy = false

    fun installed(a: Activity): String = a.packageManager.getPackageInfo(a.packageName, 0).versionName.orEmpty()

    private fun newer(remote: String, local: String): Boolean {
        val r = remote.split('.').map { it.toIntOrNull() ?: 0 }
        val l = local.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(r.size, l.size)) {
            val d = r.getOrElse(i) { 0 } - l.getOrElse(i) { 0 }
            if (d != 0) return d > 0
        }
        return false
    }

    private fun latest(): Release {
        var text = ""
        Media.fetch(LATEST, AGENT, false) { input, _ -> text = input.bufferedReader().readText() }
        val json = JSONObject(text)
        val assets = json.getJSONArray("assets")
        val apk = (0 until assets.length()).map { assets.getJSONObject(it) }
            .first { it.getString("name").endsWith(".apk") }
        return Release(json.getString("tag_name").removePrefix("v"), json.optString("body"),
            apk.getString("browser_download_url"), apk.optString("digest"))
    }

    fun check(a: Activity, silent: Boolean) {
        if (!silent) Kit.toast(a, "Checking...")
        Net.whenReady {
            Thread {
                val result = runCatching { latest() }
                a.runOnUiThread {
                    if (a.isDestroyed || a.isFinishing) return@runOnUiThread
                    val release = result.getOrNull()
                    when {
                        release == null -> if (!silent) Kit.toast(a, "Could not check for updates")
                        newer(release.version, installed(a)) -> offer(a, release)
                        !silent -> Kit.toast(a, "You have the latest version")
                    }
                }
            }.start()
        }
    }

    private fun offer(a: Activity, release: Release) {
        Kit.panel(a, "Update available", R.drawable.i_download) { body, d ->
            body.addView(Ui.text(a, "Version " + release.version, 18f), Ui.row(a, body))
            body.addView(Ui.text(a, release.notes.trim(), 12.5f, Ui.DIM), Ui.row(a, body))
            body.addView(Kit.button(a, "Update now", R.drawable.i_download) { d.dismiss(); download(a, release) }, Ui.row(a, body, top = 14))
            body.addView(Ui.chip(a, "Later") { d.dismiss() }.apply { gravity = android.view.Gravity.CENTER }, Ui.row(a, body))
        }
    }

    private fun download(a: Activity, release: Release) {
        if (Build.VERSION.SDK_INT >= 26 && !a.packageManager.canRequestPackageInstalls()) {
            Kit.toast(a, "Allow Lango X to install updates, then check again")
            a.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + a.packageName)))
            return
        }
        if (busy) return
        busy = true
        Kit.toast(a, "Downloading update...")
        Thread {
            val result = runCatching {
                val dir = File(a.cacheDir, "share").apply { mkdirs() }
                val file = File(dir, "update.apk")
                Media.fetch(release.url, AGENT, false) { input, _ -> file.outputStream().use { input.copyTo(it) } }
                verify(a, file, release.digest)
                file
            }
            busy = false
            a.runOnUiThread {
                result.onSuccess { install(a, it) }
                result.onFailure { Kit.toast(a, it.message ?: "Update failed") }
            }
        }.start()
    }

    private fun verify(a: Activity, file: File, digest: String) {
        if (digest.startsWith("sha256:")) {
            val hash = MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }
            if (hash != digest.removePrefix("sha256:")) error("Download is damaged, try again")
        }
        if (Build.VERSION.SDK_INT >= 28) {
            val flags = PackageManager.GET_SIGNING_CERTIFICATES
            val next = a.packageManager.getPackageArchiveInfo(file.path, flags) ?: error("Invalid APK")
            val now = a.packageManager.getPackageInfo(a.packageName, flags)
            if (next.packageName != a.packageName) error("Invalid APK")
            val a1 = next.signingInfo?.apkContentsSigners?.toSet()
            val a2 = now.signingInfo?.apkContentsSigners?.toSet()
            if (a1 != null && a1 != a2) error("Signed with another key. Uninstall, then install the new APK")
        }
    }

    private fun install(a: Activity, file: File) {
        val uri = FileProvider.getUriForFile(a, a.packageName + ".files", file)
        a.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
