package com.gipasipoca.widgetmusica

import android.content.Context

object Prefs {
    private const val FILE = "widget_prefs"
    private const val KEY_OPACITY = "opacity"
    private const val KEY_BLUR = "blur"

    /** Opacità dello sfondo (0-100). Più è bassa, più si vede la sfocatura. */
    fun opacity(ctx: Context): Int = prefs(ctx).getInt(KEY_OPACITY, 50)

    /** Intensità della sfocatura (0-100). */
    fun blur(ctx: Context): Int = prefs(ctx).getInt(KEY_BLUR, 60)

    fun save(ctx: Context, opacity: Int, blur: Int) {
        prefs(ctx).edit()
            .putInt(KEY_OPACITY, opacity)
            .putInt(KEY_BLUR, blur)
            .apply()
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
