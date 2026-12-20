package com.gipasipoca.widgetmusica

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.sin

/**
 * Barra di avanzamento animata: riempimento con bordo superiore ondulato e
 * pallino con bordo bianco. Il colore segue la copertina. Viene disegnata come
 * bitmap, perché i widget non possono disegnare direttamente.
 */
object ProgressBarRenderer {

    private var cachedArt: Bitmap? = null
    private var cachedAccent: Int = AppTheme.ACCENT
    private var cachedSecondary: Int = AppTheme.ACCENT

    /** Colore secondario della copertina, adattato al tema (usato per le icone avanti e indietro). */
    fun secondaryFor(art: Bitmap?, isDark: Boolean): Int {
        if (art == null) return AppTheme.ACCENT
        accentFor(art, isDark)  // aggiorna la cache per questa copertina
        return adjust(cachedSecondary, isDark)
    }

    /** Colore della barra ricavato dalla copertina, adattato al tema. */
    fun accentFor(art: Bitmap?, isDark: Boolean): Int {
        if (art == null) return AppTheme.ACCENT
        if (art !== cachedArt) {
            cachedArt = art
            cachedAccent = dominant(art)
            cachedSecondary = secondary(art, cachedAccent)
        }
        return adjust(cachedAccent, isDark)
    }

    /**
     * Colore secondario: media dei pixel saturi con tonalità lontana da quella dominante.
     * Se la copertina ha un solo colore, si ruota la tinta del dominante.
     */
    private fun secondary(art: Bitmap, main: Int): Int {
        val size = 24
        val small = Bitmap.createScaledBitmap(art, size, size, true)
        val px = IntArray(size * size)
        small.getPixels(px, 0, size, 0, 0, size, size)
        val mainHsv = FloatArray(3)
        Color.colorToHSV(main, mainHsv)
        var r = 0L
        var g = 0L
        var b = 0L
        var n = 0
        val hsv = FloatArray(3)
        for (p in px) {
            Color.colorToHSV(p, hsv)
            if (hsv[1] > 0.25f && hsv[2] > 0.25f) {
                var d = kotlin.math.abs(hsv[0] - mainHsv[0]) % 360f
                if (d > 180f) d = 360f - d
                if (d > 40f) {
                    r += Color.red(p)
                    g += Color.green(p)
                    b += Color.blue(p)
                    n++
                }
            }
        }
        if (n == 0) {
            mainHsv[0] = (mainHsv[0] + 40f) % 360f
            return Color.HSVToColor(mainHsv)
        }
        return Color.rgb((r / n).toInt(), (g / n).toInt(), (b / n).toInt())
    }

    /** Media dei pixel più colorati: il colore dominante della copertina. */
    private fun dominant(art: Bitmap): Int {
        val size = 24
        val small = Bitmap.createScaledBitmap(art, size, size, true)
        val px = IntArray(size * size)
        small.getPixels(px, 0, size, 0, 0, size, size)
        var r = 0L
        var g = 0L
        var b = 0L
        var n = 0
        val hsv = FloatArray(3)
        for (p in px) {
            Color.colorToHSV(p, hsv)
            if (hsv[1] > 0.25f && hsv[2] > 0.25f) {
                r += Color.red(p)
                g += Color.green(p)
                b += Color.blue(p)
                n++
            }
        }
        if (n == 0) return AppTheme.ACCENT
        return Color.rgb((r / n).toInt(), (g / n).toInt(), (b / n).toInt())
    }

    /** Rende il colore vivo e leggibile sullo sfondo del tema. */
    private fun adjust(color: Int, isDark: Boolean): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(color, hsv)
        hsv[1] = hsv[1].coerceAtLeast(0.55f)
        hsv[2] = if (isDark) hsv[2].coerceIn(0.8f, 1f) else hsv[2].coerceIn(0.45f, 0.8f)
        return Color.HSVToColor(hsv)
    }

    /** Stesso colore con luminosità ridotta, per la parte sinistra del riempimento. */
    fun shade(color: Int, factor: Float): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(color, hsv)
        hsv[2] = (hsv[2] * factor).coerceIn(0f, 1f)
        return Color.HSVToColor(hsv)
    }

    /**
     * @param fraction posizione 0..1
     * @param timeSec  tempo che guida l'onda; fermo quando la musica è in pausa
     * @param accent   colore del riempimento e del pallino
     */
    fun draw(
        widthPx: Int,
        heightPx: Int,
        fraction: Float,
        timeSec: Float,
        density: Float,
        isDark: Boolean,
        accent: Int
    ): Bitmap {
        val w = widthPx.coerceAtLeast(40)
        val h = heightPx.coerceAtLeast(24)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)

        val midY = h / 2f
        val barH = 8f * density
        val amp = 0f  // barra piatta: l'onda è disattivata, la barra avanza a scatti
        val radius = 7f * density
        val x = (radius + fraction.coerceIn(0f, 1f) * (w - 2 * radius)).coerceIn(radius, w - radius)
        val top = midY - barH / 2
        val bottom = midY + barH / 2

        // Binario non riempito
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) 0x59FFFFFF else 0x33000000
        }
        c.drawRoundRect(RectF(0f, top, w.toFloat(), bottom), barH / 2, barH / 2, trackPaint)

        // Riempimento con bordo superiore ondulato
        val fill = Path()
        fill.moveTo(0f, bottom)
        var px = 0f
        while (px <= x) {
            val s = px / density
            val wave = 0.6f * sin(s * 0.09f + timeSec * 4f) + 0.4f * sin(s * 0.23f - timeSec * 6.5f)
            fill.lineTo(px, top - amp * (0.5f + 0.5f * wave))
            px += 2f
        }
        fill.lineTo(x, bottom)
        fill.close()
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, x.coerceAtLeast(1f), 0f,
                shade(accent, 0.7f), accent, Shader.TileMode.CLAMP
            )
        }
        c.drawPath(fill, fillPaint)

        // Pallino con bordo bianco
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        c.drawCircle(x, midY, radius, dotPaint)
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f * density
            color = 0xFFFFFFFF.toInt()
        }
        c.drawCircle(x, midY, radius, ringPaint)
        return out
    }
}
