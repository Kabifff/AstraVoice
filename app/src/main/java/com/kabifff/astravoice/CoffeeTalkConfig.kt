package com.kabifff.astravoice

import android.content.Context

/** Saved CoffeeTalk choices. The phone and the computer keep separate keys and models, so neither key reaches the other server. */
class CoffeeTalkConfig(private val context: Context) {
    private val prefs = VoiceSettings.prefs(context)
    private val vault = SecureKeys(context)

    var remote: Boolean
        get() = prefs.getBoolean("coffeetalk_remote", false)
        set(value) = prefs.edit().putBoolean("coffeetalk_remote", value).apply()
    var address: String
        get() = prefs.getString("coffeetalk_remote_address", "").orEmpty()
        /** A key belongs to one server, so a new address forgets the old key. */
        set(value) { if (value != address) vault.put(REMOTE, ""); prefs.edit().putString("coffeetalk_remote_address", value).apply() }
    var direct: Boolean
        get() = prefs.getBoolean("coffeetalk_direct", false)
        set(value) = prefs.edit().putBoolean("coffeetalk_direct", value).apply()

    fun slot(remote: Boolean = this.remote) = if (remote) REMOTE else LOCAL
    fun model(remote: Boolean = this.remote) = prefs.getString("model_${slot(remote)}", "").orEmpty().trim()
    fun setModel(value: String, remote: Boolean = this.remote) = prefs.edit().putString("model_${slot(remote)}", value.trim()).apply()
    fun hasKey(remote: Boolean = this.remote) = vault.exists(slot(remote))
    fun setKey(value: String, remote: Boolean = this.remote) = vault.put(slot(remote), value.trim())

    fun client(): CoffeeTalkClient {
        val key = vault.get(slot())
        if (!remote) return CoffeeTalkClient(CoffeeTalkProtocol.LOCAL, key)
        check(address.isNotBlank()) { "Save your computer's CoffeeTalk address first." }
        check(!key.isNullOrBlank()) { "Your computer's CoffeeTalk needs an API key." }
        return CoffeeTalkClient(CoffeeTalkProtocol.remoteAddress(address), key, remote = true)
    }

    private companion object { const val LOCAL = "CoffeeTalk"; const val REMOTE = "CoffeeTalkRemote" }
}
