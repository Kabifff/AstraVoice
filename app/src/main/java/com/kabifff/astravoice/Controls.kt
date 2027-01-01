package com.kabifff.astravoice

import android.Manifest
import android.app.Activity
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.RemoteViews

/**
 * Starts listening from the tile or widget. Android only lets an app that is on screen open the microphone, so this appears
 * for an instant. Not exported: other apps can't use it to switch the microphone on.
 */
class StartListeningActivity : Activity() {
    override fun onResume() {
        super.onResume()
        val ready = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED && ModelInstall.isComplete(ModelInstall.recover(filesDir, VoiceSettings.language(this)))
        if (ready) runCatching { ListeningService.start(this) } else startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }

    companion object {
        fun pending(context: Context): PendingIntent = PendingIntent.getActivity(context, 20,
            Intent(context, StartListeningActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE)
    }
}

/** Quick Settings tile: on while listening. */
class ListeningTile : TileService() {
    override fun onStartListening() {
        val live = VoiceDiagnostics.snapshot.value
        qsTile?.apply {
            state = if (live.running && !live.paused) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            subtitle = if (live.paused) "Paused" else if (live.running) "On" else "Off"
            updateTile()
        }
    }

    override fun onClick() {
        if (VoiceDiagnostics.snapshot.value.running) { ListeningService.stop(this); return }
        unlockAndRun {
            if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(StartListeningActivity.pending(this))
            else @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated") startActivityAndCollapse(Intent(this, StartListeningActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

/** Home screen widget with the listening state and one or two buttons. It never shows questions or answers. */
class ListeningWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = ids.forEach { manager.updateAppWidget(it, views(context)) }

    private fun views(context: Context) = RemoteViews(context.packageName, R.layout.widget_listening).apply {
        val live = VoiceDiagnostics.snapshot.value
        setTextViewText(R.id.widget_state, if (live.paused) "Paused" else if (live.running) "Listening" else "Not listening")
        setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(context, 21, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
        setTextViewText(R.id.widget_toggle, if (live.running) "Stop" else "Start")
        setOnClickPendingIntent(R.id.widget_toggle, if (live.running) ListeningService.control(context, ListeningService.STOP) else StartListeningActivity.pending(context))
        setViewVisibility(R.id.widget_pause, if (live.running) android.view.View.VISIBLE else android.view.View.GONE)
        setTextViewText(R.id.widget_pause, if (live.paused) "Resume" else "Pause")
        setOnClickPendingIntent(R.id.widget_pause, ListeningService.control(context, if (live.paused) ListeningService.RESUME else ListeningService.PAUSE))
    }

    companion object {
        /** Brings the widget and tile up to date. Called only when listening starts, pauses, resumes or stops. */
        fun refresh(context: Context) {
            val app = context.applicationContext
            val manager = AppWidgetManager.getInstance(app) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(app, ListeningWidget::class.java))
            if (ids.isNotEmpty()) ListeningWidget().onUpdate(app, manager, ids)
            runCatching { TileService.requestListeningState(app, ComponentName(app, ListeningTile::class.java)) }
        }
    }
}
