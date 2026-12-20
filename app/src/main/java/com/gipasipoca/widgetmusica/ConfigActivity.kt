package com.gipasipoca.widgetmusica

import android.app.Activity
import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.view.Gravity
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast

class ConfigActivity : Activity() {

    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private val themeIds = intArrayOf(R.id.theme_0, R.id.theme_1, R.id.theme_2, R.id.theme_3)
    private val bgIds = intArrayOf(R.id.bg_0, R.id.bg_1, R.id.bg_2)
    private val barIds = intArrayOf(R.id.bar_0, R.id.bar_1, R.id.bar_2, R.id.bar_3)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_config)
        actionBar?.hide()  // niente barra del titolo nera

        // Primo avvio: chiede l'accesso alle notifiche (Android non lo concede con un popup, si apre la pagina)
        if (!Prefs.askedAccess(this) && !notificationAccessEnabled()) {
            Prefs.markAskedAccess(this)
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }

        widgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID
        )
        // Senza pulsante "Fatto" il widget è confermato subito: si chiude con il tasto indietro
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))

        themeIds.forEachIndexed { index, id ->
            findViewById<TextView>(id).setOnClickListener {
                Prefs.saveTheme(this, index)
                changed()
            }
        }
        bgIds.forEachIndexed { index, id ->
            findViewById<TextView>(id).setOnClickListener {
                Prefs.saveBgMode(this, index)
                changed()
            }
        }
        barIds.forEachIndexed { index, id ->
            findViewById<TextView>(id).setOnClickListener {
                Prefs.saveBarMode(this, index)
                changed()
            }
        }

        val tapButton = findViewById<Button>(R.id.btn_tap_app)
        updateTapLabel(tapButton)
        tapButton.setOnClickListener { pickTapApp(tapButton) }

        findViewById<Button>(R.id.btn_reconnect).setOnClickListener { reconnect() }

        findViewById<TextView>(R.id.info_body).text = getString(R.string.info_body, versionName())
        refresh()
    }

    override fun onResume() {
        super.onResume()
        refresh()  // stato di accesso e ultimo brano possono essere cambiati fuori dall'app
    }

    /** Aggiorna i widget reali e questa schermata dopo una modifica. */
    private fun changed() {
        WidgetRenderer.updateAll(applicationContext)
        refresh()
    }

    /** Ridisegna colori, selettori, stato e anteprima secondo le preferenze attuali. */
    private fun refresh() {
        val p = AppTheme.resolve(this)
        val root = findViewById<View>(R.id.root)
        root.setBackgroundColor(p.appBg)
        window.statusBarColor = p.appBg
        window.navigationBarColor = p.appBg
        window.decorView.systemUiVisibility =
            if (p.isDark) 0 else View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        paint(root, p)
        styleSegments(R.id.theme_group, themeIds, Prefs.theme(this), p)
        styleSegments(R.id.bg_group, bgIds, Prefs.bgMode(this), p)
        styleSegments(R.id.bar_group, barIds, Prefs.barMode(this), p)
        updateStatus()
        renderPreview()
    }

    /** Anteprima: il vero layout del widget, gonfiato dentro la schermata. */
    private fun renderPreview() {
        val container = findViewById<FrameLayout>(R.id.preview_container)
        container.removeAllViews()
        val density = resources.displayMetrics.density
        val preview = WidgetRenderer.render(this).apply(this, container)
        // Dimensione tipica di un widget sulla home, centrato sullo sfondo simulato
        container.addView(
            preview,
            FrameLayout.LayoutParams((270 * density).toInt(), (200 * density).toInt(), Gravity.CENTER)
        )
    }

    private fun updateStatus() {
        val on = notificationAccessEnabled()
        findViewById<TextView>(R.id.status_access).text =
            getString(if (on) R.string.status_access_on else R.string.status_access_off)
        val last = NowPlaying.track?.title.orEmpty()
        findViewById<TextView>(R.id.status_track).text =
            if (last.isEmpty()) getString(R.string.status_track_none)
            else getString(R.string.status_last_track, last)
    }

    /** Selettore a pillola: la voce scelta ha una pillola chiara o scura, le altre sono grigie. */
    private fun styleSegments(groupId: Int, ids: IntArray, selected: Int, p: AppTheme.Palette) {
        val density = resources.displayMetrics.density
        findViewById<View>(groupId).background = roundRect(p.button, 28 * density)
        ids.forEachIndexed { index, id ->
            val view = findViewById<TextView>(id)
            val isSelected = index == selected
            view.background = if (isSelected) {
                roundRect(if (p.isDark) 0xFF17171A.toInt() else 0xFFFFFFFF.toInt(), 24 * density)
            } else {
                null
            }
            view.setTextColor(
                when {
                    !isSelected -> 0xFF8E8E93.toInt()
                    p.isDark -> 0xFFFFFFFF.toInt()
                    else -> 0xFF1C1C1E.toInt()
                }
            )
            view.typeface = if (isSelected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
    }

    private fun roundRect(color: Int, radiusPx: Float): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = radiusPx
        }

    private fun paint(v: View, p: AppTheme.Palette) {
        when (v) {
            is Button -> {
                v.setTextColor(p.primary)
                v.background = roundRect(p.button, 28 * resources.displayMetrics.density)
            }
            is TextView -> when (v.tag) {
                "primary" -> v.setTextColor(p.primary)
                "secondary" -> v.setTextColor(p.secondary)
            }
        }
        if (v is ViewGroup) {
            for (i in 0 until v.childCount) paint(v.getChildAt(i), p)
        }
    }

    /** Vero se l'app ha già l'accesso alle notifiche (servizio di ascolto abilitato). */
    private fun notificationAccessEnabled(): Boolean =
        Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
            ?.contains(packageName) == true

    /** Ricollega il servizio di ascolto, oppure apre la pagina dell'accesso se manca. */
    private fun reconnect() {
        if (notificationAccessEnabled()) {
            val cn = ComponentName(this, MediaListenerService::class.java)
            // Spegne e riaccende il servizio: il sistema lo ricollega alle sessioni multimediali
            packageManager.setComponentEnabledSetting(
                cn, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP
            )
            packageManager.setComponentEnabledSetting(
                cn, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP
            )
            NotificationListenerService.requestRebind(cn)
            Toast.makeText(this, R.string.reconnect_done, Toast.LENGTH_SHORT).show()
        } else {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
    }

    private fun versionName(): String =
        try {
            packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
        } catch (e: Exception) {
            ""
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
