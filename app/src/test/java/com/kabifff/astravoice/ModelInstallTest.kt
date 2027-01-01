package com.kabifff.astravoice

import java.io.File
import org.junit.Test
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class ModelInstallTest {
    @get:Rule val folder = TemporaryFolder()
    @Test fun interruptedSwapAndRenameFailure() {
        val root = folder.root
        File(folder.newFolder("vosk-previous"), "data").writeText("old")
        val old = ModelInstall.recover(root)
        val missing = File(root, "missing")
        check(runCatching { ModelInstall.install(root, missing) {} }.isFailure)
        check(File(old, "data").readText() == "old")
    }

    @Test fun validateBeforeReplacing() {
        val root = folder.root
        val active = folder.newFolder("vosk-model")
        val stage = folder.newFolder("stage")
        File(stage, "data").writeText("new")
        check(runCatching { ModelInstall.install(root, stage) { error("invalid") } }.isFailure)
        check(active.isDirectory && stage.isDirectory)
        ModelInstall.install(root, stage) {}
        check(File(active, "data").readText() == "new")
    }

    private fun zip(vararg names: String): java.io.InputStream {
        val bytes = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(bytes).use { zip -> names.forEach { zip.putNextEntry(java.util.zip.ZipEntry(it)); if (!it.endsWith("/")) zip.write(1); zip.closeEntry() } }
        return bytes.toByteArray().inputStream()
    }

    @Test fun importsModelZipAndCleansUp() {
        ModelInstall.importZip(folder.root, zip("model/am/final.mdl", "model/conf/mfcc.conf")) {}
        check(ModelInstall.isComplete(File(folder.root, "vosk-model")))
        check(runCatching { ModelInstall.importZip(folder.root, zip("other/readme.txt")) {} }.isFailure)
        check(runCatching { ModelInstall.importZip(folder.root, zip("m/../../escaped", "m/am/x", "m/conf/x")) {} }.isFailure)
        check(ModelInstall.isComplete(File(folder.root, "vosk-model"))) { "a bad ZIP must not replace a working model" }
        check(folder.root.list()!!.toList() == listOf("vosk-model"))
    }
}
