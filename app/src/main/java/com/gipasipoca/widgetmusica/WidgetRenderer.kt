package com.gipasipoca.widgetmusica

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Rect
import android.graphics.Typeface
import android.os.Bundle
import android.os.SystemClock
import android.widget.RemoteViews
import kotlin.math.max
import kotlin.math.roundToInt

object WidgetRenderer {

    private const val BG_SIZE = 384     // risoluzione dello sfondo (copertina)
    private const val BLUR_SRC = 96     // immagine ridotta prima della sfocatura: più alta = meno pixelata
    private const val FIXED_OPACITY = 70  // velo fisso sullo sfondo (%): copertina luminosa come nella foto
    private const val FIXED_BLUR = 0      // sfocatura fissa dello sfondo (%): 0 = copertina nitida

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
        val palette = AppTheme.resolveWidget(ctx)  // il widget è sempre scuro
        val views = RemoteViews(
            ctx.packageName,
            if (compact) R.layout.widget_compact else R.layout.widget_music
        )
        val track = NowPlaying.track
        val opacity = FIXED_OPACITY
        val bgMode = Prefs.bgMode(ctx)
        val blur = if (bgMode == 0) 25 else 0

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
        views.setImageViewBitmap(R.id.bg, background(if (bgMode == 2) null else track?.art, blur, opacity, palette))
        views.setImageViewBitmap(R.id.progress, progressBitmap(ctx, minWidth, minHeight, compact, track, palette))
        val accent = accentOf(ctx, track, palette)
        views.setImageViewBitmap(R.id.btn_play, playPill(ctx, compact, track?.playing == true, accent))
        applyColors(views, palette)
        views.setTextViewText(R.id.device, outputName(ctx))
        // Tasti avanti e indietro: sfondo col colore secondario della copertina, icona nera o bianca
        val secondary = ProgressBarRenderer.secondaryFor(track?.art, palette.isDark)
        val navDp = if (compact) 32 else 36
        views.setImageViewBitmap(R.id.btn_prev, navButton(ctx, R.drawable.ic_skip_previous, secondary, navDp))
        views.setImageViewBitmap(R.id.btn_next, navButton(ctx, R.drawable.ic_skip_next, secondary, navDp))

        if (track == null || track.title.isEmpty()) {
            views.setTextViewText(R.id.title, ctx.getString(R.string.nothing_playing))
            views.setTextViewText(R.id.time_current, "0:00")
            views.setTextViewText(R.id.time_total, "--:--")
            return views
        }

