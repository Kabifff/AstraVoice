package com.kabifff.astravoice

import android.content.Context
import com.kabifff.astravoice.features.Language
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** Downloads a speech model straight from Vosk's site, only when asked, and installs it after checking it. */
object ModelDownload {
    data class State(val language: Language? = null, val percent: Int = 0, val message: String = "", val problem: Boolean = false) { val busy get() = language != null }

    private val live = MutableStateFlow(State())
    val state: StateFlow<State> = live
    @Volatile private var cancelled = false

    fun cancel() { cancelled = true }

    @Synchronized fun start(context: Context, language: Language) {
        if (live.value.busy) return
        val files = context.applicationContext.filesDir; val cache = context.applicationContext.cacheDir
        cancelled = false
        live.value = State(language)
        Thread({
            val zip = File(cache, "speech-model.zip")
            live.value = try {
                fetch(URL(language.model.url), zip, language.model.sha256, language.model.bytes, { cancelled }) { live.value = State(language, it) }
                live.value = State(language, 100)
                zip.inputStream().use { ModelInstall.importZip(files, it, language) }
                State(message = "${language.label} speech model is ready.")
            } catch (e: Exception) {
                State(message = if (cancelled) "Download cancelled." else e.message ?: "The download failed.", problem = !cancelled)
            } finally { zip.delete() }
        }, "astravoice-model").start()
    }

    internal fun fetch(url: URL, target: File, sha256: String, bytes: Long, stop: () -> Boolean, progress: (Int) -> Unit) {
        val connection = url.openConnection() as HttpURLConnection
        connection.instanceFollowRedirects = false; connection.connectTimeout = 15_000; connection.readTimeout = 30_000
        try {
            check(connection.responseCode == 200) { "The download failed with HTTP ${connection.responseCode}." }
            val digest = MessageDigest.getInstance("SHA-256"); var total = 0L; var shown = -1
            connection.inputStream.use { input -> target.outputStream().use { out ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    check(!stop()) { "Cancelled" }
                    val n = input.read(buffer)
                    if (n < 0) break
                    total += n
                    check(total <= bytes) { "The download isn't the expected file, so it was deleted." }
                    digest.update(buffer, 0, n); out.write(buffer, 0, n)
                    val percent = (total * 100 / bytes).toInt()
                    if (percent != shown) { shown = percent; progress(percent) }
                }
            } }
            check(digest.digest().joinToString("") { "%02x".format(it) } == sha256) { "The download isn't the expected file, so it was deleted." }
        } catch (e: java.io.IOException) { throw IllegalStateException("The download broke off. Check your connection and try again.", e)
        } finally { connection.disconnect() }
    }
}
