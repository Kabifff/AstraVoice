package com.kabifff.astravoice

import java.io.File

internal object ModelInstall {
    @Synchronized
    fun recover(root: File): File {
        val active = File(root, "vosk-model")
        val backup = File(root, "vosk-previous")
        if (!active.exists() && backup.exists()) {
            check(backup.renameTo(active)) { "Could not restore previous model" }
        }
        return active
    }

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
