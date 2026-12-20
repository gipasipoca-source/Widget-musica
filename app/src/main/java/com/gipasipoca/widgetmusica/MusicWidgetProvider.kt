package com.gipasipoca.widgetmusica

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.media.session.PlaybackState

class MusicWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetManager.updateAppWidget(appWidgetIds, WidgetRenderer.render(context))
    }

    /** Gestisce i tap sui pulsanti del widget e li inoltra alla sessione attiva. */
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val session = NowPlaying.controller ?: return
        val controls = session.transportControls
        when (intent.action) {
            ACTION_PREV -> controls.skipToPrevious()
            ACTION_NEXT -> controls.skipToNext()
            ACTION_PLAY_PAUSE -> {
                if (session.playbackState?.state == PlaybackState.STATE_PLAYING) {
                    controls.pause()
                } else {
                    controls.play()
                }
            }
        }
    }

    companion object {
        const val ACTION_PREV = "com.gipasipoca.widgetmusica.PREV"
        const val ACTION_PLAY_PAUSE = "com.gipasipoca.widgetmusica.PLAY_PAUSE"
        const val ACTION_NEXT = "com.gipasipoca.widgetmusica.NEXT"

        fun controlIntent(ctx: Context, action: String, requestCode: Int): PendingIntent =
            PendingIntent.getBroadcast(
                ctx,
                requestCode,
                Intent(ctx, MusicWidgetProvider::class.java).setAction(action),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
    }
}
