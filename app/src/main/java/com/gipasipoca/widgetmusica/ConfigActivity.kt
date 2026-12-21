package com.gipasipoca.widgetmusica

import android.app.Activity
import android.Manifest
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.os.Build
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.ClipDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.SeekBar
import android.widget.TextView

class ConfigActivity : Activity() {

    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private val themeIds = intArrayOf(R.id.theme_0, R.id.theme_1, R.id.theme_2, R.id.theme_3)
    private val bgIds = intArrayOf(R.id.bg_0, R.id.bg_1, R.id.bg_2)
    private companion object {
        const val BLUR_MIN = 10
    }

    private val barIds = intArrayOf(R.id.bar_0, R.id.bar_1, R.id.bar_2, R.id.bar_3, R.id.bar_4, R.id.bar_5)
    private val solidIds = intArrayOf(R.id.solid_0, R.id.solid_1, R.id.solid_2, R.id.solid_3, R.id.solid_4, R.id.solid_5)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_config)
        actionBar?.hide()  // niente barra del titolo nera

        // Primo avvio: chiede l'accesso alle notifiche (Android non lo concede con un popup, si apre la pagina)
        if (!Prefs.askedAccess(this) && !notificationAccessEnabled()) {
            Prefs.markAskedAccess(this)
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }

        // Nome della cuffia Bluetooth nel widget: Android 12 e successivi chiedono il permesso
        if (Build.VERSION.SDK_INT >= 31 &&
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 101)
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

        // Cursore della sfocatura: passi del 5%, stile della foto di riferimento
        val density = resources.displayMetrics.density
        fun oval(color: Int, sizePx: Int) = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
            setSize(sizePx, sizePx)
        }
        val blurSeek = findViewById<SeekBar>(R.id.blur_seek)
        blurSeek.progressDrawable = LayerDrawable(arrayOf<Drawable>(
            roundRect(0xFF2C2C2E.toInt(), 7 * density),
            ClipDrawable(roundRect(AppTheme.ACCENT, 7 * density), Gravity.START, ClipDrawable.HORIZONTAL)
        )).apply {
            val inset = (17 * density).toInt()  // traccia alta 14dp dentro i 48dp del cursore
            setLayerInset(0, 0, inset, 0, inset)
            setLayerInset(1, 0, inset, 0, inset)
            setId(0, android.R.id.background)
            setId(1, android.R.id.progress)
        }
        blurSeek.thumb = LayerDrawable(arrayOf<Drawable>(
            oval(AppTheme.ACCENT, (28 * density).toInt()),
            oval(Color.WHITE, (28 * density).toInt())
        )).apply {
            val ring = (4 * density).toInt()
            setLayerInset(1, ring, ring, ring, ring)
        }
        blurSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seek: SeekBar, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                val value = BLUR_MIN + progress * 5  // il cursore parte dal 10% e sale a passi del 5%
                Prefs.saveBlur(this@ConfigActivity, value)
                findViewById<TextView>(R.id.blur_value).text = "$value%"
                renderPreview()
            }
            override fun onStartTrackingTouch(seek: SeekBar) {}
            override fun onStopTrackingTouch(seek: SeekBar) {
                WidgetRenderer.updateAll(applicationContext)
            }
        })

        solidIds.forEachIndexed { index, id ->
            findViewById<TextView>(id).setOnClickListener {
                Prefs.saveSolidIndex(this, index)
                changed()
            }
        }

        val tapButton = findViewById<Button>(R.id.btn_tap_app)
        updateTapLabel(tapButton)
        tapButton.setOnClickListener { pickTapApp(tapButton) }

        findViewById<TextView>(R.id.info_body).text = getString(R.string.info_body, versionName())
        refresh()
    }

    override fun onResume() {
        super.onResume()
        refresh()  // stato di accesso e ultimo brano possono essere cambiati fuori dall'app
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        changed()  // con il permesso il widget può mostrare il nome della cuffia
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
        styleSwatches(barIds, Prefs.barMode(this), p, gradientFirst = true) { AppTheme.BAR_COLORS[it] }
        // Il selettore della tinta unita compare solo con quell'opzione
        val solidVisible = if (Prefs.bgMode(this) == 2) View.VISIBLE else View.GONE
        findViewById<View>(R.id.solid_title).visibility = solidVisible
        findViewById<View>(R.id.solid_group).visibility = solidVisible
        // Il cursore della sfocatura compare solo con l'opzione Sfocato
        findViewById<View>(R.id.blur_section).visibility =
            if (Prefs.bgMode(this) == 0) View.VISIBLE else View.GONE
        findViewById<SeekBar>(R.id.blur_seek).progress = (Prefs.blur(this) - BLUR_MIN) / 5
        findViewById<TextView>(R.id.blur_value).text = "${Prefs.blur(this)}%"
        styleSwatches(solidIds, Prefs.solidIndex(this), p, gradientFirst = false) { Prefs.SOLID_COLORS[it] }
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

    /** Cerchi colorati: quello selezionato ha un bordo chiaro. Con gradientFirst, il primo è la sfumatura "Copertina". */
    private fun styleSwatches(
        ids: IntArray, selected: Int, p: AppTheme.Palette, gradientFirst: Boolean, colorAt: (Int) -> Int
    ) {
        val density = resources.displayMetrics.density
        ids.forEachIndexed { index, id ->
            val fill = GradientDrawable().apply { shape = GradientDrawable.OVAL }
            if (gradientFirst && index == 0) {
                fill.orientation = GradientDrawable.Orientation.TL_BR
                fill.colors = intArrayOf(0xFFF5B041.toInt(), 0xFF8E44AD.toInt())
            } else {
                fill.setColor(colorAt(index))
            }
            if (index == selected) {
                fill.setStroke((3 * density).toInt(), if (p.isDark) 0xFFFFFFFF.toInt() else 0xFF1C1C1E.toInt())
            } else {
                fill.setStroke((1 * density).toInt(), 0x33808080)
            }
            findViewById<TextView>(id).background = fill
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

    private fun versionName(): String =
        try {
            packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
        } catch (e: Exception) {
            ""
        }

    /** Elenco delle app con icona e nome, nei colori del tema: la scelta viene salvata per il tocco del widget. */
    private fun pickTapApp(button: Button) {
        val pm = packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(launcher, 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .filter { it.first != packageName }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
        val rows: List<Pair<String?, String>> = listOf(null to getString(R.string.tap_none)) + apps
        val current = Prefs.tapPackage(this)
        val p = AppTheme.resolve(this)
        val density = resources.displayMetrics.density

        val list = ListView(this).apply {
            divider = null
            dividerHeight = 0
            val side = (10 * density).toInt()
            setPadding(side, 0, side, 0)
        }
        lateinit var dialog: AlertDialog
        list.adapter = object : BaseAdapter() {
            override fun getCount() = rows.size
            override fun getItem(position: Int): Any = rows[position]
            override fun getItemId(position: Int) = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                val (pkg, label) = rows[position]
                val selected = pkg == current
                val row = LinearLayout(this@ConfigActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    val pad = (12 * density).toInt()
                    setPadding(pad, pad, pad, pad)
                    background = if (selected) roundRect(p.button, 16 * density) else null
                }
                val iconSize = (40 * density).toInt()
                val icon = ImageView(this@ConfigActivity).apply {
                    layoutParams = LinearLayout.LayoutParams(iconSize, iconSize)
                    setImageDrawable(
                        if (pkg == null) getDrawable(android.R.drawable.ic_menu_close_clear_cancel)
                        else try { pm.getApplicationIcon(pkg) } catch (e: Exception) { null }
                    )
                }
                val text = TextView(this@ConfigActivity).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        .apply { marginStart = (14 * density).toInt() }
                    setText(label)
                    textSize = 16f
                    setTextColor(p.primary)
                    typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                }
                row.addView(icon)
                row.addView(text)
                if (selected) {
                    row.addView(TextView(this@ConfigActivity).apply {
                        setText("✓")
                        textSize = 18f
                        setTextColor(AppTheme.ACCENT)
                    })
                }
                return row
            }
        }
        list.setOnItemClickListener { _, _, position, _ ->
            Prefs.saveTapPackage(this, rows[position].first)
            updateTapLabel(button)
            WidgetRenderer.updateAll(applicationContext)
            dialog.dismiss()
        }

        val title = TextView(this).apply {
            setText(R.string.tap_app_title)
            textSize = 18f
            setTextColor(p.primary)
            typeface = Typeface.DEFAULT_BOLD
            val pad = (20 * density).toInt()
            setPadding(pad, pad, pad, (8 * density).toInt())
        }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundRect(p.appBg, 24 * density)
            setPadding(0, 0, 0, (12 * density).toInt())
            addView(title)
            addView(list, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (420 * density).toInt()))
        }
        dialog = AlertDialog.Builder(this).setView(panel).create()
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.show()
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
