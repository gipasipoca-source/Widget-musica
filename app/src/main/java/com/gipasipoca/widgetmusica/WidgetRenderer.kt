package com.gipasipoca.widgetmusica

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.os.Bundle
import android.os.SystemClock
import android.widget.RemoteViews
import kotlin.math.roundToInt

object WidgetRenderer {

    private const val BG_SIZE = 256      // risoluzione dello sfondo sfocato
    private const val BLUR_SRC = 48     // immagine ridotta prima della sfocatura (veloce)

    private var bgKey: String? = null
    private var bgBitmap: Bitmap? = null

    fun updateAll(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        val ids = mgr.getAppWidgetIds(ComponentName(ctx, MusicWidgetProvider::class.java))
        for (id in ids) {
            mgr.updateAppWidget(id, render(ctx, mgr.getAppWidgetOptions(id)))
        }
    }

    /** Intent aperto al tap: l'app scelta, oppure la schermata di configurazione. */
    private fun tapIntent(ctx: Context): Intent {
        val pkg = Prefs.tapPackage(ctx)
        val launch = pkg?.let { ctx.packageManager.getLaunchIntentForPackage(it) }
        return launch ?: Intent(ctx, ConfigActivity::class.java)
    }

    /** Sceglie il layout in base alla dimensione attuale del widget (dp). */
    fun render(ctx: Context, options: Bundle? = null): RemoteViews {
        val minWidth = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250) ?: 250
        val minHeight = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 180) ?: 180
        val compact = minWidth < 250 || minHeight < 180
        val palette = AppTheme.resolve(ctx)
        val views = RemoteViews(
            ctx.packageName,
            if (compact) R.layout.widget_compact else R.layout.widget_music
        )
        val track = NowPlaying.track
        val opacity = Prefs.opacity(ctx)
        val blur = Prefs.blur(ctx)

        // Tap sul widget: apre l'app scelta, oppure la configurazione se non ce n'è una
        val onTap = PendingIntent.getActivity(
            ctx, 0, tapIntent(ctx),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        views.setOnClickPendingIntent(R.id.root, onTap)
        views.setOnClickPendingIntent(
            R.id.btn_prev, MusicWidgetProvider.controlIntent(ctx, MusicWidgetProvider.ACTION_PREV, 1)
        )
        views.setOnClickPendingIntent(
            R.id.btn_play, MusicWidgetProvider.controlIntent(ctx, MusicWidgetProvider.ACTION_PLAY_PAUSE, 2)
        )
        views.setOnClickPendingIntent(
            R.id.btn_next, MusicWidgetProvider.controlIntent(ctx, MusicWidgetProvider.ACTION_NEXT, 3)
        )
        views.setImageViewBitmap(R.id.bg, background(track?.art, blur, opacity, palette))
        applyColors(views, palette)
        views.setImageViewBitmap(R.id.progress, progressBitmap(ctx, minWidth, minHeight, compact, track, palette))

        if (track == null || track.title.isEmpty()) {
            views.setTextViewText(R.id.title, ctx.getString(R.string.nothing_playing))
            views.setTextViewText(R.id.artist, "")
            views.setImageViewResource(R.id.btn_play, icon(R.drawable.ic_play, palette))
            views.setImageViewResource(R.id.cover, R.drawable.ic_music_note)
            views.setTextViewText(R.id.time_current, "0:00")
            views.setTextViewText(R.id.time_total, "--:--")
            return views
        }

        views.setTextViewText(R.id.title, track.title)
        views.setTextViewText(R.id.artist, track.artist)
        views.setImageViewResource(
            R.id.btn_play,
            icon(if (track.playing) R.drawable.ic_pause else R.drawable.ic_play, palette)
        )

        val cover = track.art?.let { rounded(squareScaled(it, 240), 56f) }
        if (cover != null) {
            views.setImageViewBitmap(R.id.cover, cover)
        } else {
            views.setImageViewResource(R.id.cover, R.drawable.ic_music_note)
        }

        val pos = track.positionMs()
        val dur = track.durationMs
        views.setTextViewText(R.id.time_current, format(pos))
        views.setTextViewText(R.id.time_total, if (dur > 0) format(dur) else "--:--")
        return views
    }

    /** Barra animata alla larghezza attuale del widget. */
    private fun progressBitmap(
        ctx: Context,
        minWidth: Int,
        minHeight: Int,
        compact: Boolean,
        track: NowPlaying.Track?,
        p: AppTheme.Palette
    ): Bitmap {
        val density = ctx.resources.displayMetrics.density
        // Standard: padding 14dp per lato. Compatto: copertina a sinistra, padding 10dp
        val widthDp = if (compact) minWidth - 20 - 12 - (minHeight - 20) else minWidth - 28
        val heightDp = if (compact) 22 else 28
        val fraction = if (track != null && track.durationMs > 0) {
            track.positionMs().toFloat() / track.durationMs
        } else {
            0f
        }
        // Il tempo avanza solo in riproduzione: in pausa l'onda resta ferma
        val time = if (track?.playing == true) SystemClock.elapsedRealtime() / 1000f else 0f
        return ProgressBarRenderer.draw(
            (widthDp.coerceAtLeast(60) * density).toInt(),
            (heightDp * density).toInt(),
            fraction,
            time,
            density,
            p.isDark,
            ProgressBarRenderer.accentFor(track?.art, p.isDark)
        )
    }

    /** Colori del testo e delle icone secondo il tema. */
    private fun applyColors(views: RemoteViews, p: AppTheme.Palette) {
        views.setTextColor(R.id.title, p.primary)
        views.setTextColor(R.id.artist, p.secondary)
        views.setTextColor(R.id.time_current, p.secondary)
        views.setTextColor(R.id.time_total, p.secondary)
        views.setImageViewResource(R.id.btn_prev, icon(R.drawable.ic_skip_previous, p))
        views.setImageViewResource(R.id.btn_next, icon(R.drawable.ic_skip_next, p))
    }

    /** Con tema chiaro si usano le icone scure. */
    private fun icon(res: Int, p: AppTheme.Palette): Int {
        if (p.isDark) return res
        return when (res) {
            R.drawable.ic_play -> R.drawable.ic_play_dark
            R.drawable.ic_pause -> R.drawable.ic_pause_dark
            R.drawable.ic_skip_previous -> R.drawable.ic_skip_previous_dark
            R.drawable.ic_skip_next -> R.drawable.ic_skip_next_dark
            else -> res
        }
    }

    /** Sfondo = copertina sfocata + velo con l'opacità scelta. Messo in cache. */
    private fun background(art: Bitmap?, blur: Int, opacity: Int, p: AppTheme.Palette): Bitmap {
        val key = "${System.identityHashCode(art)}|$blur|$opacity|${p.isDark}"
        val cached = bgBitmap
        if (key == bgKey && cached != null) return cached

        val out = Bitmap.createBitmap(BG_SIZE, BG_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        if (art == null) {
            canvas.drawColor(p.noArt)
        } else {
            val small = squareScaled(art, BLUR_SRC)
            val radius = (blur / 100f * 10f).roundToInt()
            val blurred = boxBlur(small, radius, passes = 3)
            canvas.drawBitmap(
                blurred, null, Rect(0, 0, BG_SIZE, BG_SIZE),
                Paint(Paint.FILTER_BITMAP_FLAG)
            )
        }
        val alpha = (opacity / 100f * 255).roundToInt()
        canvas.drawColor(Color.argb(alpha, Color.red(p.veil), Color.green(p.veil), Color.blue(p.veil)))

        bgKey = key
        bgBitmap = out
        return out
    }

    private fun squareScaled(src: Bitmap, size: Int): Bitmap {
        val side = minOf(src.width, src.height)
        val x = (src.width - side) / 2
        val y = (src.height - side) / 2
        val crop = Bitmap.createBitmap(src, x, y, side, side)
        return Bitmap.createScaledBitmap(crop, size, size, true)
    }

    private fun rounded(src: Bitmap, radiusPx: Float): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawRoundRect(
            RectF(0f, 0f, src.width.toFloat(), src.height.toFloat()), radiusPx, radiusPx, paint
        )
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(src, 0f, 0f, paint)
        return out
    }

    /** Sfocatura a scatola separabile, eseguita più volte per un risultato morbido. */
    private fun boxBlur(src: Bitmap, radius: Int, passes: Int): Bitmap {
        if (radius <= 0) return src
        val w = src.width
        val h = src.height
        var px = IntArray(w * h)
        src.getPixels(px, 0, w, 0, 0, w, h)
        repeat(passes) {
            px = blurLines(px, w, h, radius, horizontal = true)
            px = blurLines(px, w, h, radius, horizontal = false)
        }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun blurLines(src: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean): IntArray {
        val dst = IntArray(src.size)
        val len = if (horizontal) w else h
        val lines = if (horizontal) h else w
        val div = 2 * r + 1

        for (line in 0 until lines) {
            fun at(i: Int): Int {
                val c = i.coerceIn(0, len - 1)
                return if (horizontal) line * w + c else c * w + line
            }

            var rs = 0
            var gs = 0
            var bs = 0
            for (i in -r..r) {
                val p = src[at(i)]
                rs += (p shr 16) and 0xff
                gs += (p shr 8) and 0xff
                bs += p and 0xff
            }
            for (i in 0 until len) {
                dst[at(i)] = (0xff shl 24) or ((rs / div) shl 16) or ((gs / div) shl 8) or (bs / div)
                val out = src[at(i - r)]
                val inn = src[at(i + r + 1)]
                rs += ((inn shr 16) and 0xff) - ((out shr 16) and 0xff)
                gs += ((inn shr 8) and 0xff) - ((out shr 8) and 0xff)
                bs += (inn and 0xff) - (out and 0xff)
            }
        }
        return dst
    }

    private fun format(ms: Long): String {
        val s = ms / 1000
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
    }
}
