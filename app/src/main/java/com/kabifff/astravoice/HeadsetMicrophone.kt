package com.kabifff.astravoice

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper

/**
 * Listens through a Bluetooth headset while one is connected, and through the phone otherwise. Android doesn't do this by
 * itself: a headset's microphone stays off until an app asks for it. Needs Android 12 or later.
 */
class HeadsetMicrophone(context: Context, private val onChange: () -> Unit) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private var chosen: Int? = null
    private var active = false

    private val changes = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) = choose()
        override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) = choose()
    }

    fun start() {
        if (!supported || active) return
        active = true
        audio.registerAudioDeviceCallback(changes, Handler(Looper.getMainLooper())) // Reports connected devices at once.
    }

    fun stop() {
        if (!active) return
        active = false
        audio.unregisterAudioDeviceCallback(changes)
        if (chosen != null && Build.VERSION.SDK_INT >= 31) audio.clearCommunicationDevice()
        chosen = null
    }

    /** The headset's input, for [android.media.AudioRecord.setPreferredDevice]. */
    fun input(): AudioDeviceInfo? = if (chosen == null) null else audio.getDevices(AudioManager.GET_DEVICES_INPUTS).firstOrNull { it.type in headsets }

    private fun choose() {
        if (!active || Build.VERSION.SDK_INT < 31) return
        val headset = audio.availableCommunicationDevices.firstOrNull { it.type in headsets }
        if (headset?.id == chosen) return
        chosen = if (headset != null && audio.setCommunicationDevice(headset)) headset.id else { audio.clearCommunicationDevice(); null }
        onChange()
    }

    companion object {
        val supported = Build.VERSION.SDK_INT >= 31
        private val headsets = setOf(AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_BLE_HEADSET)
        private val personal = headsets + setOf(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_HEARING_AID)

        /** Bluetooth speakers look the same as headphones to apps, so they count too. */
        fun headphonesConnected(context: Context): Boolean =
            context.getSystemService(AudioManager::class.java).getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type in personal }
    }
}
