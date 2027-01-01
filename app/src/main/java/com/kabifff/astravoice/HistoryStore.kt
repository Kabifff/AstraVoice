package com.kabifff.astravoice

import com.kabifff.astravoice.features.Turn
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

/** Encrypts one conversation. [name] is bound to the result, so one file can't be passed off as another. */
interface Sealer {
    fun seal(plain: ByteArray, name: String): ByteArray
    fun open(sealed: ByteArray, name: String): ByteArray
}

data class SavedChat(val id: String, val assistant: String, val started: Long, val updated: Long, val turns: List<Turn>) {
    val title get() = turns.firstOrNull { it.role == "user" }?.text?.replace(Regex("\\s+"), " ")?.take(80).orEmpty()
}

/** Saved conversations, one encrypted file each. File names are random and reveal nothing. */
class HistoryStore(private val folder: File, private val sealer: Sealer) {
    /** [unreadable] counts files whose key is gone, for example after a restore to another phone. */
    data class Contents(val chats: List<SavedChat>, val unreadable: Int)

    @Synchronized fun load(): Contents {
        var unreadable = 0
        val chats = files().mapNotNull { file -> read(file) ?: run { unreadable++; null } }
        return Contents(chats.sortedByDescending { it.updated }, unreadable)
    }

    /** Adds an exchange to [id], or to a new conversation when there is none, and returns its ID. */
    @Synchronized fun append(id: String?, assistant: String, question: String, answer: String, now: Long): String {
        val current = id?.let { read(file(it)) }?.takeIf { it.assistant == assistant }
        val chat = current ?: SavedChat(UUID.randomUUID().toString(), assistant, now, now, emptyList())
        write(chat.copy(updated = now, turns = chat.turns + Turn("user", question) + Turn("assistant", answer)))
        return chat.id
    }

    @Synchronized fun delete(id: String) { val file = file(id); check(!file.exists() || file.delete()) { "That conversation couldn't be deleted" } }
    @Synchronized fun deleteAll() { check(!folder.exists() || folder.deleteRecursively()) { "Some conversations couldn't be deleted" } }

    /** Removes conversations not used since [cutoff]. Unreadable files stay, since their age is unknown. */
    @Synchronized fun deleteBefore(cutoff: Long): Int = files().mapNotNull(::read).filter { it.updated < cutoff }.onEach { delete(it.id) }.size

    private fun files(): List<File> = folder.listFiles { file -> file.name.endsWith(SUFFIX) }?.toList().orEmpty()
    private fun file(id: String): File { require(id.matches(Regex("[0-9a-f-]{36}"))) { "Not a conversation" }; return File(folder, id + SUFFIX) }

    private fun read(file: File): SavedChat? = runCatching {
        val id = file.name.removeSuffix(SUFFIX)
        val json = JSONObject(String(sealer.open(file.readBytes(), id), Charsets.UTF_8))
        val turns = json.getJSONArray("turns")
        SavedChat(id, json.getString("assistant"), json.getLong("started"), json.getLong("updated"),
            (0 until turns.length()).map { i -> turns.getJSONObject(i).let { Turn(it.getString("role"), it.getString("text")) } })
    }.getOrNull()

    private fun write(chat: SavedChat) {
        check(folder.isDirectory || folder.mkdirs()) { "There's no room to save conversations" }
        val turns = JSONArray().apply { chat.turns.forEach { put(JSONObject().put("role", it.role).put("text", it.text)) } }
        val json = JSONObject().put("version", 1).put("assistant", chat.assistant).put("started", chat.started).put("updated", chat.updated).put("turns", turns)
        // Written beside the old file and swapped in, so a crash can't leave half a conversation.
        val next = File(folder, "${chat.id}.new")
        next.writeBytes(sealer.seal(json.toString().toByteArray(Charsets.UTF_8), chat.id))
        check(next.renameTo(file(chat.id))) { next.delete(); "The conversation couldn't be saved" }
    }

    companion object {
        private const val SUFFIX = ".chat"

        fun search(chats: List<SavedChat>, query: String): List<SavedChat> {
            val words = query.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (words.isEmpty()) return chats
            return chats.filter { chat -> val text = (chat.assistant + " " + chat.turns.joinToString(" ") { it.text }).lowercase(); words.all { it in text } }
        }

        fun export(chats: List<SavedChat>, zone: ZoneId = ZoneId.systemDefault()): String {
            val time = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ROOT).withZone(zone)
            return chats.joinToString("\n\n---\n\n") { chat ->
                "# ${chat.title}\n\n${chat.assistant}, ${time.format(Instant.ofEpochMilli(chat.started))}\n\n" +
                    chat.turns.joinToString("\n\n") { "**${if (it.role == "user") "You" else chat.assistant}:** ${it.text}" }
            } + "\n"
        }
    }
}
