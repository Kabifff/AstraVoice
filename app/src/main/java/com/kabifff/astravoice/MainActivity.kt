package com.kabifff.astravoice

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.kabifff.astravoice.features.Assistants
import com.kabifff.astravoice.features.Themes
import com.kabifff.astravoice.ui.AppearanceCard
import com.kabifff.astravoice.ui.AskCard
import com.kabifff.astravoice.ui.AstraTheme
import com.kabifff.astravoice.ui.ChatsScreen
import com.kabifff.astravoice.ui.CoffeeTalkCard
import com.kabifff.astravoice.ui.DebateCard
import com.kabifff.astravoice.ui.Header
import com.kabifff.astravoice.ui.LanguageCard
import com.kabifff.astravoice.ui.LastReplyCard
import com.kabifff.astravoice.ui.LimitWarning
import com.kabifff.astravoice.ui.ListeningCard
import com.kabifff.astravoice.ui.ListeningOptionsCard
import com.kabifff.astravoice.ui.PipCard
import com.kabifff.astravoice.ui.PipCardSettings
import com.kabifff.astravoice.ui.ProviderCard
import com.kabifff.astravoice.ui.ReplyLengthCard
import com.kabifff.astravoice.ui.ReplyModeCard
import com.kabifff.astravoice.ui.RoundtableScreen
import com.kabifff.astravoice.ui.SensitivityCard
import com.kabifff.astravoice.ui.UpdatesCard
import com.kabifff.astravoice.ui.UsageCard

class MainActivity : ComponentActivity() {
    private enum class Tab(val label: String, val icon: Int) {
        HOME("Home", R.drawable.ic_mic), ASSISTANTS("Assistants", R.drawable.ic_assistants),
        ROUNDTABLE("Roundtable", R.drawable.ic_roundtable), CHATS("Chats", R.drawable.ic_chat), SETTINGS("Settings", R.drawable.ic_settings)
    }

    private val modelReady = mutableStateOf(false)
    private val modelStatus = mutableStateOf("")
    private val notice = mutableStateOf("")
    private val draft = mutableStateOf("")
    private val tab = mutableIntStateOf(0)
    private val updateStatus = mutableStateOf("Updates come from AstraVoice's GitHub releases. Android asks before installing.")
    private val release = mutableStateOf<UpdateManager.Release?>(null)

