package com.kabifff.astravoice

import java.io.File
import java.io.InputStream
import java.util.UUID
import java.util.zip.ZipInputStream
import org.vosk.Model

internal object ModelInstall {
    /** Every Vosk model has these two folders. */
    fun isComplete(folder: File) = File(folder, "am").isDirectory && File(folder, "conf").isDirectory

    @Synchronized
    fun recover(root: File): File {
        val active = File(root, "vosk-model")
        val backup = File(root, "vosk-previous")
        if (!active.exists() && backup.exists()) {
            check(backup.renameTo(active)) { "Could not restore previous model" }
        }
        return active
    }

    /** Unpacks a Vosk model ZIP, checks that it loads, and only then replaces the current one. */
    fun importZip(root: File, zip: InputStream, validate: (File) -> Unit = { Model(it.absolutePath).close() }) {
        val stage = File(root, "vosk-stage-${UUID.randomUUID()}")
        try {
            check(stage.mkdir()) { "There isn't room to unpack the model" }
            unzip(zip, stage)
            require(isComplete(stage)) { "That isn't a Vosk speech model ZIP. Import the file exactly as downloaded." }
            install(root, stage, validate)
        } finally { stage.deleteRecursively() }
    }

    private fun unzip(source: InputStream, stage: File) = ZipInputStream(source).use { zip ->
        val inside = stage.canonicalPath + File.separator
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        generateSequence { zip.nextEntry }.forEach { entry ->
            // The ZIP holds one folder named after the model; its contents are what matters.
            val relative = entry.name.replace('\\', '/').split('/').filter { it.isNotEmpty() }.drop(1).joinToString("/")
            if (relative.isEmpty()) return@forEach
            val target = File(stage, relative)
            require(target.canonicalPath.startsWith(inside)) { "That ZIP file isn't safe to unpack" }
            if (entry.isDirectory) { target.mkdirs(); return@forEach }
            target.parentFile?.mkdirs()
            target.outputStream().use { out ->
                while (true) {
                    val n = zip.read(buffer)
                    if (n < 0) break
                    total += n
                    require(total < MAX_BYTES) { "That speech model is too large for a phone" }
                    out.write(buffer, 0, n)
                }
            }
        }
    }

    private const val MAX_BYTES = 600_000_000L

    @Synchronized
    fun install(root: File, stage: File, validate: (File) -> Unit) {
        val active = recover(root)
        val backup = File(root, "vosk-previous")
        validate(stage)
        if (backup.exists()) check(backup.deleteRecursively()) { "Cannot remove stale backup" }
        if (active.exists()) check(active.renameTo(backup)) { "Cannot back up active model" }
        if (!stage.renameTo(active)) {
            recover(root)
            error("Could not install new model")
        }
        backup.deleteRecursively()
    }
}
