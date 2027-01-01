package com.kabifff.astravoice

import android.Manifest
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.kabifff.astravoice.features.Assistants
import com.kabifff.astravoice.features.Themes
import com.kabifff.astravoice.ui.AppearanceCard
import com.kabifff.astravoice.ui.AstraTheme
import com.kabifff.astravoice.ui.ChatsScreen
import com.kabifff.astravoice.ui.CoffeeTalkCard
import com.kabifff.astravoice.ui.DebateCard
import com.kabifff.astravoice.ui.Header
import com.kabifff.astravoice.ui.LastReplyCard
import com.kabifff.astravoice.ui.LimitWarning
import com.kabifff.astravoice.ui.ListeningCard
import com.kabifff.astravoice.ui.PipCard
import com.kabifff.astravoice.ui.ProviderCard
import com.kabifff.astravoice.ui.ReplyLengthCard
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
    private val updateStatus = mutableStateOf("Updates come from AstraVoice's GitHub releases. Android asks before installing.")
    private val release = mutableStateOf<UpdateManager.Release?>(null)

    private val permission = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (it[Manifest.permission.RECORD_AUDIO] == true) start()
        else notice.value = "AstraVoice needs the microphone to listen. Allow it in Android settings, under Apps."
    }
    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) background("Importing the speech model. This can take a minute.", modelStatus) {
            contentResolver.openInputStream(uri)!!.use { ModelInstall.importZip(filesDir, it) }
            runOnUiThread { modelReady.value = true }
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

    private fun checkUpdates() = background("Checking for updates", updateStatus) {
        val found = UpdateManager.latest()
        runOnUiThread { release.value = found }
        if (found == null) "No release has been published yet." else "Latest release: ${found.label}"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(AndroidColor.TRANSPARENT), SystemBarStyle.dark(AndroidColor.TRANSPARENT))
        VoiceDiagnostics.deleteOldFile(this)
        runCatching { ModelInstall.recover(filesDir) }
            .onSuccess { modelReady.value = ModelInstall.isComplete(it) }
            .onFailure { modelStatus.value = "The speech model couldn't be restored: ${it.message}" }
        if (!modelReady.value && modelStatus.value.isEmpty()) {
            modelStatus.value = "Download vosk-model-small-en-us-0.15.zip from alphacephei.com/vosk/models, then import it without unzipping."
        }
        Usage.load(this)
        val prefs = VoiceSettings.prefs(this)
        val version = packageManager.getPackageInfo(packageName, 0).versionName ?: "unknown"
        setContent {
            var theme by remember { mutableStateOf(prefs.getString("theme", null) ?: Themes.palettes.first().id) }
            var tab by rememberSaveable { mutableIntStateOf(0) }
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
                                        onImport = { picker.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                                        onStart = ::start, onStop = { ListeningService.stop(this@MainActivity) })
                                    LimitWarning()
                                    LastReplyCard()
                                }
                                Tab.ASSISTANTS -> (Assistants.all + Assistants.pip).forEach { when (it.id) { Assistants.COFFEETALK -> CoffeeTalkCard(it); Assistants.PIP -> PipCard(it); else -> ProviderCard(it) } }
                                Tab.ROUNDTABLE -> { RoundtableScreen(); DebateCard() }
                                Tab.CHATS -> ChatsScreen()
                                Tab.SETTINGS -> {
                                    SensitivityCard()
                                    ReplyLengthCard()
                                    UsageCard()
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