    private val permission = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (it[Manifest.permission.RECORD_AUDIO] == true) start()
        else notice.value = "AstraVoice needs the microphone to listen. Allow it in Android settings, under Apps."
    }
    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) background("Importing the speech model. This can take a minute.", modelStatus) {
            contentResolver.openInputStream(uri)!!.use { ModelInstall.importZip(filesDir, it, VoiceSettings.language(this)) }
            runOnUiThread { checkModel() }
            "Speech model ready"
        }
    }

    private fun background(working: String, status: androidx.compose.runtime.MutableState<String>, job: () -> String) {
        status.value = working
        Thread {
            val result = runCatching(job).getOrElse { it.message ?: "That didn't work." }
            runOnUiThread { status.value = result }
        }.start()
    }

    private fun start() {
        notice.value = ""
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            permission.launch(listOfNotNull(Manifest.permission.RECORD_AUDIO,
                if (Build.VERSION.SDK_INT >= 33) Manifest.permission.POST_NOTIFICATIONS else null).toTypedArray())
            return
        }
        try { ListeningService.start(this) } catch (e: Exception) { notice.value = "Listening couldn't start: ${e.message}" }
    }

    private fun checkModel() {
        runCatching { ModelInstall.recover(filesDir, VoiceSettings.language(this)) }
            .onSuccess { modelReady.value = ModelInstall.isComplete(it) }
            .onFailure { modelStatus.value = "The speech model couldn't be restored: ${it.message}" }
    }

    private fun installed() = packageManager.getPackageInfo(packageName, 0).versionName ?: "unknown"

    private fun checkUpdates() = background("Checking for updates", updateStatus) {
        val found = UpdateManager.latest()
        runOnUiThread { release.value = found }
        when {
            found == null -> "No release has been published yet. Builds from GitHub Actions aren't offered here."
            !UpdateManager.isNewer(found.label, installed()) -> { runOnUiThread { release.value = null }; "You have the newest release." }
            else -> "Version ${found.label} is available."
        }
    }

    /** Text shared or selected in another app becomes a draft. It is never sent by itself. */
    private fun receive(intent: Intent?) {
        val text = when (intent?.action) {
            Intent.ACTION_SEND -> intent.getCharSequenceExtra(Intent.EXTRA_TEXT)
            Intent.ACTION_PROCESS_TEXT -> intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)
            else -> null
        }?.toString()?.trim()
        if (!text.isNullOrEmpty()) { draft.value = text.take(4000); tab.intValue = Tab.HOME.ordinal }
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); receive(intent) }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("tab", tab.intValue)
        outState.putString("draft", draft.value)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(AndroidColor.TRANSPARENT), SystemBarStyle.dark(AndroidColor.TRANSPARENT))
        VoiceDiagnostics.deleteOldFile(this)
        tab.intValue = savedInstanceState?.getInt("tab") ?: 0
        draft.value = savedInstanceState?.getString("draft").orEmpty()
        if (savedInstanceState == null) receive(intent)
        checkModel()
        Usage.load(this)
        val prefs = VoiceSettings.prefs(this)
        val version = installed()
        val speechModels: @Composable () -> Unit = {
            LanguageCard(::checkModel) { picker.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }
        }
        setContent {
            var theme by remember { mutableStateOf(prefs.getString("theme", null) ?: Themes.palettes.first().id) }
            var tab by this.tab
            AstraTheme(Themes.palettes.firstOrNull { it.id == theme } ?: Themes.palettes.first()) {
                Scaffold(bottomBar = {
                    NavigationBar {
                        Tab.entries.forEach { item ->
                            NavigationBarItem(tab == item.ordinal, { tab = item.ordinal }, { Icon(painterResource(item.icon), null) }, label = { Text(item.label, maxLines = 1) })
                        }
                    }
                }) { insets ->
                    key(tab) {
                        Column(
                            Modifier.fillMaxSize().padding(insets).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            when (Tab.entries[tab]) {
                                Tab.HOME -> {
                                    Header(version)
                                    ListeningCard(modelReady.value, modelStatus.value, notice.value,
                                        onStart = ::start, onStop = { ListeningService.stop(this@MainActivity) })
                                    LimitWarning()
                                    if (!modelReady.value) speechModels()
                                    AskCard(draft.value) { draft.value = it }
                                    LastReplyCard()
                                }
                                Tab.ASSISTANTS -> (Assistants.all + Assistants.pip).forEach { when (it.id) { Assistants.COFFEETALK -> CoffeeTalkCard(it); Assistants.PIP -> PipCard(it); else -> ProviderCard(it) } }
                                Tab.ROUNDTABLE -> { RoundtableScreen(); DebateCard() }
                                Tab.CHATS -> ChatsScreen()
                                Tab.SETTINGS -> {
                                    speechModels()
                                    ReplyModeCard()
                                    SensitivityCard()
                                    ListeningOptionsCard()
                                    ReplyLengthCard()
                                    UsageCard()
                                    PipCardSettings()
                                    AppearanceCard(theme) { theme = it; prefs.edit().putString("theme", it).apply() }
                                    UpdatesCard(updateStatus.value, release.value != null, ::checkUpdates) {
                                        release.value?.let { item -> background("Downloading and checking the update", updateStatus) { UpdateManager.downloadAndInstall(this@MainActivity, item) } }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (savedInstanceState == null) {
            checkUpdates()
            Thread { runCatching { SavedConversations.applyRetention(this) } }.start()
        }
    }
}
