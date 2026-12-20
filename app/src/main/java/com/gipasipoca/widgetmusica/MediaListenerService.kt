package com.gipasipoca.widgetmusica

import android.content.ComponentName
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService

/**
 * Serve solo per ottenere l'accesso alle sessioni multimediali di sistema.
 * Metrolist (Media3) pubblica una MediaSession standard, quindi il widget
 * legge titolo, artista, copertina e posizione da lì.
 */
class MediaListenerService : NotificationListenerService() {

    private val handler = Handler(Looper.getMainLooper())
    private var sessionManager: MediaSessionManager? = null
    private var controller: MediaController? = null
    private val component by lazy { ComponentName(this, MediaListenerService::class.java) }

    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = refresh()
        override fun onMetadataChanged(metadata: MediaMetadata?) = refresh()
        override fun onSessionDestroyed() = pickController()
    }

    private val sessionsChanged = MediaSessionManager.OnActiveSessionsChangedListener {
        pickController()
    }

    /** Aggiorna il widget ogni secondo mentre la riproduzione è in corso. */
    private val ticker = Runnable { refresh() }

    override fun onListenerConnected() {
        sessionManager = getSystemService(MEDIA_SESSION_SERVICE) as MediaSessionManager
        sessionManager?.addOnActiveSessionsChangedListener(sessionsChanged, component)
        pickController()
    }

    override fun onListenerDisconnected() {
        sessionManager?.removeOnActiveSessionsChangedListener(sessionsChanged)
        detach()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        detach()
        super.onDestroy()
    }

    private fun pickController() {
        val sessions = try {
            sessionManager?.getActiveSessions(component).orEmpty()
        } catch (e: SecurityException) {
            emptyList<MediaController>()
        }
        // Preferisce la sessione in riproduzione, altrimenti la prima attiva
        val best = sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: sessions.firstOrNull()

        if (best?.sessionToken != controller?.sessionToken) {
            detach()
            controller = best
            NowPlaying.controller = best
            best?.registerCallback(callback, handler)
        }
        refresh()
    }

    private fun detach() {
        controller?.unregisterCallback(callback)
        controller = null
        NowPlaying.controller = null
    }

    private fun refresh() {
        handler.removeCallbacks(ticker)
        val c = controller
        NowPlaying.update(applicationContext, c?.metadata, c?.playbackState)
        WidgetRenderer.updateAll(applicationContext)
        if (c?.playbackState?.state == PlaybackState.STATE_PLAYING) {
            handler.postDelayed(ticker, 1000)  // un aggiornamento al secondo: il massimo che il launcher accetta
        }
    }
}
