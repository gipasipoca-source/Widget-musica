package com.gipasipoca.widgetmusica

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.os.SystemClock
import java.net.URL
import java.util.concurrent.Executors

/** Stato della traccia corrente, condiviso tra il servizio e il widget. */
object NowPlaying {

    data class Track(
        val title: String,
        val artist: String,
        val durationMs: Long,
        val basePositionMs: Long,
        val baseTimeMs: Long,
        val speed: Float,
        val playing: Boolean,
        val art: Bitmap?,
        val artUrl: String?
    ) {
        /** Posizione attuale stimata a partire dall'ultimo aggiornamento della sessione. */
        fun positionMs(): Long {
            val now = SystemClock.elapsedRealtime()
            val pos = if (playing) basePositionMs + ((now - baseTimeMs) * speed).toLong() else basePositionMs
            return if (durationMs > 0) pos.coerceIn(0L, durationMs) else pos.coerceAtLeast(0L)
        }
    }

    @Volatile
    var track: Track? = null
        private set

    /** Sessione attiva: usata dai pulsanti del widget per play, pausa e brani. */
    @Volatile
    var controller: MediaController? = null

    private val io = Executors.newSingleThreadExecutor()
    private var lastArtUrl: String? = null

    fun update(ctx: Context, meta: MediaMetadata?, state: PlaybackState?) {
        val art = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        val artUrl = meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ART_URI)

        val sameArt = artUrl != null && artUrl == lastArtUrl
        // Riproduzione interrotta: Metrolist può mandare metadati vuoti, allora si tiene l'ultima copertina
        val stopped = meta?.getString(MediaMetadata.METADATA_KEY_TITLE).isNullOrEmpty()
        val keptArt = if (art == null && (sameArt || stopped)) track?.art else art
        lastArtUrl = artUrl

        track = Track(
            title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty(),
            artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty(),
            durationMs = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L,
            basePositionMs = state?.position ?: 0L,
            baseTimeMs = state?.lastPositionUpdateTime ?: SystemClock.elapsedRealtime(),
            speed = state?.playbackSpeed ?: 1f,
            playing = state?.state == PlaybackState.STATE_PLAYING,
            art = keptArt,
            artUrl = artUrl
        )

        if (keptArt == null && artUrl != null && !sameArt) {
            fetchArt(ctx.applicationContext, artUrl)
        }
    }

    /** Scarica la copertina quando la sessione fornisce solo un URI. */
    private fun fetchArt(ctx: Context, url: String) {
        io.execute {
            val bmp = try {
                URL(url).openStream().use { BitmapFactory.decodeStream(it) }
            } catch (e: Exception) {
                null
            }
            if (bmp != null && lastArtUrl == url) {
                track = track?.copy(art = bmp)
                WidgetRenderer.updateAll(ctx)
            }
        }
    }
}
