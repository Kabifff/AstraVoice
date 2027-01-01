package com.kabifff.astravoice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.kabifff.astravoice.features.ReplyMode
import com.kabifff.astravoice.features.SpeechText
import java.util.Locale

/**
 * Speaks replies and always reports back exactly once. Listening is paused while something is spoken, so a speech engine
 * that fails to start or never says it finished must not leave the service deaf.
 */
class Speaker(private val context: Context) {
    private class Job(val parts: List<String>, val done: (error: String?) -> Unit)

    private val main = Handler(Looper.getMainLooper())
    private val audio = context.getSystemService(AudioManager::class.java)
    private val voice = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(voice).build()
    private var engineState = STARTING
    private var job: Job? = null
    private var serial = 0
    private var volume = 1f
    private var locale = Locale.US
    private var spoken: Locale? = null
    private val watchdog = Runnable { finish("The phone's text-to-speech didn't respond. Check it in Android settings.") }
    private val engine: TextToSpeech = TextToSpeech(context) { status -> main.post { started(status) } }

    fun speak(text: String, mode: ReplyMode = ReplyMode.NORMAL, locale: Locale = Locale.US, done: (error: String?) -> Unit) = main.post {
        finish(null)
        if (!mode.speaks(HeadsetMicrophone.headphonesConnected(context))) { done(null); return@post }
        volume = mode.volume
        this.locale = locale
        val parts = SpeechText.parts(text)
        if (parts.isEmpty()) { done(null); return@post }
        job = Job(parts, done)
        when (engineState) {
            READY -> begin()
            FAILED -> finish("This phone has no working text-to-speech voice.")
            else -> main.postDelayed(watchdog, 10_000)
        }
    }

    fun stop() = main.post { finish(null) }

    fun shutdown() = main.post { finish(null); engineState = FAILED; engine.shutdown() }

    private fun started(status: Int) {
        if (engineState != STARTING) return
        engineState = if (status == TextToSpeech.SUCCESS) READY else FAILED
        if (engineState == FAILED) { finish("This phone has no working text-to-speech voice."); return }
        engine.setAudioAttributes(voice)
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = Unit
            override fun onDone(id: String?) { main.post { if (id == lastId()) finish(null) } }
            @Suppress("OVERRIDE_DEPRECATION") override fun onError(id: String?) = failed(id)
            override fun onError(id: String?, code: Int) = failed(id)
            private fun failed(id: String?) { main.post { if (id?.startsWith("$serial-") == true) finish("The reply couldn't be spoken.") } }
        })
        if (job != null) begin()
    }

    private fun lastId() = "$serial-${(job?.parts?.size ?: 0) - 1}"

    private fun begin() {
        val current = job ?: return
        serial++
        if (spoken != locale) {
            if (engine.setLanguage(locale) < TextToSpeech.LANG_AVAILABLE) { finish("This phone has no ${locale.getDisplayLanguage(Locale.US)} voice. Add one in Android's text-to-speech settings."); return }
            spoken = locale
        }
        audio.requestAudioFocus(focus)
        main.removeCallbacks(watchdog)
        // Slow voices manage about 8 characters a second; anything far beyond that is stuck.
        main.postDelayed(watchdog, 15_000L + current.parts.sumOf { it.length } * 200L)
        current.parts.forEachIndexed { i, part ->
            val queue = if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            if (job === current && engine.speak(part, queue, Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume) }, "$serial-$i") == TextToSpeech.ERROR) finish("The reply couldn't be spoken.")
        }
    }

    private fun finish(error: String?) {
        main.removeCallbacks(watchdog)
        val ended = job ?: return
        job = null
        if (engineState == READY) engine.stop()
        audio.abandonAudioFocusRequest(focus)
        ended.done(error)
    }

    private companion object { const val STARTING = 0; const val READY = 1; const val FAILED = 2 }
}
