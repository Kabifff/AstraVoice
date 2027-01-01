package com.kabifff.astravoice

import android.content.Context
import java.io.File
import java.util.concurrent.TimeUnit

/** Connects the live conversations to encrypted storage, and keeps "delete" meaning gone from both. */
object SavedConversations {
    private val current = mutableMapOf<String, String>()
    private var opened: HistoryStore? = null

    @Synchronized fun store(context: Context): HistoryStore =
        opened ?: HistoryStore(File(context.applicationContext.filesDir, "history"), KeystoreSealer()).also { opened = it }

    fun allowed(context: Context) = VoiceSettings.savesHistory(context) && !VoiceSettings.incognito(context)

    /** Called after [LiveConversationMemory.record] accepted the exchange. */
    @Synchronized fun save(context: Context, assistant: String, question: String, answer: String, now: Long = System.currentTimeMillis()) {
        if (!allowed(context)) return
        current[assistant] = store(context).append(current[assistant], assistant, question, answer, now)
    }

    /** Starts fresh with one assistant, or all of them. Saved conversations stay. */
    @Synchronized fun startOver(assistant: String? = null) {
        LiveConversationMemory.sessions.clear(assistant)
        if (assistant == null) current.clear() else current.remove(assistant)
    }

    @Synchronized fun delete(context: Context, chat: SavedChat) {
        if (current[chat.assistant] == chat.id) startOver(chat.assistant)
        store(context).delete(chat.id)
    }

    @Synchronized fun deleteAll(context: Context) { startOver(); store(context).deleteAll() }

    fun setIncognito(context: Context, on: Boolean) {
        VoiceSettings.setIncognito(context, on)
        startOver() // Neither side of the switch may see the other's conversation.
    }

    fun applyRetention(context: Context, now: Long = System.currentTimeMillis()) {
        val days = VoiceSettings.keepDays(context)
        if (days > 0) store(context).deleteBefore(now - TimeUnit.DAYS.toMillis(days.toLong()))
    }
}
