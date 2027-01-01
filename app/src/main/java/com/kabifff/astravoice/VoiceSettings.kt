package com.kabifff.astravoice

import android.content.Context
import android.content.SharedPreferences
import com.kabifff.astravoice.features.Assistants
import com.kabifff.astravoice.features.WakeSensitivity

/** One place for the settings keys shared by the service and the screens. Existing keys are kept so upgrades lose nothing. */
object VoiceSettings {
    private const val SENSITIVITY = "wake_sensitivity"
    private const val CONTEXT = "context_turns"
    private const val REPLY = "reply_tokens"

    fun prefs(context: Context): SharedPreferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun wakes(context: Context): Map<String, String> {
        val prefs = prefs(context)
        return Assistants.all.associate { it.id to (prefs.getString(it.id, null)?.takeIf(String::isNotBlank) ?: it.defaultWake) }
    }

    fun sensitivity(context: Context): WakeSensitivity = WakeSensitivity.of(prefs(context).getString(SENSITIVITY, null))
    fun setSensitivity(context: Context, value: WakeSensitivity) = prefs(context).edit().putString(SENSITIVITY, value.name).apply()

    /** Messages of earlier conversation sent along with a question. 0 turns conversation memory off. */
    fun contextTurns(context: Context): Int = prefs(context).getInt(CONTEXT, 12).coerceIn(0, LiveConversationMemory.MAX_TURNS)
    fun setContextTurns(context: Context, turns: Int) = prefs(context).edit().putInt(CONTEXT, turns).apply()

    /** The longest reply a paid provider may write, which also caps what one question can cost. */
    fun replyTokens(context: Context): Int = prefs(context).getInt(REPLY, 1024).coerceIn(256, 8192)
    fun setReplyTokens(context: Context, tokens: Int) = prefs(context).edit().putInt(REPLY, tokens).apply()
}
