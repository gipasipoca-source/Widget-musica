package com.gipasipoca.widgetmusica

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color

/** Tema scelto dall'utente: automatico (segue il sistema), chiaro, scuro o AMOLED. */
object AppTheme {
    const val AUTO = 0
    const val LIGHT = 1
    const val DARK = 2
    const val AMOLED = 3

    const val ACCENT = 0xFF3D8EFF.toInt()

    class Palette(
        val isDark: Boolean,
        val appBg: Int,       // sfondo della schermata di configurazione
        val primary: Int,     // testo principale
        val secondary: Int,   // testo secondario
        val track: Int,       // binario non riempito dei cursori
        val button: Int,      // sfondo dei pulsanti
        val veil: Int,        // colore del velo sopra la copertina
        val minVeil: Float,   // velo minimo: nel tema chiaro garantisce leggibilità
        val noArt: Int        // sfondo quando non c'è copertina
    )

    /** Colori fissi della barra: indice 0 non usato (= copertina). */
    val BAR_COLORS = intArrayOf(
        0,
        0xFF3D8EFF.toInt(),  // blu
        0xFF30D158.toInt(),  // verde
        0xFFFF375F.toInt(),  // rosa
        0xFFBF5AF2.toInt(),  // viola
        0xFFFF9F0A.toInt()   // arancio
    )

    /** Tema scelto nell'app: usato dalla schermata di configurazione. */
    fun resolve(ctx: Context): Palette = resolveFor(ctx, Prefs.theme(ctx))

    /** Il widget è sempre scuro, indipendentemente dal telefono e dall'app. */
    fun resolveWidget(ctx: Context): Palette = resolveFor(ctx, DARK)

    private fun resolveFor(ctx: Context, mode: Int): Palette {
        val dark = when (mode) {
            LIGHT -> false
            DARK, AMOLED -> true
            else -> (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        }
        val amoled = mode == AMOLED
        return if (dark) {
            Palette(
                isDark = true,
                appBg = if (amoled) Color.BLACK else 0xFF161618.toInt(),
                primary = Color.WHITE,
                secondary = 0xB3FFFFFF.toInt(),
                track = 0xFF2C2C31.toInt(),
                button = if (amoled) 0xFF1C1C1E.toInt() else 0xFF2C2C2E.toInt(),
                veil = Color.BLACK,
                minVeil = 0f,
                noArt = if (amoled) Color.BLACK else Color.rgb(70, 70, 76)
            )
        } else {
            Palette(
                isDark = false,
                appBg = 0xFFF2F2F7.toInt(),
                primary = 0xFF1C1C1E.toInt(),
                secondary = 0xB31C1C1E.toInt(),
                track = 0xFFD1D1D6.toInt(),
                button = 0xFFDDDDE3.toInt(),
                veil = Color.WHITE,
                minVeil = 0.7f,
                noArt = Color.rgb(220, 220, 226)
            )
        }
    }
}
