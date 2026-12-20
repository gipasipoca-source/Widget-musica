package com.gipasipoca.widgetmusica

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.util.AttributeSet
import android.widget.SeekBar

/** Cursore che mostra il valore numerico dentro il pallino. */
class ValueSeekBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : SeekBar(context, attrs) {

    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AppTheme.ACCENT
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
        textSize = 11f * resources.displayMetrics.scaledDensity
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val bounds = thumb?.bounds ?: return
        val baseline = bounds.exactCenterY() - (valuePaint.descent() + valuePaint.ascent()) / 2
        canvas.drawText(progress.toString(), bounds.exactCenterX(), baseline, valuePaint)
    }
}
