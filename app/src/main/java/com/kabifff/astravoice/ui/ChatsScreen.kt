package com.kabifff.astravoice.ui

import android.content.Context
import android.net.Uri
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kabifff.astravoice.HistoryStore
import com.kabifff.astravoice.LiveConversationMemory
import com.kabifff.astravoice.SavedChat
import com.kabifff.astravoice.SavedConversations
import com.kabifff.astravoice.Usage
import com.kabifff.astravoice.VoiceSettings
import com.kabifff.astravoice.features.Assistants
import com.kabifff.astravoice.features.Turn

private class Confirm(val title: String, val text: String, val button: String, val action: () -> Unit)

@Composable
fun ChatsScreen() {
    val context = LocalContext.current
    val background = rememberBackground()
    var revision by remember { mutableIntStateOf(0) }
    var contents by remember { mutableStateOf<HistoryStore.Contents?>(null) }
    var confirm by remember { mutableStateOf<Confirm?>(null) }
    var message by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf(false) }

    fun run(done: String, job: () -> Unit) = background(job) { error -> problem = error != null; message = error?.message ?: done; revision++ }
    LaunchedEffect(revision) {
        var loaded: HistoryStore.Contents? = null
        background({ loaded = SavedConversations.store(context).load() }) { loaded?.let { contents = it } }
    }

    PrivacySection(contents?.chats?.size ?: 0) { days ->
        VoiceSettings.setKeepDays(context, days)
        run("Saved") { SavedConversations.applyRetention(context) }
    }
    CurrentSection(revision) { assistant ->
        SavedConversations.startOver(assistant)
        message = if (assistant == null) "All assistants start fresh" else "$assistant starts fresh"; problem = false; revision++
    }
    Feedback(message, problem)
    SavedSection(
        contents, onConfirm = { confirm = it }, onExport = { uri, chats -> run("Exported") { write(context, uri, chats) } },
        onDelete = { run("Conversation deleted") { SavedConversations.delete(context, it) } },
        onDeleteAll = { run("All saved conversations deleted") { SavedConversations.deleteAll(context) } },
    )
    confirm?.let { ask ->
        AlertDialog(onDismissRequest = { confirm = null }, title = { Text(ask.title) }, text = { Text(ask.text) },
            confirmButton = { TextButton(onClick = { confirm = null; ask.action() }) { Text(ask.button) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } })
    }
}

private fun write(context: Context, uri: Uri, chats: List<SavedChat>) {
    checkNotNull(context.contentResolver.openOutputStream(uri, "wt")) { "That file couldn't be written" }.bufferedWriter().use { it.write(HistoryStore.export(chats)) }
}

@Composable
private fun PrivacySection(saved: Int, onKeep: (Int) -> Unit) = Section("Privacy") {
    val context = LocalContext.current
    var saves by remember { mutableStateOf(VoiceSettings.savesHistory(context)) }
    var incognito by remember { mutableStateOf(VoiceSettings.incognito(context)) }
    var keep by remember { mutableIntStateOf(VoiceSettings.keepDays(context)) }
    var turns by remember { mutableIntStateOf(VoiceSettings.contextTurns(context)) }
    var privateOnly by remember { mutableStateOf(VoiceSettings.privateOnly(context)) }
    ToggleRow("Private mode", privateOnly, if (privateOnly) "Only CoffeeTalk is asked. Every other assistant is blocked." else "Block every assistant except CoffeeTalk.") {
        privateOnly = it; VoiceSettings.setPrivateOnly(context, it)
    }
    ToggleRow("Save conversations", saves, "Encrypted on this phone with a key that can't leave it. Never uploaded or backed up.") { saves = it; VoiceSettings.setSavesHistory(context, it) }
    ToggleRow("Incognito", incognito, if (incognito) "Nothing is being saved. Turning this off forgets the conversation." else "Talk without saving anything.") {
        incognito = it; SavedConversations.setIncognito(context, it)
    }
    Note("Either way, questions to Claude, ChatGPT and Gemini go to those companies, which keep their own records. CoffeeTalk runs on your own devices.")
    val month by Usage.month.collectAsState()
    val asked = Usage.paid.mapNotNull { id -> month.uses[id]?.takeIf { it.requests > 0 }?.let { "$id ${it.requests}" } }
    Note(if (asked.isEmpty()) "No questions have left for a company's AI this month." else "Questions sent to companies this month: ${asked.joinToString()}.")
    if (saves || saved > 0) {
        Text("Delete saved conversations", fontWeight = FontWeight.Bold)
        listOf(0 to "Only when I delete them", 30 to "After 30 days", 90 to "After 90 days", 365 to "After a year").forEach { (days, label) ->
            ChoiceRow(label, days == keep) { keep = days; onKeep(days) }
        }
    }
    Text("Remember earlier messages", fontWeight = FontWeight.Bold)
    Note("Sent along with each question so assistants can follow the conversation. More costs more.")
    listOf(0 to "Off", 6 to "Last 3 exchanges", 12 to "Last 6 exchanges", 30 to "Last 15 exchanges").forEach { (count, label) ->
        ChoiceRow(label, count == turns) { turns = count; VoiceSettings.setContextTurns(context, count) }
    }
}

