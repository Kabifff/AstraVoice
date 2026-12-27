package com.kabifff.astravoice

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

/** CoffeeTalk is a separate installed Android app, not an AI API provider. */
object CoffeeTalkBridge {
    private const val PACKAGE = "org.kaffeprat.app"
    const val NAME = "CoffeeTalk"
    const val DEFAULT_WAKE = "Hey CoffeeTalk"

    fun normalized(text: String): String = text.lowercase().replace(Regex("[^\\p{L}\\p{N} ]"), " ").replace(Regex("\\s+"), " ").trim()

    fun match(context: Context, recognized: String): String? {
        val wake = normalized(context.getSharedPreferences("settings", Context.MODE_PRIVATE).getString(NAME, DEFAULT_WAKE) ?: DEFAULT_WAKE)
        val text = normalized(recognized)
        return if (wake.isNotEmpty() && (text == wake || text.startsWith("$wake "))) text.removePrefix(wake).trim() else null
    }

    /** ACTION_SEND is supported by CoffeeTalk's manifest; the user completes handoff in CoffeeTalk. */
    fun pendingHandoff(context: Context, text: String): PendingIntent {
        val intent = if (text.isNotBlank()) {
            Intent(Intent.ACTION_SEND).setType("text/plain").setPackage(PACKAGE).putExtra(Intent.EXTRA_TEXT, text.take(4000))
        } else {
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(PACKAGE)
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(context, 431, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun action(context: Context, text: String): Notification.Action = Notification.Action.Builder(
        null, "Open CoffeeTalk", pendingHandoff(context, text)
    ).build()
}
