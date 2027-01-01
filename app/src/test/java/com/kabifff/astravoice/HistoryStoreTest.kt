package com.kabifff.astravoice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.ZoneOffset
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec

class HistoryStoreTest {
    @get:Rule val temp = TemporaryFolder()
    private class TestSealer : Sealer {
        private val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        private fun cipher(mode: Int, name: String, iv: ByteArray? = null) = Cipher.getInstance("AES/GCM/NoPadding").apply {
            if (iv == null) init(mode, key) else init(mode, key, GCMParameterSpec(128, iv)); updateAAD(name.toByteArray())
        }
        override fun seal(plain: ByteArray, name: String) = cipher(Cipher.ENCRYPT_MODE, name).let { it.iv + it.doFinal(plain) }
        override fun open(sealed: ByteArray, name: String): ByteArray = cipher(Cipher.DECRYPT_MODE, name, sealed.copyOf(12)).doFinal(sealed, 12, sealed.size - 12)
    }
    private lateinit var folder: File
    private lateinit var store: HistoryStore
    private val sealer = TestSealer()
    @Before fun setUp() { folder = File(temp.root, "history"); store = HistoryStore(folder, sealer) }

    @Test fun keepsConversationAcrossRestart() {
        val id = store.append(null, "Claude", "What is rain?", "Water.", 1_000)
        assertEquals(id, store.append(id, "Claude", "And snow?", "Frozen water.", 2_000))
        val chat = HistoryStore(folder, sealer).load().chats.single()
        assertEquals(listOf("What is rain?", "Water.", "And snow?", "Frozen water."), chat.turns.map { it.text })
        assertEquals(1_000L to 2_000L, chat.started to chat.updated)
        assertEquals("What is rain?", chat.title)
    }
    @Test fun nothingReadableReachesStorage() {
        store.append(null, "Claude", "my secret plan", "a private answer", 1)
        folder.listFiles()!!.single().let { file ->
            val raw = String(file.readBytes(), Charsets.ISO_8859_1) + file.name
            listOf("secret", "private", "Claude", "user").forEach { assertFalse(it, raw.contains(it)) }
        }
    }
    @Test fun assistantsNeverShareAConversation() {
        val id = store.append(null, "Claude", "a", "b", 1)
        assertNotEquals(id, store.append(id, "Gemini", "c", "d", 2))
        assertEquals(2, store.load().chats.size)
    }
    @Test fun damagedOrSwappedFilesAreCountedNotShown() {
        val a = store.append(null, "Claude", "a", "b", 1); val b = store.append(null, "Gemini", "c", "d", 2)
        File(folder, "$a.chat").copyTo(File(folder, "$b.chat"), overwrite = true)
        store.load().let { assertEquals(1, it.chats.size); assertEquals(1, it.unreadable) }
        assertEquals(2, HistoryStore(folder, TestSealer()).load().unreadable)
    }
    @Test fun deletesOneOldOrAll() {
        val old = store.append(null, "Claude", "old", "x", 1_000); val new = store.append(null, "Claude", "new", "x", 9_000)
        assertEquals(1, store.deleteBefore(5_000))
        assertEquals(listOf(new), store.load().chats.map { it.id })
        store.delete(old); store.delete(new)
        assertTrue(folder.listFiles()!!.isEmpty())
        store.append(null, "Claude", "q", "a", 1); store.deleteAll()
        assertFalse(folder.exists())
        assertThrows(IllegalArgumentException::class.java) { store.delete("../secrets") }
    }
    @Test fun searchesAndExports() {
        store.append(null, "Claude", "What is Rain?", "Water.", 0); store.append(null, "Gemini", "What is snow?", "Ice.", 1)
        val chats = store.load().chats
        assertEquals("Claude", HistoryStore.search(chats, "  RAIN water ").single().assistant)
        assertEquals("Gemini", HistoryStore.search(chats, "gemini").single().assistant)
        assertTrue(HistoryStore.search(chats, "rain snow").isEmpty())
        assertEquals(2, HistoryStore.search(chats, " ").size)
        assertEquals("# What is Rain?\n\nClaude, 1970-01-01 00:00\n\n**You:** What is Rain?\n\n**Claude:** Water.\n", HistoryStore.export(chats.filter { it.assistant == "Claude" }, ZoneOffset.UTC))
    }
}