@Composable
private fun CurrentSection(revision: Int, onStartOver: (String?) -> Unit) = Section("Current conversations") {
    val active = remember(revision) { Assistants.answering.associateWith { LiveConversationMemory.sessions.history(it) }.filterValues { it.isNotEmpty() } }
    var open by remember { mutableStateOf<String?>(null) }
    if (active.isEmpty()) { Note("No conversation is in progress."); return@Section }
    Note("What each assistant remembers right now. This is kept only in memory and ends when AstraVoice closes.")
    active.forEach { (assistant, turns) ->
        Text("$assistant: ${turns.size} messages, ${turns.sumOf { it.text.length }} characters")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { open = if (open == assistant) null else assistant }) { Text(if (open == assistant) "Hide" else "Show") }
            TextButton(onClick = { onStartOver(assistant) }) { Text("New conversation") }
        }
        if (open == assistant) Transcript(assistant, turns)
    }
    if (active.size > 1) TextButton(onClick = { onStartOver(null) }) { Text("Start over with everyone") }
}

@Composable
private fun SavedSection(
    contents: HistoryStore.Contents?, onConfirm: (Confirm) -> Unit, onExport: (Uri, List<SavedChat>) -> Unit,
    onDelete: (SavedChat) -> Unit, onDeleteAll: () -> Unit,
) = Section("Saved conversations") {
    var query by remember { mutableStateOf("") }
    var open by remember { mutableStateOf<String?>(null) }
    var limit by remember { mutableIntStateOf(20) }
    var exporting by remember { mutableStateOf(emptyList<SavedChat>()) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri -> if (uri != null) onExport(uri, exporting) }
    fun export(chats: List<SavedChat>) { exporting = chats; picker.launch("AstraVoice conversations.md") }
    if (contents == null) { Note("Opening"); return@Section }
    if (contents.unreadable > 0) Note("${contents.unreadable} saved conversations can't be opened on this phone. Deleting all removes them.")
    if (contents.chats.isEmpty() && contents.unreadable == 0) { Note("Nothing saved."); return@Section }
    OutlinedTextField(query, { query = it }, label = { Text("Search") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    val found = remember(contents, query) { HistoryStore.search(contents.chats, query) }
    if (found.isEmpty()) Note("No matches.")
    found.take(limit).forEach { chat ->
        Text(chat.title, fontWeight = FontWeight.Bold)
        Note("${chat.assistant}, ${DateUtils.getRelativeTimeSpanString(chat.updated)}")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { open = if (open == chat.id) null else chat.id }) { Text(if (open == chat.id) "Hide" else "Show") }
            TextButton(onClick = { export(listOf(chat)) }) { Text("Export") }
            TextButton(onClick = { onConfirm(Confirm("Delete this conversation?", "\"${chat.title}\" will be gone for good.", "Delete") { onDelete(chat) }) }) { Text("Delete") }
        }
        if (open == chat.id) Transcript(chat.assistant, chat.turns)
    }
    if (found.size > limit) TextButton(onClick = { limit += 20 }) { Text("Show more") }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (found.isNotEmpty()) TextButton(onClick = { export(found) }) { Text(if (query.isBlank()) "Export all" else "Export matches") }
        TextButton(onClick = { onConfirm(Confirm("Delete all saved conversations?", "They will be gone for good.", "Delete all", onDeleteAll)) }) { Text("Delete all") }
    }
    Note("Exported files are plain text that anyone with the file can read.")
}

@Composable
private fun Transcript(assistant: String, turns: List<Turn>) = SelectionContainer {
    Text(turns.joinToString("\n\n") { "${if (it.role == "user") "You" else assistant}: ${it.text}" }, style = MaterialTheme.typography.bodyMedium)
}
