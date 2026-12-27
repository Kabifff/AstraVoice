package com.kabifff.astravoice

import android.content.Context

/** Volatile, local-only diagnostic snapshot; no raw microphone audio is stored. */
object VoiceDiagnostics {
 private const val FILE = "voice_diagnostics"
 fun write(context: Context, state: String? = null, source: String? = null, level: Int? = null, words: String? = null, wake: String? = null, error: String? = null) {
  val edit = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
  if (state != null) edit.putString("state", state)
  if (source != null) edit.putString("source", source)
  if (level != null) edit.putInt("level", level.coerceIn(0, 100))
  if (words != null) edit.putString("words", words.take(160))
  if (wake != null) edit.putString("wake", wake)
  if (error != null) edit.putString("error", error.take(160))
  edit.putLong("updated", System.currentTimeMillis()).apply()
 }
}
