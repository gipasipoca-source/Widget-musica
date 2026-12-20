package com.gipasipoca.widgetmusica

import android.app.Activity
import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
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
