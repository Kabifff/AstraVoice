package com.kabifff.astravoice

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioDeviceInfo
import android.os.IBinder
import androidx.annotation.VisibleForTesting
import com.kabifff.astravoice.features.Assistants
import com.kabifff.astravoice.features.CommandRouter
import com.kabifff.astravoice.features.Heard
import com.kabifff.astravoice.features.Language
import com.kabifff.astravoice.features.PipCommand
import com.kabifff.astravoice.features.PipMood
import com.kabifff.astravoice.features.PipWords
import com.kabifff.astravoice.features.ReplyMode
import com.kabifff.astravoice.features.Route
import com.kabifff.astravoice.features.Routing
import com.kabifff.astravoice.features.SpeechGate
import com.kabifff.astravoice.features.Statement
import com.kabifff.astravoice.features.WakeMatcher
import com.kabifff.astravoice.features.WakeSession
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Listens for wake phrases, asks the chosen assistant and speaks the reply.
 *
 * Exactly one [turn] is current. Work that finishes after the service stopped, or after a newer turn began, is ignored,
 * and every path out of a turn ends in [resume], so a failed request can't leave the service deaf.
 */
class ListeningService : Service() {
    @Volatile private var running = false
    @Volatile private var turn = 0
    /** Fixed while listening, because it decides which model is loaded. */
    @Volatile private var language = Language.ENGLISH
    private val words get() = PipWords.of(language)
    @Volatile private var paused = false
    private val pauseLock = Object()
    /** What went wrong in the current turn, for Pip to show. */
    @Volatile private var trouble: PipMood? = null
    @Volatile private var reopen: () -> Unit = {}
    private val headset by lazy { HeadsetMicrophone(this) { reopen() } }
    private val turns = AtomicInteger()
    private val session = WakeSession()
    private lateinit var speaker: Speaker
    private lateinit var worker: ExecutorService
    @Volatile private var handoff: Notification.Action? = null
    @Volatile private var speaking = false
    /** Stops the network requests of the current turn. */
    @Volatile private var onCancel: () -> Unit = {}
    @Volatile private var lastQuestion: String? = null
    @Volatile private var lastReply: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, "Listening", NotificationManager.IMPORTANCE_LOW))
        speaker = Speaker(this)
        // A cancelled request may still be waiting on the network, so the next one needs its own thread.
        worker = Executors.newCachedThreadPool()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            STOP -> { stopSelf(); return START_NOT_STICKY }
            PAUSE, RESUME -> { if (running) pause(intent.action == PAUSE) else stopSelf(); return START_NOT_STICKY }
            SKIP -> { if (!running) stopSelf() else if (speaking) speaker.stop() else { onCancel(); resume(turn) }; return START_NOT_STICKY }
        }
        if (running) return START_NOT_STICKY
        try {
            startForeground(NOTE, notification("Loading the speech model"), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            check(checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) { "Microphone permission is off." }
        } catch (e: Exception) {
            VoiceDiagnostics.error("Listening couldn't start: ${e.message}")
            stopSelf()
            return START_NOT_STICKY
        }
        running = true
        VoiceDiagnostics.update { VoiceDiagnostics.Snapshot(running = true, state = "Loading the speech model") }
        ListeningWidget.refresh(this)
        if (VoiceSettings.usesHeadset(this)) headset.start()
        Thread(::listen, "astravoice-listen").start()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        running = false
        turn = 0
        onCancel()
        worker.shutdownNow()
        headset.stop()
        synchronized(pauseLock) { pauseLock.notifyAll() }
        speaker.shutdown()
        getSystemService(NotificationManager::class.java).cancel(NOTE)
        VoiceDiagnostics.update { it.copy(running = false, paused = false, state = "Stopped", level = 0, mood = PipMood.SLEEPING) }
        ListeningWidget.refresh(this)
        super.onDestroy()
    }

    // --- Listening ---

    private fun listen() {
        try {
            language = VoiceSettings.language(this)
            val folder = ModelInstall.recover(filesDir, language)
            check(ModelInstall.isComplete(folder)) { "Install the ${language.label} speech model first." }
            Model(folder.absolutePath).use { model ->
                Recognizer(model, Microphone.RATE.toFloat()).use { recognizer -> hear(recognizer) }
            }
        } catch (e: Throwable) { // A damaged model or missing native library throws an Error, not an Exception.
            if (running) VoiceDiagnostics.error(e.message ?: "The speech recognizer failed.")
        } finally {
            if (running) { running = false; stopSelf() }
        }
    }

    /** Pausing releases the microphone completely, so Android's microphone indicator goes off too. */
    private fun pause(on: Boolean) {
        if (paused == on) return
        if (on && turn != 0) { onCancel(); speaker.stop(); resume(turn) }
        paused = on
        if (!on) synchronized(pauseLock) { pauseLock.notifyAll() }
        VoiceDiagnostics.update { it.copy(paused = on, level = 0) }
        show(if (on) "Paused" else LISTENING, if (on) PipMood.PAUSED else PipMood.LISTENING)
        ListeningWidget.refresh(this)
    }

    private fun hear(recognizer: Recognizer) {
        while (running) {
            if (paused) { synchronized(pauseLock) { while (running && paused) pauseLock.wait() }; recognizer.reset() }
            else input(headset::input) { running && !paused }.also { source -> reopen = { (source as? Microphone)?.reopen() } }.run(events(recognizer))
        }
    }

    private fun events(recognizer: Recognizer) = object : Microphone.Events {
        private val gate = if (VoiceSettings.savesBattery(this@ListeningService)) SpeechGate() else null
        private var muted = false
        private var asked = false
        private var interruptible = false
        private var silent = false

        override fun opened(source: String) {
            VoiceDiagnostics.update { it.copy(source = source) }
            if (turn == 0) show(LISTENING)
        }

        override fun level(percent: Int, silenced: Boolean) {
            VoiceDiagnostics.update { it.copy(level = percent) }
            if (silenced != silent) {
                silent = silenced
                if (turn == 0) show(if (silenced) "Another app is using the microphone" else LISTENING)
            }
            if (turn == 0 && session.expired(System.currentTimeMillis())) { handoff = null; show(LISTENING) }
        }

        override fun audio(data: ByteArray, size: Int) {
            // Recognition pauses during a turn so the phone doesn't answer its own voice.
            if (turn != 0) {
                // Through the loudspeaker the reply drowns out the command (measured with real recognition), so only with headphones.
                if (!asked && speaking) { asked = true; interruptible = VoiceSettings.interruptible(this@ListeningService) && headphones(this@ListeningService) }
                if (speaking && interruptible) interrupt(data, size) else muted = true
                return
            }
            asked = false
            if (muted) { recognizer.reset(); muted = false }
            val parts = gate?.pass(data.copyOf(size), Microphone.loudness(data, size)) ?: listOf(data)
            parts.forEach { part -> if (turn == 0 && recognizer.acceptWaveForm(part, minOf(size, part.size))) phrase(JSONObject(recognizer.result).optString("text")) }
        }

        /** Listens only for "Hey Pip, stop" while a reply plays. */
        private fun interrupt(data: ByteArray, size: Int) {
            if (!muted) { recognizer.reset(); muted = true }
            val done = recognizer.acceptWaveForm(data, size)
            val heard = if (done) JSONObject(recognizer.result).optString("text") else JSONObject(recognizer.partialResult).optString("partial")
            if (!WakeMatcher.interrupts(heard, VoiceSettings.wakes(this@ListeningService).getValue(Assistants.PIP))) return
            VoiceDiagnostics.update { it.copy(words = heard.takeLast(160)) }
            val mine = turn
            onCancel()
            resume(mine)
            speaker.stop()
        }

        override fun lost(retryMs: Long) {
            recognizer.reset()
            VoiceDiagnostics.update { it.copy(level = 0) }
            if (turn == 0) show("Microphone unavailable. Trying again", PipMood.TROUBLE)
        }
    }

    private fun phrase(spoken: String) {
        if (spoken.isBlank()) return
        VoiceDiagnostics.update { it.copy(words = spoken.take(160)) }
        when (val heard = session.hear(spoken, System.currentTimeMillis(), VoiceSettings.wakes(this), VoiceSettings.sensitivity(this))) {
            Heard.Ignored -> Unit
            is Heard.Activated -> {
                activated(heard.assistant)
                handoff = if (handsOff(heard.assistant)) CoffeeTalkBridge.action(this, "") else null
                show("${heard.assistant} is listening. Ask a question", PipMood.WAKE)
            }
            is Heard.Question -> {
                if (heard.justActivated) activated(heard.assistant)
                question(heard.assistant, heard.text)
            }
        }
    }

    private fun activated(assistant: String) {
        VoiceDiagnostics.update { it.copy(wake = assistant, error = "", route = "") }
        SoundFeedback.play(assistant, true)
    }

    // --- Answering ---

    private fun handsOff(assistant: String) = assistant == Assistants.COFFEETALK && !CoffeeTalkConfig(this).direct

    private fun question(assistant: String, text: String) {
        if (assistant == Assistants.PIP) { command(text); return }
        lastQuestion = text
        if (handsOff(assistant)) {
            handoff = CoffeeTalkBridge.action(this, text)
            show(if (handoff == null) "CoffeeTalk isn't installed on this phone" else "Tap Open CoffeeTalk to ask there")
            return
        }
        if (Assistants.find(assistant)?.hasApi != true) { say(assistant, "$assistant doesn't offer a way for other apps to talk to it yet.", failed = true); return }
        work(assistant, "Asking $assistant") { Answers.ask(this, assistant, text) }
    }

    private fun command(text: String) {
        when (val command = CommandRouter.route(text, lastQuestion, language)) {
            PipCommand.StopListening -> { running = false; stopSelf() }
            PipCommand.Time -> say(Assistants.PIP, words.itIs(LocalTime.now().format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(language.locale))))
            PipCommand.Date -> say(Assistants.PIP, words.today(LocalDate.now().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(language.locale))))
            PipCommand.NewConversation -> { SavedConversations.startOver(); lastQuestion = null; say(Assistants.PIP, words.fresh) }
            PipCommand.Repeat -> lastReply?.let { speak(begin("Speaking"), it) } ?: say(Assistants.PIP, words.nothingToRepeat)
            is PipCommand.AskEveryone -> roundtable(command.question)
            is PipCommand.Ask -> if (command.question.isNotEmpty()) question(command.assistant, command.question) else {
                session.expect(command.assistant, System.currentTimeMillis())
                activated(command.assistant)
                show("${command.assistant} is listening. Ask a question", PipMood.WAKE)
            }
            is PipCommand.Speak -> {
                VoiceSettings.setReplyMode(this, command.mode)
                say(Assistants.PIP, when (command.mode) { ReplyMode.SILENT -> words.silent; ReplyMode.WHISPER -> words.whisper; else -> words.normal })
            }
            PipCommand.CompareAnswers -> compare()
            is PipCommand.Debate -> debate(command.topic)
            is PipCommand.Question -> route(command.text)
            PipCommand.Unknown -> say(Assistants.PIP, words.help, failed = true)
        }
    }

    /** Passes a question asked of Pip to an assistant, and always says when that isn't the one the user prefers. */
    private fun route(text: String) {
        val now = Answers.situation(this)
        when (val route = Routing.choose(text, now)) {
            is Route.To -> {
                VoiceDiagnostics.update { it.copy(route = "${route.assistant} answered. ${route.reason}.") }
                lastQuestion = text
                val notice = if (route.fallback) words.steppedIn(now.preferred.orEmpty(), route.assistant) else ""
                work(route.assistant, "Asking ${route.assistant}") { notice + Answers.ask(this, route.assistant, text) }
            }
            Route.Everyone -> roundtable(text)
            is Route.Nobody -> say(Assistants.PIP, route.reason, failed = true)
        }
    }

    /** Reads each answer aloud in the order they arrive. */
    private fun roundtable(question: String) {
        lastQuestion = question
        val members = Roundtable.members(this)
        if (members.isEmpty()) { say(Assistants.PIP, words.nobody, failed = true); return }
        val answered = LinkedBlockingQueue<Roundtable.Seat>()
        var left = members.size
        series("Asking ${members.joinToString()}", stop = Roundtable::cancel, start = { Roundtable.ask(members, question, { Answers.ask(this, it, question) }, answered::add) }) {
            if (left == 0) End else answered.poll(200, TimeUnit.MILLISECONDS)?.let { seat ->
                left--
                seat.assistant to (seat.answer?.let { words.says(seat.assistant, it) } ?: "${seat.assistant} couldn't answer. ${seat.problem}")
            }
        }
    }

    private fun compare() {
        val judge = Roundtable.round.value.answers.takeIf { it.size > 1 }?.first()?.first
        if (judge == null) { say(Assistants.PIP, words.needAnswers, failed = true); return }
        work(judge, "$judge is comparing the answers") {
            val done = LinkedBlockingQueue<Roundtable.Seat>()
            Roundtable.compare(judge, { prompt, system -> Answers.once(this, judge, prompt, system).text }, done::add)
            done.take().let { it.answer ?: throw IllegalStateException(it.problem) }
        }
    }

    private fun debate(topic: String) {
        val members = Roundtable.members(this).take(4)
        if (members.size < 2) { say(Assistants.PIP, words.needTwo, failed = true); return }
        val plan = try { Debate.Plan(topic, members, VoiceSettings.debateRounds(this), VoiceSettings.debateTokens(this)) }
        catch (e: IllegalArgumentException) { say(Assistants.PIP, e.message.orEmpty(), failed = true); return }
        if (Debate.state.value.running) { say(Assistants.PIP, words.debateRunning, failed = true); return }
        val said = LinkedBlockingQueue<Statement>(); val over = CountDownLatch(1)
        series("Holding a debate", stop = Debate::cancel, start = {
            worker.execute { try { Debate.run(plan, { who, prompt, system -> Answers.once(this, who, prompt, system) }, said::add) } finally { over.countDown() } }
        }) {
            val finished = over.count == 0L
            val statement = said.poll(200, TimeUnit.MILLISECONDS)
            when {
                statement != null -> statement.speaker to if (statement.speaker == Debate.SUMMARY) words.summary(statement.text) else "${statement.speaker}, ${words.side(members.indexOf(statement.speaker))}: ${statement.text}"
                finished -> End
                else -> null
            }
        }
    }

    /**
     * Speaks several pieces in one turn as they become available. [next] returns a speaker and text, null when nothing is
     * ready yet, or [End]. "Skip reply" skips one piece; cancelling calls [stop].
     */
    private fun series(status: String, stop: () -> Unit, start: () -> Unit, next: () -> Pair<String, String>?) {
        val mine = begin(status)
        onCancel = stop
        worker.execute {
            try {
                start()
                lastReply = null
                while (true) {
                    val piece = next()
                    if (turn != mine) return@execute
                    if (piece == null) continue
                    if (piece === End) break
                    lastReply = listOfNotNull(lastReply, piece.second).joinToString("\n")
                    VoiceDiagnostics.update { it.copy(reply = lastReply.orEmpty()) }
                    val spoken = CountDownLatch(1)
                    speaking = true
                    show("${piece.first} is speaking", PipMood.SPEAKING)
                    speaker.speak(piece.second, VoiceSettings.replyMode(this), language.locale) { spoken.countDown() }
                    spoken.await()
                    if (turn != mine) return@execute
                    speaking = false
                    show("Waiting for more", PipMood.THINKING)
                }
            } catch (_: InterruptedException) { /* Listening was stopped. */
            } catch (e: Exception) { VoiceDiagnostics.error(e.message ?: "That didn't work.") }
            resume(mine)
        }
    }

    /** Runs [job] off the listening thread and speaks what it returns, or why it failed. */
    private fun work(assistant: String, status: String, job: () -> String) {
        val mine = begin(status)
        val cancellation = Cancellation()
        onCancel = cancellation::cancel
        try {
            worker.execute {
                val result = runCatching { cancellation.use(job) }
                if (turn != mine) return@execute
                result.onSuccess { speak(mine, it) }.onFailure {
                    val reason = it.message ?: "The request failed."
                    trouble = if (reason == AiClient.OFFLINE) PipMood.OFFLINE else PipMood.TROUBLE
                    SoundFeedback.play(assistant, false)
                    VoiceDiagnostics.error(reason)
                    speak(mine, reason)
                }
            }
        } catch (_: RejectedExecutionException) { resume(mine) }
    }

    private fun say(assistant: String, text: String, failed: Boolean = false) {
        if (failed) SoundFeedback.play(assistant, false)
        val mine = begin("Speaking")
        if (failed) trouble = PipMood.TROUBLE
        speak(mine, text)
    }

    private fun begin(status: String): Int {
        handoff = null
        onCancel = {}
        trouble = null
        val mine = turns.incrementAndGet()
        turn = mine
        show(status, PipMood.THINKING)
        return mine
    }

    private fun speak(mine: Int, text: String) {
        VoiceDiagnostics.update { it.copy(reply = text) }
        lastReply = text
        speaking = true
        show("Speaking", trouble ?: PipMood.SPEAKING)
        // Problems are described in English, so they are read by an English voice.
        speaker.speak(text, VoiceSettings.replyMode(this), if (trouble == null || text in spokenByPip) language.locale else Locale.US) { problem ->
            if (problem != null) VoiceDiagnostics.error(problem)
            resume(mine)
        }
    }

    /** Pip's own lines that can accompany a problem and are already translated. */
    private val spokenByPip get() = words.run { setOf(help, nobody, needTwo, needAnswers, debateRunning) }

    private fun resume(mine: Int) {
        if (turn != mine) return
        speaking = false
        turn = 0
        show(LISTENING, trouble ?: PipMood.HAPPY)
    }

    // --- Notification ---

    private fun show(text: String, mood: PipMood = PipMood.LISTENING) {
        if (!running) return
        VoiceDiagnostics.update { it.copy(state = text, mood = mood) }
        getSystemService(NotificationManager::class.java).notify(NOTE, notification(text))
    }

    private fun notification(text: String): Notification {
        val open = PendingIntent.getActivity(this, 2, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val builder = Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_mic)
            .setContentTitle("AstraVoice").setContentText(text).setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC) // Controls work on the lock screen. The text never holds questions or answers.
        if (turn != 0) builder.addAction(button(if (speaking) "Skip reply" else "Cancel question", SKIP, 3))
        handoff?.let(builder::addAction)
        builder.addAction(if (paused) button("Resume", RESUME, 4) else button("Pause", PAUSE, 5))
        return builder.addAction(button("Stop listening", STOP, 1)).build()
    }

    private fun button(label: String, action: String, code: Int): Notification.Action {
        return Notification.Action.Builder(null, label, control(this, action, code)).build()
    }

    companion object {
        /** Marks the end of a series. Compared by identity. */
        private val End = Pair("", "")
        private const val CHANNEL = "listen"
        private const val NOTE = 101
        const val STOP = "STOP"
        const val PAUSE = "PAUSE"
        const val RESUME = "RESUME"
        private const val SKIP = "SKIP"
        private const val LISTENING = "Listening for a wake phrase"

        @VisibleForTesting internal var headphones: (Context) -> Boolean = HeadsetMicrophone::headphonesConnected
        @VisibleForTesting internal var input: (preferred: () -> AudioDeviceInfo?, running: () -> Boolean) -> AudioInput = ::Microphone

        /** Works only while the service runs, which is when its buttons are shown. */
        fun control(context: Context, action: String, code: Int = action.hashCode()): PendingIntent = PendingIntent.getService(context, code,
            Intent(context, ListeningService::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        fun start(context: Context) { context.startForegroundService(Intent(context, ListeningService::class.java)) }
        fun stop(context: Context) { context.stopService(Intent(context, ListeningService::class.java)) }
    }
}
