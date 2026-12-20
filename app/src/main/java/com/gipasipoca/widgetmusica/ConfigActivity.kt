package com.gipasipoca.widgetmusica

import android.app.Activity
import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.SeekBar
import android.widget.TextView

class ConfigActivity : Activity() {

    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_config)

        widgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID
        )
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))

        val opacityBar = findViewById<SeekBar>(R.id.seek_opacity)
        val blurBar = findViewById<SeekBar>(R.id.seek_blur)
        val opacityValue = findViewById<TextView>(R.id.value_opacity)
        val blurValue = findViewById<TextView>(R.id.value_blur)
        val themeButton = findViewById<Button>(R.id.btn_theme)
        val tapButton = findViewById<Button>(R.id.btn_tap_app)

        opacityBar.progress = Prefs.opacity(this)
        blurBar.progress = Prefs.blur(this)

        fun applyChanges() {
            opacityValue.text = "${opacityBar.progress}%"
            blurValue.text = "${blurBar.progress}%"
            Prefs.save(this, opacityBar.progress, blurBar.progress)
            WidgetRenderer.updateAll(applicationContext)  // anteprima in tempo reale
        }
        applyChanges()

        val listener = object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar?, value: Int, fromUser: Boolean) {
                if (fromUser) applyChanges()
            }
            override fun onStartTrackingTouch(bar: SeekBar?) {}
            override fun onStopTrackingTouch(bar: SeekBar?) {}
        }
        opacityBar.setOnSeekBarChangeListener(listener)
        blurBar.setOnSeekBarChangeListener(listener)

        applyTheme()
        updateThemeLabel(themeButton)
        themeButton.setOnClickListener { pickTheme(themeButton) }

        updateTapLabel(tapButton)
        tapButton.setOnClickListener { pickTapApp(tapButton) }

        findViewById<Button>(R.id.btn_access).setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        findViewById<Button>(R.id.btn_done).setOnClickListener {
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
            finish()
        }
    }

    private fun themeNames(): Array<String> = arrayOf(
        getString(R.string.theme_auto),
        getString(R.string.theme_light),
        getString(R.string.theme_dark),
        getString(R.string.theme_amoled)
    )

    /** Sceglie automatico, chiaro, scuro o AMOLED e aggiorna app e widget. */
    private fun pickTheme(button: Button) {
        AlertDialog.Builder(this)
            .setTitle(R.string.theme_title)
            .setItems(themeNames()) { _, which ->
                Prefs.saveTheme(this, which)
                applyTheme()
                updateThemeLabel(button)
                WidgetRenderer.updateAll(applicationContext)
            }
            .show()
    }

    private fun updateThemeLabel(button: Button) {
        button.text = getString(R.string.theme_button, themeNames()[Prefs.theme(this)])
    }

    /** Colora sfondo, testi e binari dei cursori secondo il tema scelto. */
    private fun applyTheme() {
        val p = AppTheme.resolve(this)
        val root = findViewById<View>(R.id.root)
        root.setBackgroundColor(p.appBg)
        paint(root, p)
        tintTrack(findViewById(R.id.seek_opacity), p)
        tintTrack(findViewById(R.id.seek_blur), p)
    }

    private fun paint(v: View, p: AppTheme.Palette) {
        when (v) {
            is Button -> v.setTextColor(p.primary)
            is TextView -> when (v.tag) {
                "primary" -> v.setTextColor(p.primary)
                "secondary" -> v.setTextColor(p.secondary)
            }
        }
        if (v is ViewGroup) {
            for (i in 0 until v.childCount) paint(v.getChildAt(i), p)
        }
    }

    private fun tintTrack(seek: SeekBar, p: AppTheme.Palette) {
        layerOf(seek.progressDrawable)
            ?.findDrawableByLayerId(android.R.id.background)
            ?.mutate()
            ?.setTint(p.track)
    }

    private fun layerOf(d: Drawable?): LayerDrawable? = when (d) {
        is LayerDrawable -> d
        is InsetDrawable -> layerOf(d.drawable)
        else -> null
    }

    /** Elenca le app con icona di avvio e salva quella scelta per il tocco del widget. */
    private fun pickTapApp(button: Button) {
        val pm = packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(launcher, 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .filter { it.first != packageName }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }

        val labels = arrayOf(getString(R.string.tap_none)) + apps.map { it.second }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(R.string.tap_app_title)
            .setItems(labels) { _, which ->
                val pkg = if (which == 0) null else apps[which - 1].first
                Prefs.saveTapPackage(this, pkg)
                updateTapLabel(button)
                WidgetRenderer.updateAll(applicationContext)
            }
            .show()
    }

    private fun updateTapLabel(button: Button) {
        val pkg = Prefs.tapPackage(this)
        button.text = if (pkg == null) {
            getString(R.string.tap_default)
        } else {
            val name = try {
                packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
            } catch (e: Exception) {
                pkg  // app disinstallata: mostra il nome del pacchetto
            }
            getString(R.string.tap_app_button, name)
        }
    }
}
