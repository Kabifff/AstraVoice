package com.kabifff.astravoice

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** Finds, checks and hands over updates published as GitHub releases. Android always asks the user before installing. */
object UpdateManager {
    /** [sha256] is the checksum GitHub publishes for the file, when it has one. */
    data class Release(val label: String, val url: String, val sha256: String? = null)

    private val api = URL("https", "api.github.com", "/repos/Kabifff/AstraVoice/releases/latest")
    private const val MAX_BYTES = 150_000_000L

    fun latest(): Release? {
        val reply = JsonHttp.send(api, mapOf("User-Agent" to "AstraVoice-Android"), readMs = 15_000)
        if (reply.code == 404) return null
        check(reply.code == 200) { if (reply.code == 403 || reply.code == 429) "GitHub is limiting requests right now. Try again in an hour." else "GitHub answered with HTTP ${reply.code}." }
        return parse(reply.body)
    }

    internal fun parse(body: String): Release? {
        val release = JSONObject(body)
        val assets = release.optJSONArray("assets") ?: return null
        return (0 until assets.length()).map { assets.getJSONObject(it) }.firstOrNull { it.optString("name").endsWith(".apk", true) && isOurs(it.optString("browser_download_url")) }?.let {
            Release(release.optString("tag_name"), it.getString("browser_download_url"), it.optString("digest").takeIf { d -> d.matches(Regex("sha256:[0-9a-f]{64}")) }?.removePrefix("sha256:"))
        }
    }

    internal fun isOurs(url: String): Boolean = runCatching {
        val u = URL(url)
        u.protocol == "https" && u.host.equals("github.com", true) && u.port == -1 && u.userInfo == null &&
            u.path.startsWith("/Kabifff/AstraVoice/releases/download/", true) && ".." !in u.path
    }.getOrDefault(false)

    /** GitHub serves release files from its own storage domain. */
    internal fun isGitHubStorage(url: URL) = url.protocol == "https" && url.userInfo == null && url.host.lowercase().endsWith(".githubusercontent.com")

    /** Compares versions such as v0.10.0-alpha and 0.9.1. A finished version is newer than its own alpha. */
    internal fun isNewer(offered: String, installed: String): Boolean {
        fun parts(text: String) = text.trim().removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val a = parts(offered); val b = parts(installed)
        for (i in 0 until maxOf(a.size, b.size)) { val d = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }; if (d != 0) return d > 0 }
        return '-' !in offered && '-' in installed
    }

    fun downloadAndInstall(activity: Activity, release: Release): String {
        val apk = File(File(activity.cacheDir, "updates").apply { mkdirs() }, "astravoice-update.apk")
        try {
            val sum = download(release.url, apk)
            check(release.sha256 == null || release.sha256 == sum) { "The download was damaged or changed, so it was deleted. Try again." }
            verify(activity.packageManager, activity.packageName, apk)
        } catch (e: Exception) { apk.delete(); throw e }
        val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.files", apk)
        activity.runOnUiThread {
            activity.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        }
        return "Checked and ready. Approve the installation in Android."
    }

    /** Checks each redirect before following it, and returns the file's SHA-256. */
    private fun download(start: String, target: File): String {
        require(isOurs(start)) { "That isn't an AstraVoice release." }
        var url = URL(start)
        repeat(4) {
            val connection = url.openConnection() as HttpURLConnection
            connection.instanceFollowRedirects = false; connection.connectTimeout = 15_000; connection.readTimeout = 30_000
            try {
                if (connection.responseCode in 300..399) {
                    val next = URL(url, connection.getHeaderField("Location").orEmpty())
                    check(isGitHubStorage(next) || isOurs(next.toString())) { "The download led away from GitHub, so it was stopped." }
                    url = next
                    return@repeat
                }
                check(connection.responseCode == 200) { "The download failed with HTTP ${connection.responseCode}." }
                val digest = MessageDigest.getInstance("SHA-256"); var total = 0L
                connection.inputStream.use { input -> target.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) { val n = input.read(buffer); if (n < 0) break; total += n; check(total <= MAX_BYTES) { "The download was too large." }; digest.update(buffer, 0, n); out.write(buffer, 0, n) }
                } }
                return digest.digest().joinToString("") { "%02x".format(it) }
            } finally { connection.disconnect() }
        }
        throw IllegalStateException("The download was redirected too often.")
    }

    /** Android refuses a differently signed update as well, but only after asking the user to approve it. */
    internal fun verify(packages: PackageManager, name: String, apk: File) {
        val flags = PackageManager.GET_SIGNING_CERTIFICATES
        @Suppress("DEPRECATION") val offered = checkNotNull(packages.getPackageArchiveInfo(apk.path, flags)) { "The download isn't a working app file." }
        @Suppress("DEPRECATION") val installed = packages.getPackageInfo(name, flags)
        check(offered.packageName == name) { "The download is a different app." }
        check(PackageInfoCompat.getLongVersionCode(offered) > PackageInfoCompat.getLongVersionCode(installed)) { "That release isn't newer than the version you have." }
        val signers = signers(installed)
        check(signers.isNotEmpty() && signers == signers(offered)) { "That release is signed with a different key than your version, so it can't replace it." }
    }

    private fun signers(info: PackageInfo): Set<String> = info.signingInfo?.apkContentsSigners.orEmpty().map { it.toCharsString() }.toSet()
}
