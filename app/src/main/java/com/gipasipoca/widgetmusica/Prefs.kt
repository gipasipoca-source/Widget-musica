package com.gipasipoca.widgetmusica

import android.content.Context

object Prefs {
    private const val FILE = "widget_prefs"
    private const val KEY_OPACITY = "opacity"
    private const val KEY_BLUR = "blur"
    private const val KEY_TAP_PACKAGE = "tap_package"
    private const val KEY_THEME = "theme"
    private const val KEY_ASKED_ACCESS = "asked_access"
    private const val KEY_BG_MODE = "bg_mode"
    private const val KEY_BAR_MODE = "bar_mode"
    private const val KEY_SOLID = "solid_color"

    /** Sfondo del widget: 0 = sfocato, 1 = nitido (default), 2 = tinta unita. */
    fun bgMode(ctx: Context): Int = prefs(ctx).getInt(KEY_BG_MODE, 1)

    fun saveBgMode(ctx: Context, mode: Int) {
        prefs(ctx).edit().putInt(KEY_BG_MODE, mode).apply()
    }

    /** Colore della barra: 0 = dalla copertina (default), 1 = blu fisso. */
    fun barMode(ctx: Context): Int = prefs(ctx).getInt(KEY_BAR_MODE, 0)

    fun saveBarMode(ctx: Context, mode: Int) {
        prefs(ctx).edit().putInt(KEY_BAR_MODE, mode).apply()
    }

    /** Colori della tinta unita: il primo è il nero (default). */
    val SOLID_COLORS = intArrayOf(
        0xFF000000.toInt(), 0xFF2C2C2E.toInt(), 0xFF1E3A8A.toInt(),
        0xFF14532D.toInt(), 0xFF7F1D1D.toInt(), 0xFF4C1D95.toInt()
    )

    /** Indice del colore scelto per la tinta unita. */
    fun solidIndex(ctx: Context): Int = prefs(ctx).getInt(KEY_SOLID, 0)

    fun saveSolidIndex(ctx: Context, index: Int) {
        prefs(ctx).edit().putInt(KEY_SOLID, index).apply()
    }

    fun solidColor(ctx: Context): Int = SOLID_COLORS[solidIndex(ctx).coerceIn(0, SOLID_COLORS.size - 1)]

    /** Vero se la richiesta di accesso alle notifiche è già stata mostrata al primo avvio. */
    fun askedAccess(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_ASKED_ACCESS, false)

    fun markAskedAccess(ctx: Context) {
        prefs(ctx).edit().putBoolean(KEY_ASKED_ACCESS, true).apply()
    }

    /** Tema: vedi AppTheme (AUTO, LIGHT, DARK, AMOLED). */
    fun theme(ctx: Context): Int = prefs(ctx).getInt(KEY_THEME, AppTheme.AUTO)

    fun saveTheme(ctx: Context, mode: Int) {
        prefs(ctx).edit().putInt(KEY_THEME, mode).apply()
    }

    /** Pacchetto dell'app da aprire al tocco del widget; null = configurazione. */
    fun tapPackage(ctx: Context): String? = prefs(ctx).getString(KEY_TAP_PACKAGE, null)

    fun saveTapPackage(ctx: Context, pkg: String?) {
        prefs(ctx).edit().putString(KEY_TAP_PACKAGE, pkg).apply()
    }

    /** Opacità dello sfondo (0-100). Più è bassa, più si vede la sfocatura. */
    fun opacity(ctx: Context): Int = prefs(ctx).getInt(KEY_OPACITY, 50)

    /** Intensità della sfocatura (0-100). */
    fun blur(ctx: Context): Int = prefs(ctx).getInt(KEY_BLUR, 10).coerceAtLeast(10)

    fun saveBlur(ctx: Context, value: Int) {
        prefs(ctx).edit().putInt(KEY_BLUR, value).apply()
    }

    fun save(ctx: Context, opacity: Int, blur: Int) {
        prefs(ctx).edit()
            .putInt(KEY_OPACITY, opacity)
            .putInt(KEY_BLUR, blur)
            .apply()
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
