package com.kabifff.astravoice

import android.content.Context
import android.content.SharedPreferences
import com.kabifff.astravoice.features.Language
import com.kabifff.astravoice.features.Persona
import com.kabifff.astravoice.features.ReplyMode
import com.kabifff.astravoice.features.WakeSensitivity

/** One place for the settings keys shared by the service and the screens. Existing keys are kept so upgrades lose nothing. */
object VoiceSettings {
    private const val SENSITIVITY = "wake_sensitivity"
    private const val CONTEXT = "context_turns"
    private const val REPLY = "reply_tokens"

    fun prefs(context: Context): SharedPreferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun wakes(context: Context): Map<String, String> {
        val prefs = prefs(context); val language = language(context)
        return language.wakes.mapValues { (id, standard) -> prefs.getString(language.wakeKey(id), null)?.takeIf(String::isNotBlank) ?: standard }
    }

    fun language(context: Context): Language = Language.of(prefs(context).getString("language", null))
    fun setLanguage(context: Context, language: Language) = prefs(context).edit().putString("language", language.name).apply()

    fun sensitivity(context: Context): WakeSensitivity = WakeSensitivity.of(prefs(context).getString(SENSITIVITY, null))
    fun setSensitivity(context: Context, value: WakeSensitivity) = prefs(context).edit().putString(SENSITIVITY, value.name).apply()

    /** Messages of earlier conversation sent along with a question. 0 turns conversation memory off. */
    fun contextTurns(context: Context): Int = prefs(context).getInt(CONTEXT, 12).coerceIn(0, LiveConversationMemory.MAX_TURNS)
    fun setContextTurns(context: Context, turns: Int) = prefs(context).edit().putInt(CONTEXT, turns).apply()

    /** The longest reply a paid provider may write, which also caps what one question can cost. */
    fun replyTokens(context: Context): Int = prefs(context).getInt(REPLY, 1024).coerceIn(256, 8192)
    fun setReplyTokens(context: Context, tokens: Int) = prefs(context).edit().putInt(REPLY, tokens).apply()

    /** Off until the user turns it on. */
    fun savesHistory(context: Context): Boolean = prefs(context).getBoolean("save_history", false)
    fun setSavesHistory(context: Context, on: Boolean) = prefs(context).edit().putBoolean("save_history", on).apply()

    /** Remembered across restarts, so a restart can't quietly begin saving again. */
    fun incognito(context: Context): Boolean = prefs(context).getBoolean("incognito", false)
    fun setIncognito(context: Context, on: Boolean) = prefs(context).edit().putBoolean("incognito", on).apply()

    /** Days to keep a saved conversation after its last message. 0 keeps it until deleted. */
    fun keepDays(context: Context): Int = prefs(context).getInt("keep_days", 0)
    fun setKeepDays(context: Context, days: Int) = prefs(context).edit().putInt("keep_days", days).apply()

    /** Assistants left out of AI Roundtable. Stored as exceptions so a newly set up assistant joins by itself. */
    fun absent(context: Context): Set<String> = prefs(context).getStringSet("roundtable_absent", emptySet()).orEmpty().toSet()
    fun setAbsent(context: Context, ids: Set<String>) = prefs(context).edit().putStringSet("roundtable_absent", ids).apply()

    fun persona(context: Context, assistant: String): Persona = Persona.of(prefs(context).getString("persona_$assistant", null))
    fun customPersona(context: Context, assistant: String): String = prefs(context).getString("persona_text_$assistant", "").orEmpty()
    fun setPersona(context: Context, assistant: String, persona: Persona, custom: String) =
        prefs(context).edit().putString("persona_$assistant", persona.name).putString("persona_text_$assistant", custom.take(Persona.MAX_CUSTOM)).apply()

    /** Only CoffeeTalk may be asked. Enforced in [Answers] for every feature. */
    fun privateOnly(context: Context): Boolean = prefs(context).getBoolean("private_only", false)
    fun setPrivateOnly(context: Context, on: Boolean) = prefs(context).edit().putBoolean("private_only", on).apply()

    /** Who answers questions asked of Pip. Null lets AstraVoice choose. */
    fun pipPrefers(context: Context): String? = prefs(context).getString("pip_prefers", null)
    fun setPipPrefers(context: Context, assistant: String?) = prefs(context).edit().putString("pip_prefers", assistant).apply()

    fun debateRounds(context: Context): Int = prefs(context).getInt("debate_rounds", 2).coerceIn(1, Debate.MAX_ROUNDS)
    fun setDebateRounds(context: Context, rounds: Int) = prefs(context).edit().putInt("debate_rounds", rounds).apply()
    fun debateTokens(context: Context): Long = prefs(context).getLong("debate_tokens", 20_000)
    fun setDebateTokens(context: Context, tokens: Long) = prefs(context).edit().putLong("debate_tokens", tokens).apply()

    fun replyMode(context: Context): ReplyMode = ReplyMode.of(prefs(context).getString("reply_mode", null))
    fun setReplyMode(context: Context, mode: ReplyMode) = prefs(context).edit().putString("reply_mode", mode.name).apply()

    fun savesBattery(context: Context): Boolean = prefs(context).getBoolean("save_battery", false)
    fun setSavesBattery(context: Context, on: Boolean) = prefs(context).edit().putBoolean("save_battery", on).apply()
    fun usesHeadset(context: Context): Boolean = prefs(context).getBoolean("headset_microphone", false)
    fun setUsesHeadset(context: Context, on: Boolean) = prefs(context).edit().putBoolean("headset_microphone", on).apply()
    fun interruptible(context: Context): Boolean = prefs(context).getBoolean("voice_interrupt", false)
    fun setInterruptible(context: Context, on: Boolean) = prefs(context).edit().putBoolean("voice_interrupt", on).apply()
    fun still(context: Context): Boolean = prefs(context).getBoolean("still_pip", false)
    fun setStill(context: Context, on: Boolean) = prefs(context).edit().putBoolean("still_pip", on).apply()
}
