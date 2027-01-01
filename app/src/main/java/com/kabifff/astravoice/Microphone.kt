package com.kabifff.astravoice

import android.annotation.SuppressLint
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlin.math.sqrt

/** Where speech audio comes from. Only tests replace the microphone. */
fun interface AudioInput { fun run(events: Microphone.Events) }

/**
 * Reads 16 kHz speech audio and reopens the microphone when Android takes it away. A lost input makes every later read
 * fail at once, so without reopening, listening looks alive but never hears anything again.
 */
class Microphone(private val preferred: () -> AudioDeviceInfo? = { null }, private val running: () -> Boolean) : AudioInput {
    @Volatile private var reopen = false

    /** Opens the microphone again, for example through a headset that just connected. */
    fun reopen() { reopen = true }

    /** What the service needs to know while audio flows. */
    interface Events {
        fun opened(source: String)
        fun level(percent: Int, silenced: Boolean)
        fun audio(data: ByteArray, size: Int)
        fun lost(retryMs: Long)
    }

    @SuppressLint("MissingPermission") // The service checks before it starts the loop; losing it later lands in lost().
    private fun open(): AudioRecord {
        val minimum = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        check(minimum > 0) { "This phone doesn't offer 16 kHz recording" }
        val record = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minimum * 2, 16_384))
        try {
            check(record.state == AudioRecord.STATE_INITIALIZED) { "The microphone is in use" }
            preferred()?.let(record::setPreferredDevice)
            record.startRecording()
            check(record.recordingState == AudioRecord.RECORDSTATE_RECORDING) { "The microphone is in use" }
            return record
        } catch (e: Exception) { record.release(); throw e }
    }

    override fun run(events: Events) {
        var failures = 0
        while (running()) {
            var record: AudioRecord? = null
            try {
                reopen = false
                record = open()
                pump(record, events) { failures = 0 }
            } catch (_: Exception) {
                // Reported through lost() below.
            } finally {
                record?.let { runCatching { it.stop() }; it.release() }
            }
            if (!running()) return
            if (reopen) continue
            val wait = retryDelay(failures++)
            events.lost(wait)
            val until = System.nanoTime() + wait * 1_000_000
            while (running() && System.nanoTime() < until) Thread.sleep(50)
        }
    }

    private fun pump(record: AudioRecord, events: Events, healthy: () -> Unit) {
        val data = ByteArray(4096)
        var source = ""
        var nextReport = 0L
        var empty = 0
        while (running() && !reopen) {
            val n = record.read(data, 0, data.size)
            if (n < 0) return
            if (n == 0) { if (++empty > 50) return; Thread.sleep(10); continue }
            empty = 0
            val now = System.nanoTime() / 1_000_000
            if (now >= nextReport) {
                nextReport = now + 250
                healthy()
                val name = record.routedDevice?.productName?.toString()?.ifBlank { null } ?: "Phone microphone"
                if (name != source) { source = name; events.opened(name) }
                events.level(level(data, n), record.activeRecordingConfiguration?.isClientSilenced == true)
            }
            events.audio(data, n)
        }
    }

    companion object {
        const val RATE = 16_000

        fun retryDelay(failures: Int): Long = (500L shl failures.coerceIn(0, 4)).coerceAtMost(8_000)

        /** Loudness from 0 to 100, scaled so normal speech near the phone lands mid-range. */
        fun level(data: ByteArray, size: Int): Int {
            if (size < 2) return 0
            return (loudness(data, size) / 32768.0 * 400).toInt().coerceIn(0, 100)
        }

        fun loudness(data: ByteArray, size: Int): Double {
            val samples = size / 2
            if (samples == 0) return 0.0
            var sum = 0.0
            for (i in 0 until samples) {
                val sample = ((data[2 * i + 1].toInt() shl 8) or (data[2 * i].toInt() and 255)).toDouble()
                sum += sample * sample
            }
            return sqrt(sum / samples)
        }
    }
}
