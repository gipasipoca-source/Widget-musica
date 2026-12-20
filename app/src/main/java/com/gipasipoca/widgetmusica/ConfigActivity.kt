package com.gipasipoca.widgetmusica

import android.app.Activity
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
        val opacityLabel = findViewById<TextView>(R.id.label_opacity)
        val blurLabel = findViewById<TextView>(R.id.label_blur)

        opacityBar.progress = Prefs.opacity(this)
        blurBar.progress = Prefs.blur(this)

        fun applyChanges() {
            opacityLabel.text = getString(R.string.opacity_label, opacityBar.progress)
            blurLabel.text = getString(R.string.blur_label, blurBar.progress)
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

        findViewById<Button>(R.id.btn_access).setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        findViewById<Button>(R.id.btn_done).setOnClickListener {
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
            finish()
        }
    }
}
