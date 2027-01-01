package com.kabifff.astravoice

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

/** Hands a question to the separately installed CoffeeTalk app, for when direct replies are off. */
object CoffeeTalkBridge {
    /** Current ID first. CoffeeTalk was called Kaffeprat before, and older installs keep that ID. */
    private val packages = listOf("org.coffeetalk.app", "org.kaffeprat.app")

    fun installedPackage(context: Context): String? =
        packages.firstOrNull { context.packageManager.getLaunchIntentForPackage(it) != null }

    /** Null when CoffeeTalk isn't installed. The user completes the handoff inside CoffeeTalk. */
    fun action(context: Context, text: String): Notification.Action? {
        val target = installedPackage(context) ?: return null
        val intent = if (text.isNotBlank()) {
            Intent(Intent.ACTION_SEND).setType("text/plain").setPackage(target).putExtra(Intent.EXTRA_TEXT, text.take(4000))
        } else {
            context.packageManager.getLaunchIntentForPackage(target) ?: return null
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val open = PendingIntent.getActivity(context, 431, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return Notification.Action.Builder(null, "Open CoffeeTalk", open).build()
    }
}
