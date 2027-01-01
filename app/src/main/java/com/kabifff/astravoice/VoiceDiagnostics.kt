package com.kabifff.astravoice

import android.content.Context
import com.kabifff.astravoice.features.PipMood
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/**
 * What the listening service is doing right now. Held in memory only: it includes recognized words, which must never
 * reach storage. Microphone audio is never kept at all.
 */
object VoiceDiagnostics {
    data class Snapshot(
        val running: Boolean = false, val paused: Boolean = false, val mood: PipMood = PipMood.SLEEPING, val state: String = "Stopped", val source: String = "", val level: Int = 0,
        val words: String = "", val wake: String = "", val error: String = "", val reply: String = "", val route: String = "",
    )

    private val live = MutableStateFlow(Snapshot())
    val snapshot: StateFlow<Snapshot> = live

    fun update(change: (Snapshot) -> Snapshot) = live.update { change(it) }
    fun error(message: String) = update { it.copy(error = message.take(240)) }

    /** Versions up to 0.2.1 wrote recognized words to a settings file. */
    fun deleteOldFile(context: Context) { context.deleteSharedPreferences("voice_diagnostics") }
}
