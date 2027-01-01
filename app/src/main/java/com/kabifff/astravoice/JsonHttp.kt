package com.kabifff.astravoice

import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/** Small JSON-over-HTTP client. Never follows redirects, so a key can't be forwarded to another host, and bounds every reply. */
object JsonHttp {
    data class Reply(val code: Int, val body: String, val retryAfterSeconds: Long? = null)

    fun send(
        url: URL, headers: Map<String, String> = emptyMap(), body: String? = null,
        connectMs: Int = 15_000, readMs: Int = 60_000, maxChars: Int = 1_000_000,
    ): Reply {
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = connectMs
            connection.readTimeout = readMs
            connection.setRequestProperty("Accept", "application/json")
            headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }
            if (body != null) {
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.use { read(it, if (code in 200..299) maxChars else 8_000, strict = code in 200..299) }.orEmpty()
            return Reply(code, text, connection.getHeaderField("Retry-After")?.trim()?.toLongOrNull())
        } finally { connection.disconnect() }
    }

    private fun read(stream: InputStream, limit: Int, strict: Boolean): String {
        val reader = stream.bufferedReader()
        val chunk = CharArray(8192)
        val out = StringBuilder()
        while (true) {
            val n = reader.read(chunk)
            if (n < 0) return out.toString()
            if (out.length + n > limit) {
                check(!strict) { "The reply was too large" }
                return out.append(chunk, 0, limit - out.length).toString()
            }
            out.append(chunk, 0, n)
        }
    }
}
