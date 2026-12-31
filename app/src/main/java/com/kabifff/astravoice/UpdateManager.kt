package com.kabifff.astravoice

import android.app.Activity
import android.content.Intent
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object UpdateManager {
 data class Release(val label: String, val url: String)
 private val api = URL("https", "api.github.com", "/repos/Kabifff/AstraVoice/releases/latest")
 private fun validAsset(url: String): Boolean = runCatching {
  val u = URL(url)
  u.protocol == "https" && u.host.equals("github.com", true) && u.path.startsWith("/Kabifff/AstraVoice/releases/download/") && u.userInfo == null
 }.getOrDefault(false)
 fun latest(): Release? {
  val conn = api.openConnection() as HttpURLConnection
  conn.connectTimeout = 10000; conn.readTimeout = 15000
  conn.setRequestProperty("Accept", "application/vnd.github+json")
  conn.setRequestProperty("User-Agent", "AstraVoice-Android")
  try {
   if(conn.responseCode == 404) return null
   check(conn.responseCode == 200) { "GitHub returned HTTP ${conn.responseCode}" }
   val data = JSONObject(conn.inputStream.bufferedReader().use { it.readText().take(200000) })
   val assets = data.getJSONArray("assets")
   for(i in 0 until assets.length()) {
    val a = assets.getJSONObject(i)
    val link = a.optString("browser_download_url")
    if(a.optString("name").endsWith(".apk", true) && validAsset(link)) return Release(data.optString("tag_name", "Latest release"), link)
   }
   return null
  } finally { conn.disconnect() }
 }
 fun downloadAndInstall(activity: Activity, release: Release): String {
  require(validAsset(release.url)) { "Untrusted APK download URL" }
  val dir = File(activity.cacheDir, "updates").apply { mkdirs() }
  val apk = File(dir, "astravoice-update.apk")
  val conn = URL(release.url).openConnection() as HttpURLConnection
  conn.connectTimeout = 15000; conn.readTimeout = 30000; conn.instanceFollowRedirects = true
  try {
   check(conn.responseCode == 200) { "Download HTTP ${conn.responseCode}" }
   val length = conn.contentLengthLong
   require(length in 1..150_000_000) { "APK size unavailable or too large" }
   conn.inputStream.use { input -> apk.outputStream().use { output ->
    val buffer = ByteArray(8192); var count = 0L
    while(true) { val n = input.read(buffer); if(n < 0) break; count += n; require(count <= 150_000_000) { "APK too large" }; output.write(buffer,0,n) }
   } }
  } catch(e:Exception) { apk.delete(); throw e } finally { conn.disconnect() }
  @Suppress("DEPRECATION") val info = activity.packageManager.getPackageArchiveInfo(apk.absolutePath,0)
  require(info?.packageName == activity.packageName) { apk.delete(); "APK package does not match AstraVoice" }
  val current = if(android.os.Build.VERSION.SDK_INT >= 28) activity.packageManager.getPackageInfo(activity.packageName,0).longVersionCode else @Suppress("DEPRECATION") activity.packageManager.getPackageInfo(activity.packageName,0).versionCode.toLong()
  val next = if(android.os.Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
  require(next > current) { apk.delete(); "Release is not newer than installed version" }
  val uri = FileProvider.getUriForFile(activity,"${activity.packageName}.files",apk)
  activity.runOnUiThread { activity.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }
  return "Android installer opened. Confirm the update on your device."
 }
}
