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
}
