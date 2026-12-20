package com.gipasipoca.widgetmusica

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.sin

/**
 * Barra di avanzamento animata: riempimento rosso-arancio con bordo superiore
 * ondulato e pallino con bordo bianco. Viene disegnata come bitmap, perché
 * i widget non possono disegnare direttamente.
 */
object ProgressBarRenderer {

    private const val RED = 0xFFE8362A.toInt()
    private const val ORANGE = 0xFFFFA726.toInt()

    /**
     * @param fraction posizione 0..1
     * @param timeSec  tempo che guida l'onda; fermo quando la musica è in pausa
     */
    fun draw(
        widthPx: Int,
        heightPx: Int,
        fraction: Float,
        timeSec: Float,
        density: Float,
        isDark: Boolean
    ): Bitmap {
        val w = widthPx.coerceAtLeast(40)
        val h = heightPx.coerceAtLeast(24)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)

        val midY = h / 2f
        val barH = 8f * density
        val amp = 4f * density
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
            shader = LinearGradient(0f, 0f, x.coerceAtLeast(1f), 0f, RED, ORANGE, Shader.TileMode.CLAMP)
        }
        c.drawPath(fill, fillPaint)

        // Pallino con bordo bianco
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = RED }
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
