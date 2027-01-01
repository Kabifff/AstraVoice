package com.kabifff.astravoice.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.kabifff.astravoice.AiClient
import com.kabifff.astravoice.AiProtocol
import com.kabifff.astravoice.CoffeeTalkClient
import com.kabifff.astravoice.CoffeeTalkConfig
import com.kabifff.astravoice.CoffeeTalkProtocol
import com.kabifff.astravoice.SecureKeys
import com.kabifff.astravoice.VoiceSettings
import com.kabifff.astravoice.features.Assistant
import com.kabifff.astravoice.features.Assistants
import com.kabifff.astravoice.features.Language
import com.kabifff.astravoice.features.Persona
import com.kabifff.astravoice.features.WakeMatcher

@Composable
fun WakePhraseField(assistant: Assistant) {
    val context = LocalContext.current
    val language = remember { VoiceSettings.language(context) }
    val standard = language.wakes.getValue(assistant.id)
    var phrase by remember { mutableStateOf(VoiceSettings.wakes(context).getValue(assistant.id)) }
    var saved by remember { mutableStateOf(phrase) }
    var message by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf(false) }
    fun save(text: String) {
        val cleaned = text.trim()
        val rival = WakeMatcher.conflict(assistant.id, cleaned, VoiceSettings.wakes(context), VoiceSettings.sensitivity(context))
        problem = true
        message = when {
            WakeMatcher.normalize(cleaned).isEmpty() -> "Enter a phrase to say."
            cleaned.length > 80 -> "Use 80 characters or fewer."
            rival != null -> "That sounds too much like the phrase for $rival."
            else -> {
                VoiceSettings.prefs(context).edit().putString(language.wakeKey(assistant.id), cleaned).apply()
                phrase = cleaned; saved = cleaned; problem = false
                "Say \"$cleaned\" to ask ${assistant.id}."
            }
        }
    }
    OutlinedTextField(phrase, { phrase = it; message = "" }, label = { Text("Wake phrase, ${language.label}") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Row {
        TextButton(enabled = phrase.trim() != saved, onClick = { save(phrase) }) { Text("Save phrase") }
        if (saved != standard) TextButton(onClick = { save(standard) }) { Text("Use \"$standard\"") }
    }
    Feedback(message, problem)
}

@Composable
private fun KeyField(label: String, hasKey: Boolean, onSave: (String) -> Unit, onDelete: () -> Unit) {
    var typed by remember { mutableStateOf("") }
    OutlinedTextField(
        typed, { typed = it }, label = { Text(if (hasKey) "$label (saved)" else label) }, singleLine = true,
        visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth(),
    )
    Row {
        TextButton(enabled = typed.isNotBlank(), onClick = { onSave(typed.trim()); typed = "" }) { Text(if (hasKey) "Replace key" else "Save key") }
        if (hasKey) TextButton(onClick = onDelete) { Text("Delete key") }
    }
}

@Composable
private fun ModelChoices(models: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    var all by remember(models) { mutableStateOf(false) }
    val shown = if (all || models.size <= 8) models else models.take(8)
    shown.forEach { (id, name) -> ChoiceRow(name, id == selected, id.takeIf { it != name }) { onSelect(id) } }
    if (shown.size < models.size) TextButton(onClick = { all = true }) { Text("Show all ${models.size} models") }
}

@Composable
private fun PersonaPicker(assistant: String) {
    val context = LocalContext.current
    var persona by remember { mutableStateOf(VoiceSettings.persona(context, assistant)) }
    var custom by remember { mutableStateOf(VoiceSettings.customPersona(context, assistant)) }
    var open by remember { mutableStateOf(false) }
    fun save(next: Persona, text: String) { persona = next; custom = text; VoiceSettings.setPersona(context, assistant, next, text) }
    TextButton(onClick = { open = !open }) { Text("Style: ${persona.label}") }
    if (!open) return
    Persona.entries.forEach { ChoiceRow(it.label, it == persona, it.instruction.ifEmpty { null }) { save(it, custom) } }
    if (persona == Persona.CUSTOM) {
        OutlinedTextField(custom, { save(persona, it.take(Persona.MAX_CUSTOM)) }, label = { Text("How should $assistant answer?") }, minLines = 3, modifier = Modifier.fillMaxWidth())
    }
    if (persona != Persona.STANDARD || custom.isNotEmpty()) TextButton(onClick = { save(Persona.STANDARD, "") }) { Text("Reset style") }
}

@Composable
fun ProviderCard(assistant: Assistant) = Section(assistant.id) {
    val context = LocalContext.current
    val prefs = remember { VoiceSettings.prefs(context) }
    val vault = remember { SecureKeys(context) }
    val background = rememberBackground()
    val name = assistant.id
    var model by remember { mutableStateOf(prefs.getString("model_$name", "").orEmpty()) }
    var hasKey by remember { mutableStateOf(vault.exists(name)) }
    var models by remember { mutableStateOf(emptyList<AiProtocol.Model>()) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf(false) }

    WakePhraseField(assistant)
    if (!assistant.hasApi) {
        Note("$name doesn't offer a way for other apps to talk to it, so it can't answer here yet.")
        return@Section
    }
    fun setModel(id: String) { model = id; prefs.edit().putString("model_$name", id.trim()).apply() }
    fun findModels() {
        busy = true; message = "Checking with $name"; problem = false
        var found = emptyList<AiProtocol.Model>()
        background({ found = AiClient.models(name, checkNotNull(vault.get(name)) { "This key can't be read any more. Save it again." }) }) { error ->
            busy = false; problem = error != null; models = found
            message = error?.message ?: if (found.isEmpty()) "The key works, but no chat models were listed." else "The key works. Choose a model."
        }
    }
    KeyField("$name API key", hasKey, onSave = { vault.put(name, it); hasKey = true; findModels() }, onDelete = {
        vault.put(name, ""); hasKey = false; models = emptyList(); message = "Key deleted"; problem = false
    })
    OutlinedTextField(model, ::setModel, label = { Text("Model") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Button(enabled = hasKey && !busy, onClick = ::findModels) { Text("Test key and find models") }
    Feedback(message, problem)
    ModelChoices(models.map { it.id to it.name }, model, ::setModel)
    PersonaPicker(name)
    if (!hasKey) Note("Questions to $name go to its servers and are billed to your key.")
}

@Composable
fun CoffeeTalkCard(assistant: Assistant) = Section("CoffeeTalk") {
    val context = LocalContext.current
    val config = remember { CoffeeTalkConfig(context) }
    var direct by remember { mutableStateOf(config.direct) }
    var remote by remember { mutableStateOf(config.remote) }
    WakePhraseField(assistant)
    ToggleRow("Speak replies here", direct, if (direct) "AstraVoice asks CoffeeTalk and reads the reply aloud." else "Questions open in the CoffeeTalk app instead.") {
        direct = it; config.direct = it
    }
    if (!direct) return@Section
    ChoiceRow("CoffeeTalk on this phone", !remote, "Questions never leave the phone.") { remote = false; config.remote = false }
    ChoiceRow("CoffeeTalk on my computer", remote, "Uses an https address, from Tailscale or Cloudflare Tunnel.") { remote = true; config.remote = true }
    key(remote) { CoffeeTalkServer(config, remote) }
    PersonaPicker(assistant.id)
}

@Composable
private fun CoffeeTalkServer(config: CoffeeTalkConfig, remote: Boolean) {
    val background = rememberBackground()
    var address by remember { mutableStateOf(config.address) }
    var hasKey by remember { mutableStateOf(config.hasKey()) }
    var model by remember { mutableStateOf(config.model()) }
    var models by remember { mutableStateOf(emptyList<CoffeeTalkProtocol.Model>()) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf(false) }

    fun setModel(id: String) { model = id; config.setModel(id) }
    fun test() {
        busy = true; message = "Connecting"; problem = false
        var result: CoffeeTalkClient.Check? = null
        background({ result = config.client().check(config.model()) }) { error ->
            busy = false
            models = result?.models.orEmpty()
            CoffeeTalkProtocol.choose(config.model(), models)?.let { setModel(it.id) }
            problem = result?.ok != true
            message = error?.message ?: result?.message.orEmpty()
        }
    }
    if (remote) {
        OutlinedTextField(address, { address = it }, label = { Text("Address, like https://coffeetalk.example.ts.net") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), modifier = Modifier.fillMaxWidth())
        TextButton(enabled = address != config.address, onClick = {
            runCatching { CoffeeTalkProtocol.remoteAddress(address) }.onSuccess {
                config.address = it; address = it; hasKey = config.hasKey(); models = emptyList(); message = "Address saved"; problem = false
            }.onFailure { message = it.message.orEmpty(); problem = true }
        }) { Text("Save address") }
    }
    KeyField(if (remote) "CoffeeTalk API key" else "CoffeeTalk API key (optional)", hasKey, onSave = { config.setKey(it); hasKey = true; test() }, onDelete = {
        config.setKey(""); hasKey = false; message = "Key deleted"; problem = false
    })
    OutlinedTextField(model, ::setModel, label = { Text("Model") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        Button(enabled = !busy, onClick = ::test) { Text("Test and find models") }
        if (model.isNotBlank()) OutlinedButton(onClick = { setModel("") }) { Text("Clear model") }
    }
    Feedback(message, problem)
    ModelChoices(models.map { it.id to it.name }, model, ::setModel)
}

@Composable
fun PipCard(assistant: Assistant) = Section("Pip") {
    WakePhraseField(assistant)
    val context = LocalContext.current
    var prefers by remember { mutableStateOf(VoiceSettings.pipPrefers(context)) }
    Text("Who answers questions you ask Pip?")
    ChoiceRow("Choose for me", prefers == null, "CoffeeTalk when it's set up, because it's private and free") { prefers = null; VoiceSettings.setPipPrefers(context, null) }
    Assistants.answering.forEach { id ->
        ChoiceRow(id, prefers == id, if (id == Assistants.COFFEETALK) "Never falls back to a company's AI" else "CoffeeTalk steps in when $id can't, and Pip says so") {
            prefers = id; VoiceSettings.setPipPrefers(context, id)
        }
    }
    Note("Start or end a question with \"privately\" to keep it with CoffeeTalk. Pip also runs commands:")
    if (VoiceSettings.language(context) == Language.SPANISH) {
        listOf("«Pregunta a todos sobre los agujeros negros»", "«Compara las respuestas»", "«Debate sobre el trabajo remoto»", "«¿Qué hora es?»", "«Nueva conversación»", "«Habla bajo»", "«Deja de escuchar»").forEach { Text(it) }
    } else listOf("\"Compare the answers\"", "\"Debate remote work\"", "\"Ask everyone about black holes\"", "\"Ask Gemini what rain is\"", "\"What time is it?\"", "\"New conversation\"", "\"Repeat that\"", "\"Stop listening\"").forEach { Text(it) }
}