        views.setTextViewText(R.id.title, titleLine(track))
        val pos = track.positionMs()
        val dur = track.durationMs
        views.setTextViewText(R.id.time_current, format(pos))
        views.setTextViewText(R.id.time_total, if (dur > 0) format(dur) else "--:--")
        return views
    }

    /** Nome della cuffia Bluetooth se l'audio esce da lì, altrimenti "Questo smartphone". */
    private fun outputName(ctx: Context): String {
        val phone = ctx.getString(R.string.device_phone)
        return try {
            val am = ctx.getSystemService(AudioManager::class.java)
            val bt = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                .firstOrNull { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP }
            if (bt != null && am.isBluetoothA2dpOn) {
                bt.productName?.toString()?.takeIf { it.isNotBlank() } ?: phone
            } else {
                phone
            }
        } catch (e: SecurityException) {
            phone  // permesso Bluetooth non ancora concesso
        }
    }

    /** Colore d'accento: dalla copertina oppure un colore fisso scelto nelle impostazioni. */
    private fun accentOf(ctx: Context, track: NowPlaying.Track?, p: AppTheme.Palette): Int {
        // 0 = copertina; 1..n = colori fissi della tavolozza
        val mode = Prefs.barMode(ctx)
        return if (mode in 1 until AppTheme.BAR_COLORS.size) AppTheme.BAR_COLORS[mode]
        else ProgressBarRenderer.accentFor(track?.art, p.isDark)
    }

    /**
     * Pulsante play/pausa a pillola: icona e scritta ("Pausa" / "Riproduci") su sfondo
     * tinto dal colore della copertina, come nella foto di riferimento.
     */

    private var pillKey = ""
    private var pillBitmap: Bitmap? = null

    private fun playPill(ctx: Context, compact: Boolean, playing: Boolean, accent: Int): Bitmap {
        val density = ctx.resources.displayMetrics.density
        val widthDp = if (compact) 112f else 116f
        val heightDp = if (compact) 44f else 52f
        val w = (widthDp * density).roundToInt()
        val h = (heightDp * density).roundToInt()
        val key = "$w|$h|$playing|$accent"
        pillBitmap?.let { if (key == pillKey) return it }

        val bg = mix(accent, Color.WHITE, 0.72f)
        val fg = ProgressBarRenderer.shade(accent, 0.45f)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), h / 2f, h / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bg })

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fg
            textSize = h * 0.42f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val label = ctx.getString(if (playing) R.string.pill_pause else R.string.pill_play)
        val iconSize = h * 0.46f
        val gap = h * 0.18f
        val textWidth = textPaint.measureText(label)
        val left = (w - (iconSize + gap + textWidth)) / 2f
        val top = (h - iconSize) / 2f
        ctx.getDrawable(if (playing) R.drawable.ic_pause else R.drawable.ic_play)?.mutate()?.let { d ->
            d.setTint(fg)
            d.setBounds(left.roundToInt(), top.roundToInt(),
                (left + iconSize).roundToInt(), (top + iconSize).roundToInt())
            d.draw(canvas)
        }
        val baseline = h / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(label, left + iconSize + gap, baseline, textPaint)

        pillKey = key
        pillBitmap = out
        return out
    }

    /** Mescola un colore con il bianco: amount 0 = colore, 1 = bianco. */
    private fun mix(color: Int, toward: Int, amount: Float): Int {
        val r = Color.red(color) + (Color.red(toward) - Color.red(color)) * amount
        val g = Color.green(color) + (Color.green(toward) - Color.green(color)) * amount
        val b = Color.blue(color) + (Color.blue(toward) - Color.blue(color)) * amount
        return Color.rgb(r.roundToInt(), g.roundToInt(), b.roundToInt())
    }

    /** "Titolo • Artista", oppure solo il titolo se manca l'artista. */
    private fun titleLine(t: NowPlaying.Track): String =
        if (t.artist.isBlank()) t.title else "${t.title} • ${t.artist}"

    /** Colori del testo e delle icone secondo il tema. */
    private fun applyColors(views: RemoteViews, p: AppTheme.Palette) {
        views.setTextColor(R.id.title, p.primary)
        views.setTextColor(R.id.device, p.secondary)
        views.setTextColor(R.id.time_current, p.secondary)
        views.setTextColor(R.id.time_total, p.secondary)
    }

    private val navCache = HashMap<String, Bitmap>()

    /** Tasto avanti/indietro: cerchio pieno col colore dato, icona nera o bianca in base alla sua luminosità. */
    private fun navButton(ctx: Context, icon: Int, color: Int, sizeDp: Int): Bitmap {
        val density = ctx.resources.displayMetrics.density
        val size = (sizeDp * density).roundToInt()
        val key = "$icon|$size|$color"
        navCache[key]?.let { return it }

        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawOval(
            RectF(0f, 0f, size.toFloat(), size.toFloat()),
            Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        )
        val glyph = if (Color.luminance(color) > 0.5f) Color.BLACK else Color.WHITE
        val inset = (size * 0.24f).roundToInt()
        ctx.getDrawable(icon)?.mutate()?.let { d ->
            d.setTint(glyph)
            d.setBounds(inset, inset, size - inset, size - inset)
            d.draw(canvas)
        }
        if (navCache.size > 8) navCache.clear()
        navCache[key] = out
        return out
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
        // Standard: padding 16dp per lato. Compatto: padding 10dp per lato
        val widthDp = if (compact) minWidth - 20 else minWidth - 32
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
            accentOf(ctx, track, p)
        )
    }

    /** Sfondo = copertina sfocata + velo con l'opacità scelta (minimo nel tema chiaro). Messo in cache. */
    private fun background(art: Bitmap?, blur: Int, opacity: Int, p: AppTheme.Palette): Bitmap {
        val key = "${System.identityHashCode(art)}|$blur|$opacity|${p.isDark}"
        val cached = bgBitmap
        if (key == bgKey && cached != null) return cached

        val out = Bitmap.createBitmap(BG_SIZE, BG_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        if (art == null) {
            canvas.drawColor(p.noArt)
        } else {
            val radius = (blur / 100f * 20f).roundToInt()
            // Senza sfocatura la copertina va disegnata a piena risoluzione (niente pixelatura)
            val blurred = if (radius <= 0) squareScaled(art, BG_SIZE)
                else boxBlur(squareScaled(art, BLUR_SRC), radius, passes = 3)
            canvas.drawBitmap(
                blurred, null, Rect(0, 0, BG_SIZE, BG_SIZE),
                Paint(Paint.FILTER_BITMAP_FLAG)
            )
            // Sfumatura radiale: centro trasparente, bordi scuri al 40%
            val edge = RadialGradient(
                BG_SIZE / 2f, BG_SIZE / 2f, BG_SIZE * 0.72f,
                intArrayOf(0x00000000, 0x00000000, 0x99000000.toInt()),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, BG_SIZE.toFloat(), BG_SIZE.toFloat(),
                Paint().apply { shader = edge })
        }
        val veilAlpha = max(opacity / 100f, p.minVeil)
        val alpha = (veilAlpha * 255).roundToInt()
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
